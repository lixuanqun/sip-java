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
}
