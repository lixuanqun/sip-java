package com.sip.message;

import com.sip.message.header.Headers;

/**
 * Base type for SIP requests and responses (RFC 3261 §7).
 *
 * <p>Sealed so that pattern matching on {@code SipMessage} is exhaustive:</p>
 *
 * {@snippet :
 *   String summary = switch (message) {
 *       case SipRequest  r -> r.method().name() + " " + r.requestUri();
 *       case SipResponse r -> r.status() + " " + r.reason();
 *   };
 * }
 */
public sealed interface SipMessage permits SipRequest, SipResponse {

    SipVersion version();

    Headers headers();

    /** Message body. Empty array means "no body" (Content-Length: 0). */
    byte[] body();

    /** Convenience: returns whether the message carries a body. */
    default boolean hasBody() {
        return body() != null && body().length > 0;
    }
}
