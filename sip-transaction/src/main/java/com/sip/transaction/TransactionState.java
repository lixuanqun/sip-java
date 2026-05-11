package com.sip.transaction;

/**
 * Combined state vocabulary for all four RFC 3261 §17 transaction FSMs.
 *
 * <p>Not every state applies to every FSM; the variant comments call out
 * which kind uses which.</p>
 */
public enum TransactionState {
    /** INVITE client: send INVITE, await provisional. */
    CALLING,
    /** Non-INVITE client: send request, await provisional. */
    TRYING,
    /** Both clients & both servers: received provisional. */
    PROCEEDING,
    /** Both clients & both servers: final 2xx-6xx sent/received. */
    COMPLETED,
    /** INVITE server only: ACK received for 2xx (transaction kept for retransmits). */
    CONFIRMED,
    /** Terminal — transaction is dead and may be removed from the table. */
    TERMINATED
}
