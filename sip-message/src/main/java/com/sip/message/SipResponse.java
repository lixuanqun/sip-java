package com.sip.message;

import com.sip.message.header.Headers;

import java.util.Objects;

/**
 * A SIP response (RFC 3261 §7.2).
 *
 * <p>The Status-Line is {@code SIP-Version SP Status-Code SP Reason-Phrase CRLF}.
 * Status codes are constrained to 100..699 per RFC 3261 §21.</p>
 */
public record SipResponse(
        SipVersion version,
        int status,
        String reason,
        Headers headers,
        byte[] body) implements SipMessage {

    public SipResponse {
        Objects.requireNonNull(version, "version");
        Objects.requireNonNull(reason, "reason");
        Objects.requireNonNull(headers, "headers");
        if (status < 100 || status > 699) {
            throw new IllegalArgumentException("status out of range [100,699]: " + status);
        }
        body = body == null ? new byte[0] : body.clone();
    }

    @Override
    public byte[] body() {
        return body.clone();
    }

    public StatusClass statusClass() {
        return StatusClass.of(status);
    }

    public boolean isProvisional() { return statusClass() == StatusClass.PROVISIONAL; }
    public boolean isSuccess()     { return statusClass() == StatusClass.SUCCESS; }
    public boolean isRedirect()    { return statusClass() == StatusClass.REDIRECTION; }
    public boolean isClientError() { return statusClass() == StatusClass.CLIENT_ERROR; }
    public boolean isServerError() { return statusClass() == StatusClass.SERVER_ERROR; }
    public boolean isGlobalFailure() { return statusClass() == StatusClass.GLOBAL_FAILURE; }
    public boolean isFinal()       { return status >= 200; }

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {
        private SipVersion version = SipVersion.SIP_2_0;
        private int status = 200;
        private String reason = "OK";
        private Headers headers = Headers.empty();
        private byte[] body = new byte[0];

        Builder() { }

        public Builder version(SipVersion v)     { this.version = v; return this; }
        public Builder status(int s)             { this.status = s; return this; }
        public Builder reason(String r)          { this.reason = r; return this; }
        public Builder headers(Headers h)        { this.headers = h; return this; }
        public Builder body(byte[] b)            { this.body = b; return this; }

        public SipResponse build() {
            return new SipResponse(version, status, reason, headers, body);
        }
    }

    /** RFC 3261 §7.2 — the first digit groups responses into six classes. */
    public enum StatusClass {
        PROVISIONAL,
        SUCCESS,
        REDIRECTION,
        CLIENT_ERROR,
        SERVER_ERROR,
        GLOBAL_FAILURE;

        public static StatusClass of(int status) {
            return switch (status / 100) {
                case 1 -> PROVISIONAL;
                case 2 -> SUCCESS;
                case 3 -> REDIRECTION;
                case 4 -> CLIENT_ERROR;
                case 5 -> SERVER_ERROR;
                case 6 -> GLOBAL_FAILURE;
                default -> throw new IllegalArgumentException("invalid status: " + status);
            };
        }
    }
}
