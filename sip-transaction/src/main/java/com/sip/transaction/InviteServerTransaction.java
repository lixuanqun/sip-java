package com.sip.transaction;

import com.sip.message.SipMethod;
import com.sip.message.SipRequest;
import com.sip.message.SipResponse;
import com.sip.transport.Endpoint;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

/**
 * INVITE server transaction FSM — RFC 3261 §17.2.1.
 *
 * <p>States: Proceeding (initial) → Completed (non-2xx sent) →
 * Confirmed (ACK received) → Terminated. 2xx responses don't drive this
 * FSM — they go directly to the TU which manages its own retransmits and
 * terminates the transaction immediately.</p>
 */
public final class InviteServerTransaction implements Transaction {

    private static final Logger log = LoggerFactory.getLogger(InviteServerTransaction.class);

    private final TransactionKey key;
    private final SipRequest initial;
    private final Endpoint peer;
    private final boolean reliable;
    private final MessageSender sender;
    private final TimerScheduler timers;
    private final ServerTransactionListener listener;

    private final AtomicReference<TransactionState> state =
            new AtomicReference<>(TransactionState.PROCEEDING);
    private final AtomicInteger attempt = new AtomicInteger(0);

    private volatile TimerScheduler.Handle timerG;
    private volatile TimerScheduler.Handle timerH;
    private volatile TimerScheduler.Handle timerI;
    private volatile SipResponse lastResponse;

    private InviteServerTransaction(SipRequest initial, Endpoint peer,
                                     MessageSender sender, TimerScheduler timers,
                                     ServerTransactionListener listener) {
        this.initial = initial;
        this.peer = peer;
        this.reliable = peer.transport().isReliable();
        this.sender = sender;
        this.timers = timers;
        this.listener = listener;
        this.key = TransactionKey.of(initial);
    }

    public static InviteServerTransaction accept(SipRequest initial, Endpoint peer,
                                                  MessageSender sender,
                                                  TimerScheduler timers,
                                                  ServerTransactionListener listener) {
        if (initial.method() != SipMethod.INVITE) {
            throw new IllegalArgumentException(
                    "InviteServerTransaction requires INVITE, got " + initial.method());
        }
        InviteServerTransaction tx = new InviteServerTransaction(
                initial, peer, sender, timers, listener);
        tx.listener.onRequest(initial);
        return tx;
    }

    @Override
    public TransactionKey key() { return key; }

    @Override
    public TransactionState state() { return state.get(); }

    /** TU asks to send a response. 2xx terminates the transaction immediately. */
    public void sendResponse(SipResponse response) {
        TransactionState s = state.get();
        if (s == TransactionState.TERMINATED) {
            return;
        }
        lastResponse = response;
        int status = response.status();

        if (status < 200) {
            // Stay in Proceeding; just forward.
            sender.send(response, peer);
            return;
        }

        if (status >= 200 && status < 300) {
            // 2xx — terminate immediately. TU handles ACK and any retransmits.
            cancelAllTimers();
            state.set(TransactionState.TERMINATED);
            sender.send(response, peer);
            try {
                listener.onTerminate(TransactionState.TERMINATED);
            } catch (Throwable t) {
                log.warn("onTerminate threw: {}", t.toString());
            }
            return;
        }

        // 3xx-6xx — enter Completed; arm G (retransmit) and H (timeout waiting ACK).
        if (state.compareAndSet(TransactionState.PROCEEDING, TransactionState.COMPLETED)) {
            sender.send(response, peer);
            if (!reliable) {
                scheduleG();
            }
            timerH = timers.schedule(this::onTimerH, Timing.TIMER_H_MS);
        }
    }

    private void scheduleG() {
        long delay = Timing.timerG(attempt.getAndIncrement());
        timerG = timers.schedule(this::onTimerG, delay);
    }

    private void onTimerG() {
        if (state.get() != TransactionState.COMPLETED) {
            return;
        }
        SipResponse last = lastResponse;
        if (last != null) {
            sender.send(last, peer);
        }
        scheduleG();
    }

    private void onTimerH() {
        if (state.get() == TransactionState.COMPLETED) {
            log.debug("INVITE server timeout waiting ACK (Timer H) {}", key);
            terminate();
        }
    }

    private void onTimerI() {
        terminate();
    }

    /**
     * Called by the transport when a request arrives that maps to this
     * transaction key. ACK to non-2xx moves Completed → Confirmed; other
     * retransmissions just bounce the last response.
     */
    public void onRequest(SipRequest request) {
        TransactionState s = state.get();
        if (s == TransactionState.TERMINATED) {
            return;
        }
        if (request.method() == SipMethod.ACK) {
            if (state.compareAndSet(TransactionState.COMPLETED, TransactionState.CONFIRMED)) {
                cancelTimer(timerG);
                long i = reliable ? Timing.TIMER_I_MS_RELIABLE : Timing.TIMER_I_MS_UDP;
                if (i == 0) {
                    terminate();
                } else {
                    timerI = timers.schedule(this::onTimerI, i);
                }
            } else if (s == TransactionState.CONFIRMED) {
                // Absorb retransmitted ACK.
                log.debug("INVITE server absorbing duplicate ACK {}", key);
            }
            return;
        }
        // INVITE retransmission.
        if (s == TransactionState.PROCEEDING || s == TransactionState.COMPLETED) {
            SipResponse last = lastResponse;
            if (last != null) {
                sender.send(last, peer);
            }
            listener.onRetransmit(request);
        }
    }

    private void terminate() {
        if (state.getAndSet(TransactionState.TERMINATED) == TransactionState.TERMINATED) {
            return;
        }
        cancelAllTimers();
        try {
            listener.onTerminate(TransactionState.TERMINATED);
        } catch (Throwable t) {
            log.warn("onTerminate threw: {}", t.toString());
        }
    }

    private void cancelAllTimers() {
        cancelTimer(timerG);
        cancelTimer(timerH);
        cancelTimer(timerI);
    }

    private static void cancelTimer(TimerScheduler.Handle h) {
        if (h != null) h.cancel();
    }
}
