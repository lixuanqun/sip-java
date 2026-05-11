package com.sip.codec;

/**
 * Thrown when wire-format bytes cannot be parsed into a valid SIP message,
 * or when a message cannot be serialized.
 *
 * <p>The codec aims to be tolerant of common deviations described in
 * RFC 5118 / RFC 4475, but malformed input that prevents safe interpretation
 * must surface as an exception.</p>
 */
public class SipCodecException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public SipCodecException(String message) {
        super(message);
    }

    public SipCodecException(String message, Throwable cause) {
        super(message, cause);
    }
}
