package com.sip.transaction;

import com.sip.message.SipMessage;
import com.sip.message.SipMethod;
import com.sip.message.SipRequest;
import com.sip.message.SipResponse;
import com.sip.message.SipVersion;
import com.sip.message.header.Headers;
import com.sip.message.uri.SipUri;
import com.sip.transport.Endpoint;
import com.sip.transport.TransportType;

import java.net.InetSocketAddress;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Test helpers for the transaction FSMs.
 *
 * <p>Provides a {@link RecordingSender} that captures every outbound
 * message in order, and small builders for canonical request/response
 * messages.</p>
 */
final class TransactionTestSupport {

    private TransactionTestSupport() { }

    static final Endpoint UDP_PEER = new Endpoint(TransportType.UDP,
            new InetSocketAddress("127.0.0.1", 5060));
    static final Endpoint TCP_PEER = new Endpoint(TransportType.TCP,
            new InetSocketAddress("127.0.0.1", 5060));

    /**
     * Captures every outbound send. Defaults to immediate success;
     * tests can override {@link #failNextWith(Throwable)} to simulate
     * transport failure.
     */
    static final class RecordingSender implements MessageSender {
        final List<SipMessage> sent = new CopyOnWriteArrayList<>();
        private final AtomicReference<Throwable> nextFailure = new AtomicReference<>();

        @Override
        public CompletableFuture<Void> send(SipMessage message, Endpoint peer) {
            sent.add(message);
            Throwable err = nextFailure.getAndSet(null);
            if (err != null) {
                return CompletableFuture.failedFuture(err);
            }
            return CompletableFuture.completedFuture(null);
        }

        void failNextWith(Throwable t) {
            nextFailure.set(t);
        }
    }

    static SipRequest request(SipMethod method, String branch) {
        return new SipRequest(
                method,
                SipUri.builder().host("target.example").build(),
                SipVersion.SIP_2_0,
                Headers.builder()
                        .add("Via", "SIP/2.0/UDP host;branch=" + branch)
                        .add("From", "<sip:a@example>;tag=t1")
                        .add("To", "<sip:b@example>")
                        .add("Call-ID", "test@example")
                        .add("CSeq", "1 " + method.name())
                        .add("Max-Forwards", "70")
                        .build(),
                new byte[0]);
    }

    static SipResponse response(int status, String reason) {
        return SipResponse.builder()
                .status(status)
                .reason(reason)
                .headers(Headers.builder()
                        .add("Via", "SIP/2.0/UDP host;branch=z9hG4bK-test")
                        .add("From", "<sip:a@example>;tag=t1")
                        .add("To", "<sip:b@example>;tag=t2")
                        .add("Call-ID", "test@example")
                        .add("CSeq", "1 INVITE")
                        .build())
                .build();
    }
}
