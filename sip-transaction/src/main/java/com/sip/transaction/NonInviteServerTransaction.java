package com.sip.transaction;

import com.sip.message.SipRequest;
import com.sip.message.SipResponse;
import com.sip.transport.Endpoint;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.atomic.AtomicReference;

/**
 * Non-INVITE server transaction FSM — RFC 3261 §17.2.2.
 *
 * <pre>
 *                            +-----+
 *                            |     | Request from network
 *                            |     V
 *                          +-----------+
 *                          |  Trying   |
 *                          +-----------+
 *                                |
 *                                | 1xx from TU
 *                                V
 *                          +-----------+
 *               +----------|             |--+ Retransmit 1xx
 *               |          | Proceeding  |  |
 *               +--------->|             |&lt;-+
 *                          +-----------+
 *                                |
 *                                | 200-699 from TU
 *                                V
 *                          +-----------+
 *               +----------|             |--+ Retransmit request → resend response
 *               |          |  Completed  |  |
 *               +--------->|             |&lt;-+
 *                          +-----------+
 *                                |
 *                                | Timer J
 *                                V
 *                          +-----------+
 *                          | Terminated|
 *                          +-----------+
 * </pre>
 */
public final class NonInviteServerTransaction implements Transaction {

    private static final Logger log = LoggerFactory.getLogger(NonInviteServerTransaction.class);

    private final TransactionKey key;
    private final Endpoint peer;
    private final boolean reliable;
    private final MessageSender sender;
    private final TimerScheduler timers;
    private final ServerTransactionListener listener;

    private final AtomicReference<TransactionState> state =
            new AtomicReference<>(TransactionState.TRYING);
    private volatile SipResponse lastResponse;
    private volatile TimerScheduler.Handle timerJ;

    private NonInviteServerTransaction(SipRequest initial, Endpoint peer,
                                        MessageSender sender, TimerScheduler timers,
                                        ServerTransactionListener listener) {
        this.peer = peer;
        this.reliable = peer.transport().isReliable();
        this.sender = sender;
        this.timers = timers;
        this.listener = listener;
        this.key = TransactionKey.of(initial);
    }

    public static NonInviteServerTransaction accept(SipRequest initial, Endpoint peer,
                                                     MessageSender sender,
                                                     TimerScheduler timers,
                                                     ServerTransactionListener listener) {
        NonInviteServerTransaction tx = new NonInviteServerTransaction(
                initial, peer, sender, timers, listener);
        tx.listener.onRequest(initial);
        return tx;
    }

    @Override
    public TransactionKey key() { return key; }

    @Override
    public TransactionState state() { return state.get(); }

    /** Called by the TU when it wants to send a response. */
    public void sendResponse(SipResponse response) {
        TransactionState s = state.get();
        if (s == TransactionState.TERMINATED) {
            log.debug("response for terminated non-INVITE server {}", key);
            return;
        }
        lastResponse = response;
        int status = response.status();
        if (status < 200) {
            state.compareAndSet(TransactionState.TRYING, TransactionState.PROCEEDING);
        } else {
            // Final response.
            if (state.compareAndSet(TransactionState.TRYING, TransactionState.COMPLETED)
                    || state.compareAndSet(TransactionState.PROCEEDING,
                            TransactionState.COMPLETED)) {
                long j = reliable ? Timing.TIMER_J_MS_RELIABLE : Timing.TIMER_J_MS_UDP;
                if (j == 0) {
                    terminate();
                    sender.send(response, peer);
                    return;
                }
                timerJ = timers.schedule(this::terminate, j);
            }
        }
        sender.send(response, peer);
    }

    /** Called by transport on retransmitted request from peer. */
    public void onRequest(SipRequest request) {
        TransactionState s = state.get();
        if (s == TransactionState.PROCEEDING || s == TransactionState.COMPLETED) {
            // Resend the last response.
            SipResponse last = lastResponse;
            if (last != null) {
                sender.send(last, peer);
            }
            listener.onRetransmit(request);
            return;
        }
        if (s == TransactionState.TRYING) {
            // Duplicate of the initial request — TU may ignore.
            listener.onRetransmit(request);
        }
    }

    private void terminate() {
        if (state.getAndSet(TransactionState.TERMINATED) == TransactionState.TERMINATED) {
            return;
        }
        if (timerJ != null) timerJ.cancel();
        try {
            listener.onTerminate(TransactionState.TERMINATED);
        } catch (Throwable t) {
            log.warn("onTerminate threw: {}", t.toString());
        }
    }
}
