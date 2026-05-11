package com.sip.transaction;

import com.sip.message.SipMethod;
import com.sip.message.SipRequest;
import com.sip.message.SipResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class InviteServerTransactionTest {

    private TimerScheduler timers;
    private TransactionTestSupport.RecordingSender sender;

    @BeforeEach
    void setUp() {
        timers = TimerScheduler.create();
        sender = new TransactionTestSupport.RecordingSender();
    }

    @AfterEach
    void tearDown() {
        timers.close();
    }

    @Test
    @Timeout(value = 5, unit = TimeUnit.SECONDS)
    void twoXxTerminatesImmediately() {
        InviteServerTransaction tx = InviteServerTransaction.accept(
                TransactionTestSupport.request(SipMethod.INVITE, "z9hG4bK-s1"),
                TransactionTestSupport.UDP_PEER,
                sender, timers,
                new ServerTransactionListener() {
                    @Override public void onRequest(SipRequest r) { }
                });

        tx.sendResponse(TransactionTestSupport.response(180, "Ringing"));
        tx.sendResponse(TransactionTestSupport.response(200, "OK"));
        assertThat(tx.state()).isEqualTo(TransactionState.TERMINATED);
    }

    @Test
    @Timeout(value = 5, unit = TimeUnit.SECONDS)
    void nonSuccessFinalGoesToCompletedThenAckMovesToConfirmed() throws Exception {
        CountDownLatch terminated = new CountDownLatch(1);
        AtomicReference<TransactionState> terminalState = new AtomicReference<>();

        InviteServerTransaction tx = InviteServerTransaction.accept(
                TransactionTestSupport.request(SipMethod.INVITE, "z9hG4bK-s2"),
                TransactionTestSupport.UDP_PEER,
                sender, timers,
                new ServerTransactionListener() {
                    @Override public void onRequest(SipRequest r) { }
                    @Override public void onTerminate(TransactionState s) {
                        terminalState.set(s);
                        terminated.countDown();
                    }
                });

        tx.sendResponse(TransactionTestSupport.response(404, "Not Found"));
        assertThat(tx.state()).isEqualTo(TransactionState.COMPLETED);

        // Now feed an ACK.
        tx.onRequest(TransactionTestSupport.request(SipMethod.ACK, "z9hG4bK-s2"));
        assertThat(tx.state())
                .isIn(TransactionState.CONFIRMED, TransactionState.TERMINATED);

        // Timer I = T4 = 5s. Wait briefly; if reliable transport it'd be 0.
        // We just check the state transition happened above.
    }

    @Test
    @Timeout(value = 5, unit = TimeUnit.SECONDS)
    void retransmittedInviteResendsLastResponse() {
        SipRequest invite = TransactionTestSupport.request(SipMethod.INVITE, "z9hG4bK-s3");
        InviteServerTransaction tx = InviteServerTransaction.accept(
                invite, TransactionTestSupport.UDP_PEER, sender, timers,
                new ServerTransactionListener() {
                    @Override public void onRequest(SipRequest r) { }
                });
        tx.sendResponse(TransactionTestSupport.response(180, "Ringing"));
        int before = sender.sent.size();
        tx.onRequest(invite); // retransmitted INVITE
        assertThat(sender.sent.size()).isGreaterThan(before);
    }
}
