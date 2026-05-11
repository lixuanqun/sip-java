package com.sip.transaction;

import com.sip.codec.typed.ViaParser;
import com.sip.message.SipMethod;
import com.sip.message.SipRequest;
import com.sip.message.header.HeaderName;
import com.sip.message.header.typed.ViaHeader;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * RFC 3261 §17.1.3 / §17.2.3 transaction matching key.
 *
 * <p>For RFC 3261-compliant requests (branch starts with {@code z9hG4bK}),
 * the transaction identity is {@code (branch, sent-by, method)}. For RFC
 * 2543 compatibility we'd need a different rule — out of scope for this
 * stack.</p>
 *
 * <p>ACK matching has a special rule (RFC 3261 §17.1.3 last paragraph):
 * an ACK for a 2xx is a NEW transaction (and matches no transaction);
 * an ACK for non-2xx must match the original INVITE transaction. Callers
 * resolve this by keying ACK lookups with the INVITE method, since the
 * server-side INVITE FSM owns the non-2xx ACK reception.</p>
 *
 * @param branch the {@code branch} parameter of the top Via
 * @param sentBy the {@code sent-by} component of the top Via
 * @param method the method (or {@code INVITE} for non-2xx ACK matching)
 */
public record TransactionKey(String branch, String sentBy, SipMethod method) {

    /** RFC 3261 §8.1.1.7 — branches always start with this magic cookie. */
    public static final String RFC3261_MAGIC_COOKIE = "z9hG4bK";

    public TransactionKey {
        Objects.requireNonNull(branch, "branch");
        Objects.requireNonNull(sentBy, "sentBy");
        Objects.requireNonNull(method, "method");
    }

    /**
     * Derives the transaction key for a request as seen by a server (server
     * transaction) or for a request we just sent (client transaction).
     *
     * <p>For ACK that is meant to terminate the INVITE server transaction
     * (i.e. ACK to non-2xx), pass {@link SipMethod#INVITE} as the
     * {@code overrideMethod} so the lookup hits the originating INVITE.</p>
     */
    public static TransactionKey of(SipRequest request, SipMethod overrideMethod) {
        List<ViaHeader> vias = ViaParser.parseAll(request.headers());
        if (vias.isEmpty()) {
            throw new IllegalArgumentException(
                    "request has no Via header — cannot derive transaction key");
        }
        ViaHeader top = vias.get(0);
        String branch = top.branch().orElseThrow(() -> new IllegalArgumentException(
                "Via has no branch parameter — cannot derive transaction key"));
        if (!branch.startsWith(RFC3261_MAGIC_COOKIE)) {
            throw new IllegalArgumentException(
                    "Via branch missing RFC 3261 magic cookie '" + RFC3261_MAGIC_COOKIE
                            + "': '" + branch + "'");
        }
        SipMethod m = overrideMethod != null ? overrideMethod : request.method();
        return new TransactionKey(branch, top.sentBy().asWire(), m);
    }

    public static TransactionKey of(SipRequest request) {
        return of(request, null);
    }

    /**
     * Look up the top Via's branch directly without going through {@link #of}.
     * Useful for ACK handling (RFC 3261 §17.1.3): an ACK matches the INVITE
     * server transaction if {@code branch} and {@code sent-by} agree, even
     * though the methods differ.
     */
    public static Optional<String> topViaBranch(SipRequest request) {
        return request.headers().first(HeaderName.VIA).flatMap(raw -> {
            try {
                return ViaParser.parseAll(request.headers()).stream().findFirst()
                        .flatMap(ViaHeader::branch);
            } catch (RuntimeException e) {
                return Optional.empty();
            }
        });
    }
}
