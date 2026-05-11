/**
 * Transaction layer (RFC 3261 §17).
 *
 * <p>Owns the four FSMs (INVITE-client, INVITE-server, Non-INVITE-client,
 * Non-INVITE-server), the eleven timers (A..K), and the transaction table.</p>
 */
module com.sip.transaction {
    requires transitive com.sip.message;
    requires transitive com.sip.transport.api;
    requires com.sip.codec;
    requires org.slf4j;

    exports com.sip.transaction;
}
