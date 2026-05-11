/**
 * Immutable SIP message model: methods, URIs, headers, requests, responses.
 * <p>
 * This module is the foundation of the stack and must remain dependency-free
 * (apart from {@code java.base}). No logging, no networking, no framework imports.
 */
module com.sip.message {
    exports com.sip.message;
    exports com.sip.message.header;
    exports com.sip.message.header.typed;
    exports com.sip.message.uri;
}
