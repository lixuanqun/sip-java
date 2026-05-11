package com.sip.codec.typed;

import com.sip.codec.SipCodecException;
import com.sip.codec.SipUriParser;
import com.sip.message.header.typed.NameAddr;
import com.sip.message.uri.Uri;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Parses a single {@code name-addr} or {@code addr-spec} (RFC 3261 §25)
 * followed by zero or more header parameters.
 *
 * <pre>
 *   name-addr        =  [ display-name ] LAQUOT addr-spec RAQUOT
 *   addr-spec        =  SIP-URI / SIPS-URI / absoluteURI
 *   from-spec        =  ( name-addr / addr-spec ) *( SEMI from-param )
 * </pre>
 *
 * <p>The parser is tolerant of several minor irregularities described in
 * RFC 4475 §3.1.1 — most importantly, missing LWS between the display-name
 * and the {@code <} (RFC 4475 §3.1.1.6 / {@code lwsdisp}).</p>
 */
public final class NameAddrParser {

    private NameAddrParser() { }

    /** Parses one {@code name-addr [params]} value. */
    public static NameAddr parseSingle(String text) {
        if (text == null) {
            throw malformed("empty name-addr");
        }
        String s = text.trim();
        if (s.isEmpty()) {
            throw malformed("empty name-addr");
        }

        String displayName = null;
        Uri uri;
        String paramsText = null;

        if (s.startsWith("\"")) {
            // Quoted display name.
            int closing = findClosingQuote(s, 1);
            if (closing < 0) {
                throw malformed("unterminated quoted-string in display-name: '" + s + "'");
            }
            displayName = unescape(s.substring(1, closing));
            int laquot = s.indexOf('<', closing + 1);
            if (laquot < 0) {
                throw malformed("display-name missing '<addr-spec>' after quoted string");
            }
            int raquot = s.indexOf('>', laquot + 1);
            if (raquot < 0) {
                throw malformed("missing '>' after addr-spec");
            }
            uri = SipUriParser.parse(s.substring(laquot + 1, raquot).trim());
            if (raquot + 1 < s.length() && s.charAt(raquot + 1) == ';') {
                paramsText = s.substring(raquot + 2);
            }
        } else if (s.startsWith("<")) {
            // Bare addr-spec in angle brackets.
            int raquot = s.indexOf('>', 1);
            if (raquot < 0) {
                throw malformed("missing '>' after addr-spec");
            }
            uri = SipUriParser.parse(s.substring(1, raquot).trim());
            if (raquot + 1 < s.length() && s.charAt(raquot + 1) == ';') {
                paramsText = s.substring(raquot + 2);
            }
        } else {
            int laquot = s.indexOf('<');
            if (laquot >= 0) {
                // Token display-name followed by '<addr-spec>'. Allows zero-LWS form
                // (RFC 4475 §3.1.1.6 lwsdisp).
                displayName = s.substring(0, laquot).trim();
                if (displayName.isEmpty()) {
                    displayName = null;
                }
                int raquot = s.indexOf('>', laquot + 1);
                if (raquot < 0) {
                    throw malformed("missing '>' after addr-spec");
                }
                uri = SipUriParser.parse(s.substring(laquot + 1, raquot).trim());
                if (raquot + 1 < s.length() && s.charAt(raquot + 1) == ';') {
                    paramsText = s.substring(raquot + 2);
                }
            } else {
                // Bare addr-spec form: split off optional ;params.
                int semi = s.indexOf(';');
                String uriText = (semi < 0) ? s : s.substring(0, semi);
                uri = SipUriParser.parse(uriText.trim());
                if (semi >= 0) {
                    paramsText = s.substring(semi + 1);
                }
            }
        }

        Map<String, String> params = new LinkedHashMap<>();
        if (paramsText != null && !paramsText.isEmpty()) {
            for (String p : ViaParser.splitParams(paramsText)) {
                int eq = p.indexOf('=');
                if (eq < 0) {
                    String name = p.trim();
                    if (name.isEmpty()) {
                        throw malformed("empty parameter token in '" + paramsText + "'");
                    }
                    params.put(name, "");
                } else {
                    String name = p.substring(0, eq).trim();
                    String value = p.substring(eq + 1).trim();
                    if (name.isEmpty()) {
                        throw malformed("empty parameter name in '" + p + "'");
                    }
                    params.put(name, value);
                }
            }
        }
        return new NameAddr(java.util.Optional.ofNullable(displayName), uri, params);
    }

    /** Parses a comma-separated list of {@code name-addr [params]} values. */
    public static List<NameAddr> parseList(String text) {
        List<NameAddr> out = new ArrayList<>();
        for (String part : ViaParser.splitTopLevelCommas(text)) {
            String trimmed = part.trim();
            if (!trimmed.isEmpty()) {
                out.add(parseSingle(trimmed));
            }
        }
        return out;
    }

    private static int findClosingQuote(String s, int from) {
        for (int i = from; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\') {
                i++; // skip escaped char
                continue;
            }
            if (c == '"') {
                return i;
            }
        }
        return -1;
    }

    private static String unescape(String s) {
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\' && i + 1 < s.length()) {
                sb.append(s.charAt(++i));
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private static SipCodecException malformed(String message) {
        return new SipCodecException(
                SipCodecException.Category.MALFORMED_HEADER, -1, message);
    }
}
