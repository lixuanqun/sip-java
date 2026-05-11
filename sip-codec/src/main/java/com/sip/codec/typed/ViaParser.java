package com.sip.codec.typed;

import com.sip.codec.SipCodecException;
import com.sip.message.header.HeaderName;
import com.sip.message.header.Headers;
import com.sip.message.header.RawHeader;
import com.sip.message.header.typed.HostPort;
import com.sip.message.header.typed.ViaHeader;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Parses Via header field values per RFC 3261 §20.42 / §25.
 *
 * <p>A single Via header may contain multiple comma-separated
 * {@code via-parm}s; equivalently, repeated Via headers may appear in the
 * message. This parser handles both forms transparently.</p>
 */
public final class ViaParser {

    private ViaParser() { }

    /** Parses all Via header field values across all Via headers in the message. */
    public static List<ViaHeader> parseAll(Headers headers) {
        List<ViaHeader> out = new ArrayList<>();
        for (RawHeader raw : headers.all(HeaderName.VIA)) {
            for (String value : splitTopLevelCommas(raw.value())) {
                out.add(parseSingle(value.trim()));
            }
        }
        return out;
    }

    /** Parses a single {@code via-parm} (no commas). */
    public static ViaHeader parseSingle(String text) {
        int sp = indexOfWs(text, 0);
        if (sp < 0) {
            throw malformed("Via missing whitespace between sent-protocol and sent-by: '"
                    + text + "'");
        }
        String sentProtocol = text.substring(0, sp);
        String[] protoParts = splitChar(sentProtocol, '/');
        if (protoParts.length != 3) {
            throw malformed("Via sent-protocol must have exactly two '/' separators: '"
                    + sentProtocol + "'");
        }
        String protocolName    = protoParts[0].trim();
        String protocolVersion = protoParts[1].trim();
        String transport       = protoParts[2].trim();
        if (protocolName.isEmpty() || protocolVersion.isEmpty() || transport.isEmpty()) {
            throw malformed("Via sent-protocol has empty component: '" + sentProtocol + "'");
        }

        int i = sp;
        while (i < text.length() && isWs(text.charAt(i))) {
            i++;
        }

        int semi = indexOf(text, ';', i);
        String sentByText = (semi < 0 ? text.substring(i) : text.substring(i, semi)).trim();
        HostPort sentBy = parseSentBy(sentByText);

        Map<String, String> params = new LinkedHashMap<>();
        if (semi >= 0) {
            for (String p : splitParams(text.substring(semi + 1))) {
                int eq = p.indexOf('=');
                if (eq < 0) {
                    String name = p.trim();
                    if (name.isEmpty()) {
                        throw malformed(
                                "Via parameter list contains an empty token "
                                        + "(extraneous ';' separators)");
                    }
                    params.put(name, "");
                } else {
                    String name = p.substring(0, eq).trim();
                    String value = p.substring(eq + 1).trim();
                    if (name.isEmpty()) {
                        throw malformed("Via parameter has empty name in '" + p + "'");
                    }
                    if (value.isEmpty()) {
                        throw malformed(
                                "Via parameter has empty value (separator without value): '"
                                        + p + "'");
                    }
                    params.put(name, value);
                }
            }
        }
        return new ViaHeader(protocolName, protocolVersion, transport, sentBy, params);
    }

    private static HostPort parseSentBy(String text) {
        if (text.isEmpty()) {
            throw malformed("Via sent-by is empty");
        }
        if (text.startsWith("[")) {
            int closeBracket = text.indexOf(']');
            if (closeBracket < 0) {
                throw malformed("Via sent-by missing closing ']' for IPv6 reference");
            }
            String host = text.substring(0, closeBracket + 1);
            if (closeBracket + 1 == text.length()) {
                return HostPort.of(host);
            }
            if (text.charAt(closeBracket + 1) != ':') {
                throw malformed("Via sent-by garbage after IPv6 reference: '" + text + "'");
            }
            return new HostPort(host, parsePort(text.substring(closeBracket + 2)));
        }
        int colon = text.lastIndexOf(':');
        if (colon < 0) {
            return HostPort.of(text);
        }
        return new HostPort(text.substring(0, colon), parsePort(text.substring(colon + 1)));
    }

    private static int parsePort(String s) {
        try {
            int p = Integer.parseInt(s.trim());
            if (p < 0 || p > 65535) {
                throw malformed("Via sent-by port out of range: " + p);
            }
            return p;
        } catch (NumberFormatException e) {
            throw malformed("Via sent-by port is not numeric: '" + s + "'", e);
        }
    }

    /** Splits header values on commas at top level (i.e. not inside quoted strings). */
    static List<String> splitTopLevelCommas(String s) {
        List<String> out = new ArrayList<>();
        boolean inQuotes = false;
        int start = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '"' && (i == 0 || s.charAt(i - 1) != '\\')) {
                inQuotes = !inQuotes;
            } else if (c == ',' && !inQuotes) {
                out.add(s.substring(start, i));
                start = i + 1;
            }
        }
        out.add(s.substring(start));
        return out;
    }

    /** Splits a parameter list (text after the first ';') on top-level ';'s. */
    static List<String> splitParams(String s) {
        List<String> out = new ArrayList<>();
        boolean inQuotes = false;
        int start = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '"' && (i == 0 || s.charAt(i - 1) != '\\')) {
                inQuotes = !inQuotes;
            } else if (c == ';' && !inQuotes) {
                out.add(s.substring(start, i));
                start = i + 1;
            }
        }
        out.add(s.substring(start));
        return out;
    }

    private static int indexOf(String s, char c, int from) {
        return s.indexOf(c, from);
    }

    private static int indexOfWs(String s, int from) {
        for (int i = from; i < s.length(); i++) {
            if (isWs(s.charAt(i))) return i;
        }
        return -1;
    }

    private static boolean isWs(char c) {
        return c == ' ' || c == '\t';
    }

    private static String[] splitChar(String s, char c) {
        List<String> out = new ArrayList<>();
        int start = 0;
        for (int i = 0; i < s.length(); i++) {
            if (s.charAt(i) == c) {
                out.add(s.substring(start, i));
                start = i + 1;
            }
        }
        out.add(s.substring(start));
        return out.toArray(new String[0]);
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
