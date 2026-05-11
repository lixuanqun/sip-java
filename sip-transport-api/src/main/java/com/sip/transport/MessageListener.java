package com.sip.transport;

/**
 * Receives messages from a {@link Transport}.
 *
 * <p>The contract is one-shot per call and the listener is expected to
 * complete quickly. Long-running work should be dispatched onto a
 * virtual-thread executor managed by the caller.</p>
 */
@FunctionalInterface
public interface MessageListener {

    void onMessage(InboundMessage inbound);

    /**
     * Invoked when a low-level I/O error is observed for a peer connection.
     * Default implementation is a no-op so that listeners can opt in.
     */
    default void onError(Endpoint peer, Throwable error) { }
}
