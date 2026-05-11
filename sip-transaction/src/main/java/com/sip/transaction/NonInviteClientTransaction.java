package com.sip.transaction;

import com.sip.message.SipRequest;
import com.sip.message.SipResponse;
import com.sip.transport.Endpoint;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Non-INVITE client transaction FSM — RFC 3261 §17.1.2.
 *
 * <pre>
 *                                |Request from TU
 *                                |send request
 *                Timer E         V
 *                send request  +-----------+
 *                  +---------|             |-------------------+
 *                  |         |   Trying    |  Timer F          |
 *                  +-------->|             |  or Transport Err.|
 *                            +-----------+                     |
 *                              |                               |
 *                              |1xx                            |
 *                              |to TU                          |
 *                              V                               |
 *                            +-----------+                     |
 *                  +---------|             |---+               |
 *                  |Timer E  |             |   |               |
 *                  |send req |  Proceeding |   |200-699        |
 *                  +-------->|             |   |to TU          |
 *                            +-----------+    |               |
 *                              |   |          |               |
 *                              | 200-699      |               |
 *                              | to TU        |               |
 *                              |              |               |
 *                              +-----+--------+               |
 *                                    |                        |
 *                                    V                        |
 *                            +-----------+                    |
 *                            |             |--+               |
 *                            |  Completed  |  | retx          |
 *                            |             |<-+ Timer K       |
 *                            +-----------+                    |
 *                              |                              |
 *                              | Timer K                      |
 *                              | -                            |
 *                              V                              |
 *                            +-----------+                    |
 *                            |             |&lt;-----------------+
 *                            | Terminated  |
 *                            |             |
 *                            +-----------+
 * </pre>
 */
public final class NonInviteClientTransaction implements Transaction {

    private static final Logger log = LoggerFactory.getLogger(NonInviteClientTransaction.class);

    private final TransactionKey key;
    private final SipRequest request;
    private final Endpoint peer;
    private final boolean reliable;
    private final MessageSender sender;
    private final TimerScheduler timers;
    private final ClientTransactionListener listener;

    private final AtomicReference<TransactionState> state =
            new AtomicReference<>(TransactionState.TRYING);
    private final AtomicInteger attempt = new AtomicInteger(0);

    private volatile TimerScheduler.Handle timerE;
    private volatile TimerScheduler.Handle timerF;
    private volatile TimerScheduler.Handle timerK;

    private NonInviteClientTransaction(SipRequest request, Endpoint peer,
                                        MessageSender sender, TimerScheduler timers,
                                        ClientTransactionListener listener) {
        this.request = request;
        this.peer = peer;
        this.reliable = peer.transport().isReliable();
        this.sender = sender;
        this.timers = timers;
        this.listener = listener;
        this.key = TransactionKey.of(request);
    }

    /** Sends the request, starts Timers E (UDP only) and F, returns the transaction. */
    public static NonInviteClientTransaction start(SipRequest request, Endpoint peer,
                                                    MessageSender sender,
                                                    TimerScheduler timers,
                                                    ClientTransactionListener listener) {
        NonInviteClientTransaction tx = new NonInviteClientTransaction(
                request, peer, sender, timers, listener);
        tx.fire();
        return tx;
    }

    @Override
    public TransactionKey key() { return key; }

    @Override
    public TransactionState state() { return state.get(); }

    private void fire() {
        sender.send(request, peer).whenComplete((ok, err) -> {
            if (err != null) {
                terminateWith(() -> listener.onTransportError(err));
            }
        });
        if (!reliable) {
            scheduleE();
        }
        timerF = timers.schedule(this::onTimerF, Timing.TIMER_F_MS);
    }

    private void scheduleE() {
        long delay = Timing.timerE(attempt.getAndIncrement());
        timerE = timers.schedule(this::onTimerE, delay);
    }

    private void onTimerE() {
        TransactionState s = state.get();
        if (s != TransactionState.TRYING && s != TransactionState.PROCEEDING) {
            return;
        }
        log.debug("non-INVITE client retransmit {} (state={}, attempt={})",
                key, s, attempt.get());
        sender.send(request, peer);
        scheduleE();
    }

    private void onTimerF() {
        if (state.get() == TransactionState.TERMINATED) {
            return;
        }
        log.debug("non-INVITE client timeout (Timer F) {}", key);
        terminateWith(listener::onTimeout);
    }

    private void onTimerK() {
        terminateWith(() -> { });
    }

    /** Feed an inbound response into the FSM. */
    public void onResponse(SipResponse response) {
        TransactionState s = state.get();
        if (s == TransactionState.TERMINATED) {
            return;
        }
        int status = response.status();
        if (status < 200) {
            if (state.compareAndSet(TransactionState.TRYING, TransactionState.PROCEEDING)) {
                listener.onProvisional(response);
            } else if (s == TransactionState.PROCEEDING) {
                listener.onProvisional(response);
            }
            return;
        }
        // Final response
        if (state.compareAndSet(TransactionState.TRYING, TransactionState.COMPLETED)
                || state.compareAndSet(TransactionState.PROCEEDING, TransactionState.COMPLETED)) {
            cancelTimer(timerE);
            cancelTimer(timerF);
            listener.onFinal(response);
            long k = reliable ? Timing.TIMER_K_MS_RELIABLE : Timing.TIMER_K_MS_UDP;
            if (k == 0) {
                terminateWith(() -> { });
            } else {
                timerK = timers.schedule(this::onTimerK, k);
            }
        } else if (s == TransactionState.COMPLETED) {
            // Retransmitted final — absorb silently per RFC 3261 §17.1.2.2.
            log.debug("non-INVITE client absorbing retransmitted final {}", key);
        }
    }

    private void terminateWith(Runnable hook) {
        if (state.getAndSet(TransactionState.TERMINATED) == TransactionState.TERMINATED) {
            return;
        }
        cancelTimer(timerE);
        cancelTimer(timerF);
        cancelTimer(timerK);
        try {
            hook.run();
        } catch (Throwable t) {
            log.warn("listener callback threw on terminate: {}", t.toString());
        }
    }

    private static void cancelTimer(TimerScheduler.Handle h) {
        if (h != null) h.cancel();
    }
}
