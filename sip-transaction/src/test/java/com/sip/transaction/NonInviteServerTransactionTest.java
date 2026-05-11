package com.sip.transaction;

import com.sip.message.SipMethod;
import com.sip.message.SipRequest;
import com.sip.message.SipResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class NonInviteServerTransactionTest {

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
    void deliversInitialRequestToListener() {
        AtomicReference<SipRequest> seen = new AtomicReference<>();
        SipRequest req = TransactionTestSupport.request(SipMethod.OPTIONS, "z9hG4bK-ns1");
        NonInviteServerTransaction.accept(
                req, TransactionTestSupport.UDP_PEER, sender, timers,
                new ServerTransactionListener() {
                    @Override public void onRequest(SipRequest r) { seen.set(r); }
                });
        assertThat(seen.get()).isSameAs(req);
    }

    @Test
    @Timeout(value = 5, unit = TimeUnit.SECONDS)
    void finalResponseTransitionsToCompleted() {
        NonInviteServerTransaction tx = NonInviteServerTransaction.accept(
                TransactionTestSupport.request(SipMethod.OPTIONS, "z9hG4bK-ns2"),
                TransactionTestSupport.UDP_PEER, sender, timers,
                new ServerTransactionListener() {
                    @Override public void onRequest(SipRequest r) { }
                });
        tx.sendResponse(TransactionTestSupport.response(200, "OK"));
        assertThat(tx.state()).isEqualTo(TransactionState.COMPLETED);
    }

    @Test
    @Timeout(value = 5, unit = TimeUnit.SECONDS)
    void retransmittedRequestInCompletedResendsLastResponse() {
        SipRequest req = TransactionTestSupport.request(SipMethod.OPTIONS, "z9hG4bK-ns3");
        AtomicInteger retransmits = new AtomicInteger();
        NonInviteServerTransaction tx = NonInviteServerTransaction.accept(
                req, TransactionTestSupport.UDP_PEER, sender, timers,
                new ServerTransactionListener() {
                    @Override public void onRequest(SipRequest r) { }
                    @Override public void onRetransmit(SipRequest r) {
                        retransmits.incrementAndGet();
                    }
                });
        tx.sendResponse(TransactionTestSupport.response(200, "OK"));
        int sentBefore = sender.sent.size();
        tx.onRequest(req);
        tx.onRequest(req);
        assertThat(retransmits.get()).isEqualTo(2);
        assertThat(sender.sent.size()).isEqualTo(sentBefore + 2);
    }
}
