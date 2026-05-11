package com.sip.message.header;

import java.util.Objects;

/**
 * An unparsed header field, preserving the original textual value.
 *
 * <p>The codec produces {@link RawHeader} instances for every header line.
 * Typed accessors elsewhere in the API parse on demand and cache the result.
 * This separation keeps the message model dependency-free and allows lazy /
 * tolerant parsing of unknown or malformed extension headers.</p>
 *
 * @param name  the header name (case-insensitive)
 * @param value the verbatim, unfolded value (LWS already collapsed to a
 *              single SP per RFC 3261 §7.3.1)
 */
public record RawHeader(HeaderName name, String value) {

    public RawHeader {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(value, "value");
    }

    /** Convenience constructor that resolves the header name from a string. */
    public static RawHeader of(String name, String value) {
        return new RawHeader(HeaderName.of(name), value);
    }
}
