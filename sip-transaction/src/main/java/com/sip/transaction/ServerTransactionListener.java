package com.sip.transaction;

import com.sip.message.SipRequest;

/**
 * Callbacks delivered by a server transaction to the Transaction User (TU).
 */
public interface ServerTransactionListener {

    /** A new request was received that should be handled by this TU. */
    void onRequest(SipRequest request);

    /** Retransmission of the same request; TU may ignore. */
    default void onRetransmit(SipRequest request) { }

    /** Transaction is being torn down (timeout, ACK, etc.). */
    default void onTerminate(TransactionState terminalState) { }
}
