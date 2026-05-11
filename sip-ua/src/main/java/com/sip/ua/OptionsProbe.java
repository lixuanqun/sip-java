package com.sip.ua;

import com.sip.message.SipMethod;
import com.sip.message.SipRequest;
import com.sip.message.SipResponse;
import com.sip.message.SipVersion;
import com.sip.message.header.Headers;
import com.sip.message.uri.SipUri;
import com.sip.transaction.ClientTransactionListener;
import com.sip.transaction.MessageSender;
import com.sip.transaction.NonInviteClientTransaction;
import com.sip.transaction.TimerScheduler;
import com.sip.transport.Endpoint;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * OPTIONS probe — RFC 3261 §11.
 *
 * <p>Used to check reachability / capabilities of a SIP peer. Returns the
 * final response (or completes exceptionally on timeout / transport
 * error).</p>
 */
public final class OptionsProbe {

    private final MessageSender sender;
    private final TimerScheduler timers;
    private final AtomicInteger cseq = new AtomicInteger();

    public OptionsProbe(MessageSender sender, TimerScheduler timers) {
        this.sender = sender;
        this.timers = timers;
    }

    public CompletableFuture<SipResponse> probe(SipUri targetUri,
                                                 SipUri localAor,
                                                 Endpoint peer) {
        CompletableFuture<SipResponse> future = new CompletableFuture<>();
        int currentCseq = cseq.incrementAndGet();
        Headers headers = Headers.builder()
                .add("Via", "SIP/2.0/" + peer.transport().name() + " "
                        + peer.host() + ":" + peer.port()
                        + ";branch=" + Branch.newBranch() + ";rport")
                .add("Max-Forwards", "70")
                .add("From", "<" + localAor.asWire() + ">;tag=" + newTag())
                .add("To", "<" + targetUri.asWire() + ">")
                .add("Call-ID", java.util.UUID.randomUUID() + "@sipstack")
                .add("CSeq", currentCseq + " OPTIONS")
                .add("Accept", "application/sdp")
                .add("User-Agent", SipStackInfo.userAgent())
                .build();
        SipRequest req = new SipRequest(SipMethod.OPTIONS, targetUri,
                SipVersion.SIP_2_0, headers, new byte[0]);

        NonInviteClientTransaction.start(req, peer, sender, timers,
                new ClientTransactionListener() {
                    @Override public void onFinal(SipResponse r) { future.complete(r); }
                    @Override public void onTimeout() {
                        future.completeExceptionally(
                                new RegistrationClient.SipTimeoutException("OPTIONS timed out"));
                    }
                    @Override public void onTransportError(Throwable error) {
                        future.completeExceptionally(error);
                    }
                });
        return future;
    }

    private static String newTag() {
        return Long.toHexString(
                new java.security.SecureRandom().nextLong() & Long.MAX_VALUE);
    }
}
