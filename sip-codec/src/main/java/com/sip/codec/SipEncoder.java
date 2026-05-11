package com.sip.codec;

import com.sip.message.SipMessage;

/**
 * Hand-written SIP wire-format encoder.
 *
 * <p>The encoder is responsible for producing on-the-wire bytes that
 * round-trip through {@link SipParser}, and for honoring
 * {@code Content-Length} based on the actual body it serializes.</p>
 */
public final class SipEncoder {

    private SipEncoder() { }

    /** Encodes {@code message} into a freshly allocated byte array. */
    public static byte[] encode(SipMessage message) {
        throw new UnsupportedOperationException(
                "SipEncoder is a scaffold; the encoder lands in the next iteration.");
    }
}
