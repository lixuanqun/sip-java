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
 * TCP transport built on {@link java.net.ServerSocket} + virtual threads.
 *
 * <p>One virtual thread per accepted connection, one virtual thread per
 * outbound dial. The JVM multiplexes them onto a small pool of carrier
 * threads; we never have to write event-loop code.</p>
 *
 * <p>Framing follows RFC 3261 §18.3 — the parser must consume
 * {@code Content-Length} bytes after the header CRLFCRLF.</p>
 */
public final class NioTcpTransport implements Transport {

    private static final Logger log = LoggerFactory.getLogger(NioTcpTransport.class);

    private final InetSocketAddress bindAddress;
    private volatile MessageListener listener;
    private volatile Endpoint local;

    public NioTcpTransport(InetSocketAddress bindAddress) {
        this.bindAddress = bindAddress;
    }

    @Override
    public TransportType type() {
        return TransportType.TCP;
    }

    @Override
    public Endpoint local() {
        return local;
    }

    @Override
    public CompletableFuture<Void> start() {
        log.debug("TCP transport scaffold for {}", bindAddress);
        return CompletableFuture.failedFuture(
                new UnsupportedOperationException(
                        "NioTcpTransport is a scaffold; binding lands in the next iteration."));
    }

    @Override
    public CompletableFuture<Void> send(SipMessage message, Endpoint peer) {
        return CompletableFuture.failedFuture(
                new UnsupportedOperationException(
                        "NioTcpTransport.send not yet implemented."));
    }

    @Override
    public void listener(MessageListener listener) {
        this.listener = listener;
    }

    @Override
    public void close() throws IOException {
        log.debug("TCP transport close (no-op while scaffold)");
    }
}
