package com.sip.message.uri;

/**
 * Abstract base for URIs that may appear in a SIP Request-Line or header
 * (RFC 3261 §19.1).
 *
 * <p>SIP messages can carry {@code sip:}, {@code sips:}, {@code tel:}, and
 * absolute URIs in general. This sealed hierarchy keeps message types total
 * while leaving room for additional schemes to be added without touching
 * call sites that already pattern-match on the known cases.</p>
 */
public sealed interface Uri permits SipUri, OpaqueUri {

    /** URI scheme, lowercase (e.g. {@code sip}, {@code sips}, {@code tel}). */
    String scheme();

    /**
     * Returns the canonical wire representation of this URI, suitable for
     * appearing in a Request-Line or a header field value (e.g.
     * {@code "sip:alice@atlanta.example.com"}).
     *
     * <p>The output of this method round-trips through the URI parser
     * for any URI the parser accepted, modulo whitespace normalisation
     * described in RFC 3261 §19.1.4.</p>
     */
    String asWire();
}
