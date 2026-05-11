/**
 * SIP wire-format parser and encoder.
 *
 * <p>Implementation is hand-written and intentionally avoids regular
 * expressions or parser generators. The codec accepts byte input (from
 * the network or test fixtures) and produces immutable
 * {@link com.sip.message.SipMessage} instances; the inverse direction
 * serializes a {@code SipMessage} to bytes.</p>
 */
module com.sip.codec {
    requires transitive com.sip.message;

    exports com.sip.codec;
    exports com.sip.codec.typed;
}
