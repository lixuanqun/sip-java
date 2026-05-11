package com.sip.transport.nio;

import com.sip.message.SipMessage;
import com.sip.transport.Endpoint;
import com.sip.transport.MessageListener;
import com.sip.transport.Transport;
import com.sip.transport.TransportType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.concurrent.CompletableFuture;

/**
 * UDP transport built directly on NIO {@link java.nio.channels.DatagramChannel}.
 *
 * <p>The implementation lands in the next iteration. The shape of the class
 * is locked in now so higher layers can compile against it.</p>
 *
 * <h2>Design notes</h2>
 * <ul>
 *   <li>One {@code DatagramChannel} per bound endpoint.</li>
 *   <li>A single dedicated platform thread runs the read loop. Each received
 *       datagram is handed off to a virtual thread for parsing and dispatch.</li>
 *   <li>Outbound sends are non-blocking on the kernel side; we never block
 *       the carrier thread.</li>
 *   <li>UDP MTU guard (RFC 3261 §18.1.1): messages near the MTU are flagged
 *       and may trigger a downgrade to TCP at a higher layer.</li>
 * </ul>
 */
public final class NioUdpTransport implements Transport {

    private static final Logger log = LoggerFactory.getLogger(NioUdpTransport.class);

    private final InetSocketAddress bindAddress;
    private volatile MessageListener listener;
    private volatile Endpoint local;

    public NioUdpTransport(InetSocketAddress bindAddress) {
        this.bindAddress = bindAddress;
    }

    @Override
    public TransportType type() {
        return TransportType.UDP;
    }

    @Override
    public Endpoint local() {
        return local;
    }

    @Override
    public CompletableFuture<Void> start() {
        log.debug("UDP transport scaffold for {}", bindAddress);
        return CompletableFuture.failedFuture(
                new UnsupportedOperationException(
                        "NioUdpTransport is a scaffold; binding lands in the next iteration."));
    }

    @Override
    public CompletableFuture<Void> send(SipMessage message, Endpoint peer) {
        return CompletableFuture.failedFuture(
                new UnsupportedOperationException(
                        "NioUdpTransport.send not yet implemented."));
    }

    @Override
    public void listener(MessageListener listener) {
        this.listener = listener;
    }

    @Override
    public void close() throws IOException {
        log.debug("UDP transport close (no-op while scaffold)");
    }
}
