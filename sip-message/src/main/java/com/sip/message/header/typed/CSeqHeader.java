package com.sip.message.header.typed;

import com.sip.message.SipMethod;

import java.util.Objects;

/**
 * Typed view of a CSeq header (RFC 3261 §20.16, §25 ABNF).
 *
 * <pre>
 *   CSeq  =  "CSeq" HCOLON 1*DIGIT LWS Method
 * </pre>
 *
 * @param sequence non-negative sequence number; must fit in 32 bits (per RFC)
 * @param method   the request method this CSeq tracks
 */
public record CSeqHeader(long sequence, SipMethod method) {

    /** RFC 3261 §8.1.1.5: sequence numbers MUST be less than 2^31. */
    public static final long MAX_SEQUENCE = (1L << 31) - 1;

    public CSeqHeader {
        Objects.requireNonNull(method, "method");
        if (sequence < 0 || sequence > MAX_SEQUENCE) {
            throw new IllegalArgumentException(
                    "CSeq sequence out of range [0," + MAX_SEQUENCE + "]: " + sequence);
        }
    }

    public String asWire() {
        return sequence + " " + method.name();
    }
}
