package com.sip.ua;

/**
 * Build-time metadata for the SIP stack.
 *
 * <p>Acts as both the human-readable version anchor and the JPMS-mandated
 * non-empty type for the {@code com.sip.ua} package.</p>
 */
public final class SipStackInfo {

    /** Semantic version of the published artifacts. */
    public static final String VERSION = "0.1.0-SNAPSHOT";

    /** Project codename. */
    public static final String NAME = "sip-stack";

    private SipStackInfo() { }
}
