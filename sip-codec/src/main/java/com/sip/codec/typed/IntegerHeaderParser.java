package com.sip.codec.typed;

import com.sip.codec.SipCodecException;
import com.sip.message.header.HeaderName;
import com.sip.message.header.Headers;

import java.util.Optional;

/**
 * Helpers for simple integer headers (Max-Forwards, Expires, Content-Length).
 */
public final class IntegerHeaderParser {

    private IntegerHeaderParser() { }

    public static Optional<Integer> maxForwards(Headers h) {
        return h.first(HeaderName.MAX_FORWARDS).map(r -> parseInt(r.value(), 0, 255,
                "Max-Forwards"));
    }

    public static Optional<Integer> expires(Headers h) {
        return h.first(HeaderName.EXPIRES).map(r -> parseInt(r.value(), 0, Integer.MAX_VALUE,
                "Expires"));
    }

    public static Optional<Integer> contentLength(Headers h) {
        return h.first(HeaderName.CONTENT_LENGTH).map(r -> parseInt(r.value(), 0,
                Integer.MAX_VALUE, "Content-Length"));
    }

    static int parseInt(String text, int min, int max, String headerName) {
        String s = text.trim();
        int v;
        try {
            v = Integer.parseInt(s);
        } catch (NumberFormatException e) {
            throw new SipCodecException(
                    SipCodecException.Category.MALFORMED_HEADER, -1,
                    headerName + " is not an integer: '" + s + "'", e);
        }
        if (v < min || v > max) {
            throw new SipCodecException(
                    SipCodecException.Category.MALFORMED_HEADER, -1,
                    headerName + " out of range [" + min + "," + max + "]: " + v);
        }
        return v;
    }
}
