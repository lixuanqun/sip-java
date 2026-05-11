/**
 * Dialog layer (RFC 3261 §12).
 */
module com.sip.dialog {
    requires transitive com.sip.message;
    requires transitive com.sip.transaction;
    requires com.sip.codec;
    requires org.slf4j;

    exports com.sip.dialog;
}
