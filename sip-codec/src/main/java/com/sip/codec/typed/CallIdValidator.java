package com.sip.codec.typed;

import com.sip.codec.SipCodecException;
import com.sip.message.header.HeaderName;
import com.sip.message.header.Headers;

import java.util.Optional;

/**
 * Validates Call-ID per RFC 3261 §20.8 / §25:
 * <pre>
 *   Call-ID  =  word [ "@" word ]
 *   word     =  1*(alphanum / "-" / "." / "!" / "%" / "*" / "_" / "+"
 *                  / "`" / "'" / "~" / "(" / ")" / "<" / ">"
 *                  / ":" / "\" / DQUOTE / "/" / "[" / "]" / "?" / "{" / "}")
 * </pre>
 *
 * <p>Returns the validated string (after trimming surrounding LWS) for use
 * as a dialog identity component.</p>
 */
public final class CallIdValidator {

    private CallIdValidator() { }

    public static Optional<String> get(Headers headers) {
        return headers.first(HeaderName.CALL_ID).map(r -> validate(r.value()));
    }

    public static String validate(String text) {
        String s = text == null ? "" : text.trim();
        if (s.isEmpty()) {
            throw malformed("Call-ID is empty");
        }
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (!isWordChar(c) && c != '@') {
                throw malformed("Call-ID contains invalid character at offset " + i
                        + ": '" + c + "' (0x" + Integer.toHexString(c) + ")");
            }
        }
        return s;
    }

    private static boolean isWordChar(char c) {
        if ((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9')) {
            return true;
        }
        return switch (c) {
            case '-', '.', '!', '%', '*', '_', '+', '`', '\'', '~',
                 '(', ')', '<', '>', ':', '\\', '"', '/', '[', ']', '?', '{', '}' -> true;
            default -> false;
        };
    }

    private static SipCodecException malformed(String message) {
        return new SipCodecException(
                SipCodecException.Category.MALFORMED_HEADER, -1, message);
    }
}
