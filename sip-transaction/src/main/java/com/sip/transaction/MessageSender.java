package com.sip.transaction;

import com.sip.message.SipMessage;
import com.sip.transport.Endpoint;

import java.util.concurrent.CompletableFuture;

/**
 * Outbound-only view of the transport. Transaction FSMs depend on this
 * abstraction (not on {@code Transport}) so they can be unit tested with
 * an in-memory implementation.
 */
@FunctionalInterface
public interface MessageSender {
    CompletableFuture<Void> send(SipMessage message, Endpoint peer);
}
