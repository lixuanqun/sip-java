/**
 * High-level UA APIs used by applications.
 *
 * <p>The first concrete target on the roadmap is a GB28181-friendly
 * UAC/UAS able to register against a domain server and exchange the
 * national-standard control messages.</p>
 */
module com.sip.ua {
    requires transitive com.sip.message;
    requires transitive com.sip.transport.api;
    requires transitive com.sip.transaction;
    requires transitive com.sip.dialog;
    requires com.sip.codec;
    requires org.slf4j;

    exports com.sip.ua;
    exports com.sip.ua.auth;
}
