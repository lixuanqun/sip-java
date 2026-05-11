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

class InviteClientTransactionTest {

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
    void successfulInviteTerminatesImmediatelyOn2xx() throws Exception {
        CountDownLatch finalLatch = new CountDownLatch(1);
        AtomicReference<SipResponse> seen = new AtomicReference<>();
        InviteClientTransaction tx = InviteClientTransaction.start(
                TransactionTestSupport.request(SipMethod.INVITE, "z9hG4bK-i1"),
                TransactionTestSupport.UDP_PEER,
                sender, timers,
                new ClientTransactionListener() {
                    @Override public void onFinal(SipResponse r) {
                        seen.set(r);
                        finalLatch.countDown();
                    }
                    @Override public void onTimeout() { }
                });

        tx.onResponse(TransactionTestSupport.response(100, "Trying"));
        tx.onResponse(TransactionTestSupport.response(200, "OK"));

        assertThat(finalLatch.await(1, TimeUnit.SECONDS)).isTrue();
        assertThat(seen.get().status()).isEqualTo(200);
        // 2xx → transaction terminates immediately, TU builds its own ACK.
        assertThat(tx.state()).isEqualTo(TransactionState.TERMINATED);
    }

    @Test
    @Timeout(value = 5, unit = TimeUnit.SECONDS)
    void nonSuccessFinalEnqueuesAckAndEntersCompleted() throws Exception {
        CountDownLatch finalLatch = new CountDownLatch(1);
        InviteClientTransaction tx = InviteClientTransaction.start(
                TransactionTestSupport.request(SipMethod.INVITE, "z9hG4bK-i2"),
                TransactionTestSupport.UDP_PEER,
                sender, timers,
                new ClientTransactionListener() {
                    @Override public void onFinal(SipResponse r) { finalLatch.countDown(); }
                    @Override public void onTimeout() { }
                });

        tx.onResponse(TransactionTestSupport.response(404, "Not Found"));
        assertThat(finalLatch.await(1, TimeUnit.SECONDS)).isTrue();
        assertThat(tx.state()).isEqualTo(TransactionState.COMPLETED);

        // Expect: 1 INVITE + 1 ACK in sent list.
        long ackCount = sender.sent.stream()
                .filter(m -> m instanceof SipRequest r && r.method() == SipMethod.ACK)
                .count();
        assertThat(ackCount).isEqualTo(1);
    }

    @Test
    @Timeout(value = 5, unit = TimeUnit.SECONDS)
    void retransmittedNonSuccessFinalResendsAck() throws Exception {
        InviteClientTransaction tx = InviteClientTransaction.start(
                TransactionTestSupport.request(SipMethod.INVITE, "z9hG4bK-i3"),
                TransactionTestSupport.UDP_PEER,
                sender, timers,
                new ClientTransactionListener() {
                    @Override public void onFinal(SipResponse r) { }
                    @Override public void onTimeout() { }
                });
        SipResponse rsp = TransactionTestSupport.response(500, "Server Error");
        tx.onResponse(rsp);
        tx.onResponse(rsp);  // retransmit → must trigger another ACK
        tx.onResponse(rsp);

        long ackCount = sender.sent.stream()
                .filter(m -> m instanceof SipRequest r && r.method() == SipMethod.ACK)
                .count();
        assertThat(ackCount).isEqualTo(3);
    }

    @Test
    void wrongMethodIsRejected() {
        org.assertj.core.api.Assertions.assertThatThrownBy(() ->
                InviteClientTransaction.start(
                        TransactionTestSupport.request(SipMethod.OPTIONS, "z9hG4bK-x"),
                        TransactionTestSupport.UDP_PEER,
                        sender, timers, new ClientTransactionListener() {
                            @Override public void onFinal(SipResponse r) { }
                            @Override public void onTimeout() { }
                        }))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
