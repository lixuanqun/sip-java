package com.sip.transport;

import com.sip.message.SipMessage;

import java.io.IOException;
import java.util.concurrent.CompletableFuture;

/**
 * Pluggable transport. One instance binds a single local endpoint
 * ({@code transport + host:port}) and exposes send/receive APIs.
 *
 * <p>Implementations:</p>
 * <ul>
 *   <li>{@code sip-transport-nio} — JDK 21 NIO + virtual threads (default).</li>
 *   <li>{@code sip-transport-netty} — optional, for extreme throughput.</li>
 *   <li>Tests may provide in-memory implementations that loop messages
 *       between paired endpoints.</li>
 * </ul>
 *
 * <p>{@link AutoCloseable} so transports can be used in try-with-resources
 * and integration tests can deterministically tear them down.</p>
 */
public interface Transport extends AutoCloseable {

    /** The transport type this implementation serves. */
    TransportType type();

    /** The bound local endpoint. Valid only after {@link #start()} completes. */
    Endpoint local();

    /**
     * Binds the socket(s) and begins accepting traffic.
     *
     * <p>The returned future completes when the transport is ready to send
     * and receive. Failures (e.g. address in use) complete the future
     * exceptionally.</p>
     */
    CompletableFuture<Void> start();

    /**
     * Sends {@code message} to {@code peer}. For connection-oriented
     * transports the implementation transparently opens or reuses a
     * connection per RFC 5923. Completion of the future indicates the bytes
     * are handed to the kernel; it is not a delivery acknowledgement.
     */
    CompletableFuture<Void> send(SipMessage message, Endpoint peer);

    /** Registers a listener; replaces any previous registration. */
    void listener(MessageListener listener);

    @Override
    void close() throws IOException;
}
