package com.sip.codec.typed;

import com.sip.codec.SipCodecException;
import com.sip.message.SipMethod;
import com.sip.message.header.HeaderName;
import com.sip.message.header.Headers;
import com.sip.message.header.RawHeader;
import com.sip.message.header.typed.CSeqHeader;

import java.util.Optional;

/**
 * Parses the CSeq header (RFC 3261 §20.16):
 * <pre>
 *   CSeq  =  1*DIGIT LWS Method
 * </pre>
 */
public final class CSeqParser {

    private CSeqParser() { }

    public static Optional<CSeqHeader> parse(Headers headers) {
        return headers.first(HeaderName.CSEQ).map(CSeqParser::parse);
    }

    public static CSeqHeader parse(RawHeader raw) {
        return parse(raw.value());
    }

    public static CSeqHeader parse(String text) {
        if (text == null) {
            throw malformed("CSeq is null");
        }
        String s = text.trim();
        int sp = -1;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == ' ' || c == '\t') {
                sp = i;
                break;
            }
        }
        if (sp <= 0) {
            throw malformed("CSeq missing whitespace between sequence and method: '" + s + "'");
        }
        String seqText = s.substring(0, sp);
        long sequence;
        try {
            sequence = Long.parseLong(seqText);
        } catch (NumberFormatException e) {
            throw malformed("CSeq sequence is not numeric: '" + seqText + "'", e);
        }
        if (sequence < 0 || sequence > CSeqHeader.MAX_SEQUENCE) {
            throw malformed("CSeq sequence out of range [0," + CSeqHeader.MAX_SEQUENCE
                    + "]: " + sequence);
        }
        int methodStart = sp;
        while (methodStart < s.length()
                && (s.charAt(methodStart) == ' ' || s.charAt(methodStart) == '\t')) {
            methodStart++;
        }
        if (methodStart == s.length()) {
            throw malformed("CSeq missing Method token");
        }
        String methodText = s.substring(methodStart).trim();
        try {
            return new CSeqHeader(sequence, SipMethod.of(methodText));
        } catch (IllegalArgumentException e) {
            throw malformed("CSeq Method invalid: " + e.getMessage(), e);
        }
    }

    private static SipCodecException malformed(String message) {
        return new SipCodecException(
                SipCodecException.Category.MALFORMED_HEADER, -1, message);
    }

    private static SipCodecException malformed(String message, Throwable cause) {
        return new SipCodecException(
                SipCodecException.Category.MALFORMED_HEADER, -1, message, cause);
    }
}
