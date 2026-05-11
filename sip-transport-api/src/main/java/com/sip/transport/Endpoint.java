package com.sip.transport;

import java.net.InetSocketAddress;
import java.util.Objects;

/**
 * A network endpoint: transport + host + port.
 *
 * <p>Carries enough information to drive RFC 3261 §18 send rules and the
 * {@code Via} {@code sent-by} computation without exposing the underlying
 * I/O implementation.</p>
 */
public record Endpoint(TransportType transport, InetSocketAddress address) {

    public Endpoint {
        Objects.requireNonNull(transport, "transport");
        Objects.requireNonNull(address, "address");
    }

    public String host() {
        return address.getHostString();
    }

    public int port() {
        return address.getPort();
    }
}
