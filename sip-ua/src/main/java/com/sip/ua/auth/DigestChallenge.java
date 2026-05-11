package com.sip.ua.auth;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Parsed WWW-Authenticate / Proxy-Authenticate Digest challenge
 * (RFC 7616 / RFC 3261 §22.4 / §25 ABNF).
 *
 * <pre>
 *   challenge        =  "Digest" digest-cln *( "," digest-cln )
 *   digest-cln       =  realm / domain / nonce / opaque / stale
 *                      / algorithm / qop-options / auth-param
 * </pre>
 *
 * <p>Supported algorithms (RFC 7616): {@code MD5}, {@code SHA-256},
 * {@code SHA-512-256} (and their {@code -sess} variants for session
 * keys — currently not enforced specifically, but parsed verbatim).</p>
 */
public record DigestChallenge(
        String scheme,
        String realm,
        String nonce,
        Optional<String> opaque,
        Optional<String> algorithm,
        Optional<String> qop,
        boolean stale,
        Map<String, String> rawParams) {

    public DigestChallenge {
        Objects.requireNonNull(scheme, "scheme");
        Objects.requireNonNull(realm, "realm");
        Objects.requireNonNull(nonce, "nonce");
        Objects.requireNonNull(opaque, "opaque");
        Objects.requireNonNull(algorithm, "algorithm");
        Objects.requireNonNull(qop, "qop");
        Objects.requireNonNull(rawParams, "rawParams");
        rawParams = Map.copyOf(rawParams);
    }

    public static DigestChallenge parse(String headerValue) {
        Objects.requireNonNull(headerValue, "headerValue");
        String s = headerValue.trim();
        int spaceIdx = -1;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == ' ' || c == '\t') {
                spaceIdx = i;
                break;
            }
        }
        if (spaceIdx < 0) {
            throw new IllegalArgumentException(
                    "challenge missing parameters: '" + s + "'");
        }
        String scheme = s.substring(0, spaceIdx);
        if (!scheme.equalsIgnoreCase("Digest")) {
            throw new IllegalArgumentException(
                    "unsupported authentication scheme: '" + scheme + "'");
        }

        Map<String, String> params = parseParams(s.substring(spaceIdx + 1));
        String realm = require(params, "realm");
        String nonce = require(params, "nonce");
        return new DigestChallenge(
                scheme,
                realm,
                nonce,
                Optional.ofNullable(params.get("opaque")),
                Optional.ofNullable(params.get("algorithm")),
                Optional.ofNullable(params.get("qop")),
                "true".equalsIgnoreCase(params.getOrDefault("stale", "")),
                params);
    }

    private static String require(Map<String, String> params, String name) {
        String v = params.get(name);
        if (v == null) {
            throw new IllegalArgumentException(
                    "Digest challenge missing required parameter '" + name + "'");
        }
        return v;
    }

    private static Map<String, String> parseParams(String s) {
        Map<String, String> out = new LinkedHashMap<>();
        int i = 0;
        int n = s.length();
        while (i < n) {
            while (i < n && Character.isWhitespace(s.charAt(i))) i++;
            int nameStart = i;
            while (i < n && s.charAt(i) != '=') i++;
            if (i == n) break;
            String name = s.substring(nameStart, i).trim();
            i++; // skip '='
            String value;
            if (i < n && s.charAt(i) == '"') {
                int valueStart = ++i;
                StringBuilder buf = new StringBuilder();
                while (i < n) {
                    char c = s.charAt(i);
                    if (c == '\\' && i + 1 < n) {
                        buf.append(s.charAt(i + 1));
                        i += 2;
                        continue;
                    }
                    if (c == '"') break;
                    buf.append(c);
                    i++;
                }
                if (i == n) {
                    throw new IllegalArgumentException("unterminated quoted value at " + valueStart);
                }
                value = buf.toString();
                i++; // skip closing quote
            } else {
                int valueStart = i;
                while (i < n && s.charAt(i) != ',' && !Character.isWhitespace(s.charAt(i))) i++;
                value = s.substring(valueStart, i);
            }
            out.put(name, value);
            while (i < n && (s.charAt(i) == ',' || Character.isWhitespace(s.charAt(i)))) i++;
        }
        return out;
    }
}
