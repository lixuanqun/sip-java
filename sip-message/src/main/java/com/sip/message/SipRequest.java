package com.sip.message;

import com.sip.message.header.Headers;
import com.sip.message.uri.Uri;

import java.util.Objects;

/**
 * A SIP request (RFC 3261 §7.1).
 *
 * <p>The Request-Line is {@code Method SP Request-URI SP SIP-Version CRLF}.
 * This record stores those three components alongside the headers and body.
 * Construction is via the codec or the {@link #builder()}; all instances are
 * immutable.</p>
 *
 * <p>Defensive copying of the body is intentional: callers occasionally
 * mutate buffers (e.g. SDP renegotiation) and we want the message snapshot
 * to be stable.</p>
 */
public record SipRequest(
        SipMethod method,
        Uri requestUri,
        SipVersion version,
        Headers headers,
        byte[] body) implements SipMessage {

    public SipRequest {
        Objects.requireNonNull(method, "method");
        Objects.requireNonNull(requestUri, "requestUri");
        Objects.requireNonNull(version, "version");
        Objects.requireNonNull(headers, "headers");
        body = body == null ? new byte[0] : body.clone();
    }

    @Override
    public byte[] body() {
        return body.clone();
    }

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {
        private SipMethod method;
        private Uri requestUri;
        private SipVersion version = SipVersion.SIP_2_0;
        private Headers headers = Headers.empty();
        private byte[] body = new byte[0];

        Builder() { }

        public Builder method(SipMethod method)      { this.method = method; return this; }
        public Builder requestUri(Uri requestUri)    { this.requestUri = requestUri; return this; }
        public Builder version(SipVersion version)   { this.version = version; return this; }
        public Builder headers(Headers headers)      { this.headers = headers; return this; }
        public Builder body(byte[] body)             { this.body = body; return this; }

        public SipRequest build() {
            return new SipRequest(method, requestUri, version, headers, body);
        }
    }
}
