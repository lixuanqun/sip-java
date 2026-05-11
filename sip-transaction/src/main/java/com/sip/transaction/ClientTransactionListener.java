package com.sip.transaction;

import com.sip.message.SipResponse;

/**
 * Callbacks delivered by a client transaction to the Transaction User (TU).
 *
 * <p>The contract is one-shot per event; implementations should hand work
 * off to a virtual thread if they need to do anything non-trivial.</p>
 */
public interface ClientTransactionListener {

    /** Provisional response arrived (1xx). */
    default void onProvisional(SipResponse response) { }

    /** Final response arrived (2xx-6xx). */
    void onFinal(SipResponse response);

    /** Transaction timed out (Timer B / F). */
    void onTimeout();

    /** Transport-level failure observed; transaction is terminated. */
    default void onTransportError(Throwable error) { }
}
