package com.sip.transport;

import com.sip.message.SipMessage;

import java.time.Instant;
import java.util.Objects;

/**
 * A SIP message received from the network.
 *
 * <p>Captures the raw {@link SipMessage} alongside the peer endpoint, the
 * local endpoint that received it, and the receive timestamp. These three
 * pieces of metadata are required by higher layers:</p>
 *
 * <ul>
 *   <li>Transaction layer: select source / response routing (RFC 3261 §18).</li>
 *   <li>Dialog layer: derive {@code received} / {@code rport} (RFC 3581).</li>
 *   <li>Timers and metrics: use {@code receivedAt} as the reference time.</li>
 * </ul>
 */
public record InboundMessage(
        SipMessage message,
        Endpoint peer,
        Endpoint local,
        Instant receivedAt) {

    public InboundMessage {
        Objects.requireNonNull(message, "message");
        Objects.requireNonNull(peer, "peer");
        Objects.requireNonNull(local, "local");
        Objects.requireNonNull(receivedAt, "receivedAt");
    }
}
