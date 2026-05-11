package com.sip.message.header.typed;

import java.util.Objects;

/**
 * Host + optional port pair used by Via {@code sent-by} and Contact host
 * components (RFC 3261 §25 {@code host:port} ABNF).
 *
 * @param host hostname, IPv4 address, or bracketed IPv6 reference
 *             ({@code [2001:db8::1]})
 * @param port {@code -1} when the port is not declared
 */
public record HostPort(String host, int port) {

    public HostPort {
        Objects.requireNonNull(host, "host");
        if (host.isEmpty()) {
            throw new IllegalArgumentException("host must not be empty");
        }
        if (port < -1 || port > 65535) {
            throw new IllegalArgumentException("invalid port: " + port);
        }
    }

    public static HostPort of(String host) {
        return new HostPort(host, -1);
    }

    public static HostPort of(String host, int port) {
        return new HostPort(host, port);
    }

    public boolean hasPort() {
        return port >= 0;
    }

    /** Canonical wire form: {@code host} or {@code host:port}. */
    public String asWire() {
        return port >= 0 ? host + ":" + port : host;
    }
}
