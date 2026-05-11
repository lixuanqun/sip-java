package com.sip.transaction;

import java.time.Duration;

/**
 * RFC 3261 §A timer values, in millis.
 *
 * <p>The exact values used in production may be tuned by callers; the
 * constants here are the RFC defaults.</p>
 */
public final class Timing {

    /** T1 — RTT estimate (RFC 3261 §17.1.1.1). */
    public static final long T1_MS = 500;

    /** T2 — maximum retransmit interval for non-INVITE / 2xx-final
     * responses (RFC 3261 §17.1.2.2). */
    public static final long T2_MS = 4_000;

    /** T4 — maximum duration a message stays in the network (RFC 3261 §A). */
    public static final long T4_MS = 5_000;

    /** Timer A — INVITE client retransmission (initial = T1, doubles). */
    public static long timerA(int attempt) {
        return Math.min(T1_MS << attempt, T2_MS);
    }

    /** Timer B — INVITE client transaction timeout = 64 * T1. */
    public static final long TIMER_B_MS = 64 * T1_MS;

    /** Timer D — wait for response retransmissions after 3xx-6xx. */
    public static final long TIMER_D_MS_UDP = 32_000;
    public static final long TIMER_D_MS_RELIABLE = 0;

    /** Timer E — non-INVITE client retransmission (initial = T1, doubles, capped T2). */
    public static long timerE(int attempt) {
        return Math.min(T1_MS << attempt, T2_MS);
    }

    /** Timer F — non-INVITE client transaction timeout = 64 * T1. */
    public static final long TIMER_F_MS = 64 * T1_MS;

    /** Timer G — INVITE server response retransmission for 2xx (T1, doubles, cap T2). */
    public static long timerG(int attempt) {
        return Math.min(T1_MS << attempt, T2_MS);
    }

    /** Timer H — INVITE server wait for ACK = 64 * T1. */
    public static final long TIMER_H_MS = 64 * T1_MS;

    /** Timer I — wait for ACK retransmissions on UDP = T4. */
    public static final long TIMER_I_MS_UDP = T4_MS;
    public static final long TIMER_I_MS_RELIABLE = 0;

    /** Timer J — non-INVITE server lifetime = 64 * T1 on UDP, 0 on reliable. */
    public static final long TIMER_J_MS_UDP = 64 * T1_MS;
    public static final long TIMER_J_MS_RELIABLE = 0;

    /** Timer K — non-INVITE client wait for retransmissions = T4 on UDP. */
    public static final long TIMER_K_MS_UDP = T4_MS;
    public static final long TIMER_K_MS_RELIABLE = 0;

    private Timing() { }

    public static Duration ms(long millis) {
        return Duration.ofMillis(millis);
    }
}
