package com.sip.ua;

import java.security.SecureRandom;
import java.util.HexFormat;

/**
 * Generates RFC 3261 §8.1.1.7-compliant Via branch parameters
 * (must start with magic cookie {@code z9hG4bK} and be globally unique
 * for any colliding {@code Request-URI + To + From + Call-ID + CSeq}).
 */
public final class Branch {

    private static final SecureRandom RNG = new SecureRandom();
    private static final HexFormat HEX = HexFormat.of();

    private Branch() { }

    public static String newBranch() {
        byte[] random = new byte[12];
        RNG.nextBytes(random);
        return "z9hG4bK-" + HEX.formatHex(random);
    }
}
