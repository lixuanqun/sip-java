package com.sip.ua;

/**
 * Build-time metadata for the SIP stack.
 */
public final class SipStackInfo {

    public static final String VERSION = "0.1.0-SNAPSHOT";
    public static final String NAME = "sip-stack";

    /** Default User-Agent / Server header value. */
    public static String userAgent() {
        return NAME + "/" + VERSION;
    }

    private SipStackInfo() { }
}
