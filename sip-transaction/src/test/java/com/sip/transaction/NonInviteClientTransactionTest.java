package com.sip.transaction;

import com.sip.message.SipMethod;
import com.sip.message.SipResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class NonInviteClientTransactionTest {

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
    void deliversFinalResponseAndTransitionsToCompleted() throws Exception {
        CountDownLatch finalLatch = new CountDownLatch(1);
        AtomicReference<SipResponse> seenFinal = new AtomicReference<>();
        NonInviteClientTransaction tx = NonInviteClientTransaction.start(
                TransactionTestSupport.request(SipMethod.OPTIONS, "z9hG4bK-1"),
                TransactionTestSupport.UDP_PEER,
                sender, timers,
                new ClientTransactionListener() {
                    @Override public void onFinal(SipResponse response) {
                        seenFinal.set(response);
                        finalLatch.countDown();
                    }
                    @Override public void onTimeout() { /* unused */ }
                });

        assertThat(tx.state()).isEqualTo(TransactionState.TRYING);
        tx.onResponse(TransactionTestSupport.response(200, "OK"));

        assertThat(finalLatch.await(1, TimeUnit.SECONDS)).isTrue();
        assertThat(seenFinal.get().status()).isEqualTo(200);
        assertThat(tx.state()).isEqualTo(TransactionState.COMPLETED);
    }

    @Test
    @Timeout(value = 5, unit = TimeUnit.SECONDS)
    void provisionalMovesToProceedingThenFinal() throws Exception {
        AtomicInteger provisionalCount = new AtomicInteger();
        CountDownLatch latch = new CountDownLatch(1);
        NonInviteClientTransaction tx = NonInviteClientTransaction.start(
                TransactionTestSupport.request(SipMethod.OPTIONS, "z9hG4bK-2"),
                TransactionTestSupport.UDP_PEER,
                sender, timers,
                new ClientTransactionListener() {
                    @Override public void onProvisional(SipResponse r) {
                        provisionalCount.incrementAndGet();
                    }
                    @Override public void onFinal(SipResponse r) { latch.countDown(); }
                    @Override public void onTimeout() { }
                });

        tx.onResponse(TransactionTestSupport.response(100, "Trying"));
        assertThat(tx.state()).isEqualTo(TransactionState.PROCEEDING);
        tx.onResponse(TransactionTestSupport.response(180, "Ringing"));
        tx.onResponse(TransactionTestSupport.response(404, "Not Found"));
        assertThat(latch.await(1, TimeUnit.SECONDS)).isTrue();
        assertThat(provisionalCount.get()).isEqualTo(2);
        assertThat(tx.state()).isEqualTo(TransactionState.COMPLETED);
    }

    @Test
    @Timeout(value = 5, unit = TimeUnit.SECONDS)
    void retransmittedFinalIsAbsorbed() throws Exception {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicInteger finalCount = new AtomicInteger();
        NonInviteClientTransaction tx = NonInviteClientTransaction.start(
                TransactionTestSupport.request(SipMethod.OPTIONS, "z9hG4bK-3"),
                TransactionTestSupport.UDP_PEER,
                sender, timers,
                new ClientTransactionListener() {
                    @Override public void onFinal(SipResponse r) {
                        finalCount.incrementAndGet();
                        latch.countDown();
                    }
                    @Override public void onTimeout() { }
                });
        SipResponse rsp = TransactionTestSupport.response(200, "OK");
        tx.onResponse(rsp);
        tx.onResponse(rsp); // retransmit
        tx.onResponse(rsp); // retransmit
        assertThat(latch.await(1, TimeUnit.SECONDS)).isTrue();
        assertThat(finalCount.get()).isEqualTo(1);
    }

    @Test
    @Timeout(value = 5, unit = TimeUnit.SECONDS)
    void timerETriggersRetransmitOnUdp() throws Exception {
        // Use a short T1 by scheduling our own to avoid 500ms wait. We instead
        // observe that after a moment, sender has more than 1 sent (the first
        // is the initial send, additional ones are Timer E retransmissions).
        NonInviteClientTransaction.start(
                TransactionTestSupport.request(SipMethod.OPTIONS, "z9hG4bK-4"),
                TransactionTestSupport.UDP_PEER,
                sender, timers,
                new ClientTransactionListener() {
                    @Override public void onFinal(SipResponse r) { }
                    @Override public void onTimeout() { }
                });

        // Wait up to 1500 ms; at least the first retransmit (Timer E ≈ T1 = 500ms)
        // should fire.
        long deadline = System.nanoTime() + 1_500_000_000L;
        while (sender.sent.size() < 2 && System.nanoTime() < deadline) {
            Thread.sleep(50);
        }
        assertThat(sender.sent.size()).isGreaterThanOrEqualTo(2);
    }
}
