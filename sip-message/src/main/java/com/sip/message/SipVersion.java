package com.sip.message;

/**
 * SIP protocol version (RFC 3261 §7.1). Currently only "SIP/2.0" exists.
 *
 * <p>Modeled as a sealed value type so future versions remain a single
 * extension point and pattern matching on the protocol version is total.</p>
 */
public sealed interface SipVersion permits SipVersion.Sip20 {

    /** Singleton for "SIP/2.0". */
    Sip20 SIP_2_0 = Sip20.INSTANCE;

    String literal();

    /** "SIP/2.0" — the only deployed version. */
    final class Sip20 implements SipVersion {
        static final Sip20 INSTANCE = new Sip20();

        private Sip20() { }

        @Override
        public String literal() {
            return "SIP/2.0";
        }

        @Override
        public String toString() {
            return literal();
        }
    }
}
