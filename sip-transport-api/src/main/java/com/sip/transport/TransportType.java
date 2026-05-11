package com.sip.transport;

/**
 * SIP transport protocols recognized by the stack (RFC 3261 §18, RFC 7118).
 *
 * <p>{@link #SCTP} is reserved for future use and not enabled by the default
 * NIO transport implementation.</p>
 */
public enum TransportType {
    UDP,
    TCP,
    TLS,
    WS,
    WSS,
    SCTP;

    /** {@code true} when this transport is reliable (RFC 3261 §17.1.1.2). */
    public boolean isReliable() {
        return this != UDP;
    }

    /** {@code true} when this transport carries TLS (RFC 3261 §26, RFC 7118). */
    public boolean isSecure() {
        return this == TLS || this == WSS;
    }
}
