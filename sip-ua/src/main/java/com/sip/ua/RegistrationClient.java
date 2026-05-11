package com.sip.ua;

import com.sip.codec.SipParser;
import com.sip.message.SipMethod;
import com.sip.message.SipRequest;
import com.sip.message.SipResponse;
import com.sip.message.SipVersion;
import com.sip.message.header.HeaderName;
import com.sip.message.header.Headers;
import com.sip.message.uri.SipUri;
import com.sip.transaction.ClientTransactionListener;
import com.sip.transaction.MessageSender;
import com.sip.transaction.NonInviteClientTransaction;
import com.sip.transaction.TimerScheduler;
import com.sip.transport.Endpoint;
import com.sip.ua.auth.DigestChallenge;
import com.sip.ua.auth.DigestCredentials;
import com.sip.ua.auth.DigestResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * REGISTER client (RFC 3261 §10) with one-shot Digest authentication retry
 * (RFC 3261 §22.1, RFC 7616 algorithms).
 *
 * <p>Usage:</p>
 * <pre>{@code
 *   RegistrationClient client = new RegistrationClient(sender, timers);
 *   client.register(
 *       SipUri.parse("sip:registrar.example.com"),
 *       SipUri.parse("sip:alice@example.com"),
 *       SipUri.parse("sip:alice@pc.example.com"),
 *       3600,
 *       new DigestCredentials("alice", "secret"),
 *       registrarEndpoint)
 *     .thenAccept(response -> ...);
 * }</pre>
 */
public final class RegistrationClient {

    private static final Logger log = LoggerFactory.getLogger(RegistrationClient.class);

    private final MessageSender sender;
    private final TimerScheduler timers;
    private final AtomicInteger nonceCount = new AtomicInteger();
    private final AtomicInteger cseq = new AtomicInteger();

    public RegistrationClient(MessageSender sender, TimerScheduler timers) {
        this.sender = sender;
        this.timers = timers;
    }

    /**
     * Sends a REGISTER and, if challenged with 401/407, retries once with
     * Digest credentials.
     *
     * @param registrar    the registrar URI (used as Request-URI)
     * @param addressOfRecord the URI of the user to register
     * @param contact      the SIP URI through which the user can be reached
     * @param expiresSec   requested registration lifetime
     * @param credentials  user credentials, used only when challenged
     * @param peer         the transport endpoint to send the REGISTER to
     * @return the final response (may itself still be 401/407 if the
     *         second attempt also fails — caller decides what to do)
     */
    public CompletableFuture<SipResponse> register(
            SipUri registrar,
            SipUri addressOfRecord,
            SipUri contact,
            int expiresSec,
            DigestCredentials credentials,
            Endpoint peer) {

        String callId = newCallId();
        String fromTag = newTag();
        CompletableFuture<SipResponse> future = new CompletableFuture<>();

        SipRequest first = buildRegister(registrar, addressOfRecord, contact,
                expiresSec, callId, fromTag, peer, null);

        sendTransaction(first, peer, future, (initial401Or407, challengeHeader) -> {
            SipRequest second = buildRegister(registrar, addressOfRecord, contact,
                    expiresSec, callId, fromTag, peer, challengeHeader);
            // Add Authorization / Proxy-Authorization computed from challenge.
            DigestChallenge ch = DigestChallenge.parse(challengeHeader.value());
            String authValue = DigestResponse.authorizationHeader(
                    "REGISTER", registrar.asWire(),
                    nonceCount.incrementAndGet(), ch, credentials);
            String headerName = challengeHeader.name().lowercase()
                    .equals("proxy-authenticate") ? "Proxy-Authorization" : "Authorization";
            Headers withAuth = second.headers().toBuilder()
                    .add(headerName, authValue)
                    .build();
            SipRequest authed = new SipRequest(
                    second.method(), second.requestUri(), second.version(),
                    withAuth, second.body());
            sendTransaction(authed, peer, future, (rsp, header) -> {
                // Don't retry a second time — bail out with the response as-is.
                future.complete(rsp);
            });
        });

        return future;
    }

    private void sendTransaction(SipRequest request, Endpoint peer,
                                  CompletableFuture<SipResponse> future,
                                  java.util.function.BiConsumer<SipResponse,
                                          com.sip.message.header.RawHeader> on401Or407) {
        NonInviteClientTransaction.start(request, peer, sender, timers,
                new ClientTransactionListener() {
                    @Override
                    public void onFinal(SipResponse response) {
                        int status = response.status();
                        if (status == 401 || status == 407) {
                            HeaderName which = status == 401
                                    ? HeaderName.WWW_AUTHENTICATE
                                    : HeaderName.PROXY_AUTHENTICATE;
                            response.headers().first(which).ifPresentOrElse(
                                    h -> on401Or407.accept(response, h),
                                    () -> future.complete(response));
                        } else {
                            future.complete(response);
                        }
                    }

                    @Override
                    public void onTimeout() {
                        future.completeExceptionally(
                                new SipTimeoutException("REGISTER timed out"));
                    }

                    @Override
                    public void onTransportError(Throwable error) {
                        future.completeExceptionally(error);
                    }
                });
    }

    private SipRequest buildRegister(SipUri registrar, SipUri aor, SipUri contact,
                                      int expiresSec, String callId, String fromTag,
                                      Endpoint peer, Object reused /* unused */) {
        int currentCseq = cseq.incrementAndGet();
        Headers headers = Headers.builder()
                .add("Via", "SIP/2.0/" + peer.transport().name() + " "
                        + peer.host() + ":" + peer.port() + ";branch=" + Branch.newBranch()
                        + ";rport")
                .add("Max-Forwards", "70")
                .add("From", "<" + aor.asWire() + ">;tag=" + fromTag)
                .add("To", "<" + aor.asWire() + ">")
                .add("Call-ID", callId)
                .add("CSeq", currentCseq + " REGISTER")
                .add("Contact", "<" + contact.asWire() + ">")
                .add("Expires", String.valueOf(expiresSec))
                .add("User-Agent", SipStackInfo.userAgent())
                .build();
        return new SipRequest(SipMethod.REGISTER, registrar, SipVersion.SIP_2_0,
                headers, new byte[0]);
    }

    /** Convenience: parse a wire-format response. */
    public static SipResponse parseResponse(byte[] bytes) {
        return (SipResponse) SipParser.parse(bytes);
    }

    private static String newCallId() {
        return java.util.UUID.randomUUID() + "@sipstack";
    }

    private static String newTag() {
        return Long.toHexString(new java.security.SecureRandom().nextLong() & Long.MAX_VALUE);
    }

    public static final class SipTimeoutException extends RuntimeException {
        public SipTimeoutException(String message) { super(message); }
    }
}
