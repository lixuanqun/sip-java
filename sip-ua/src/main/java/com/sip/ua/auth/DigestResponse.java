package com.sip.ua.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.HexFormat;

/**
 * Compute and format a Digest Authorization header value
 * (RFC 7616, MD5 + SHA-256 algorithms; RFC 3261 §22.4 over-the-wire format).
 *
 * <pre>
 *   credentials  =  "Digest" digest-response
 *   digest-response =  dig-resp *(COMMA dig-resp)
 *   dig-resp        =  username / realm / nonce / digest-uri
 *                    / dresponse / algorithm / cnonce / opaque
 *                    / message-qop / nonce-count / auth-param
 * </pre>
 *
 * <p>RFC 7616 algorithm = SHA-256 / SHA-512-256 are preferred; legacy
 * MD5 remains supported for interoperability (e.g. GB28181 devices).</p>
 */
public final class DigestResponse {

    private static final SecureRandom RNG = new SecureRandom();
    private static final HexFormat HEX = HexFormat.of();

    private DigestResponse() { }

    /**
     * Compute the Digest {@code response} parameter and return the full
     * header value (suitable for an Authorization or Proxy-Authorization
     * header).
     *
     * @param method      SIP method (e.g. {@code "REGISTER"})
     * @param requestUri  the digest-uri (typically the request's URI as-wire)
     * @param nc          nonce-count (zero-based, formatted as 8 hex digits)
     * @param challenge   parsed server challenge
     * @param credentials user credentials
     */
    public static String authorizationHeader(String method, String requestUri,
                                              int nc, DigestChallenge challenge,
                                              DigestCredentials credentials) {
        String algorithm = challenge.algorithm().orElse("MD5");
        String hashName = mapHashName(algorithm);
        String cnonce = HEX.formatHex(randomBytes(16));
        String ncStr = String.format("%08x", nc);
        String qop = selectQop(challenge.qop().orElse(null));

        String ha1 = h(hashName,
                credentials.username() + ":" + challenge.realm() + ":" + credentials.password());
        String ha2 = h(hashName, method + ":" + requestUri);

        String response;
        if (qop == null) {
            response = h(hashName, ha1 + ":" + challenge.nonce() + ":" + ha2);
        } else {
            response = h(hashName,
                    ha1 + ":" + challenge.nonce() + ":" + ncStr + ":" + cnonce + ":"
                            + qop + ":" + ha2);
        }

        StringBuilder sb = new StringBuilder(256);
        sb.append("Digest ");
        appendParam(sb, "username", credentials.username(), true);
        appendParam(sb, "realm", challenge.realm(), true);
        appendParam(sb, "nonce", challenge.nonce(), true);
        appendParam(sb, "uri", requestUri, true);
        appendParam(sb, "response", response, true);
        appendParam(sb, "algorithm", algorithm, false);
        challenge.opaque().ifPresent(o -> appendParam(sb, "opaque", o, true));
        if (qop != null) {
            appendParam(sb, "qop", qop, false);
            appendParam(sb, "nc", ncStr, false);
            appendParam(sb, "cnonce", cnonce, true);
        }
        // Trim trailing comma+space.
        if (sb.length() >= 2 && sb.charAt(sb.length() - 2) == ',') {
            sb.setLength(sb.length() - 2);
        }
        return sb.toString();
    }

    private static String selectQop(String advertised) {
        if (advertised == null || advertised.isBlank()) {
            return null;
        }
        // RFC 7616 §3.4: "auth" preferred, "auth-int" not supported here.
        for (String tok : advertised.split(",")) {
            if ("auth".equalsIgnoreCase(tok.trim())) {
                return "auth";
            }
        }
        return null;
    }

    private static String mapHashName(String algorithm) {
        String a = algorithm.toUpperCase();
        // Strip "-sess" suffix for hash selection (session keys would be
        // derived differently; ignored here for simplicity).
        if (a.endsWith("-SESS")) {
            a = a.substring(0, a.length() - "-SESS".length());
        }
        return switch (a) {
            case "MD5" -> "MD5";
            case "SHA-256" -> "SHA-256";
            case "SHA-512-256" -> "SHA-512/256";
            default -> throw new IllegalArgumentException(
                    "unsupported Digest algorithm: " + algorithm);
        };
    }

    private static String h(String hashName, String input) {
        try {
            MessageDigest md = MessageDigest.getInstance(hashName);
            md.update(input.getBytes(StandardCharsets.UTF_8));
            return HEX.formatHex(md.digest());
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalArgumentException("hash not supported: " + hashName, e);
        }
    }

    private static byte[] randomBytes(int n) {
        byte[] b = new byte[n];
        RNG.nextBytes(b);
        return b;
    }

    private static void appendParam(StringBuilder sb, String name, String value, boolean quoted) {
        sb.append(name).append('=');
        if (quoted) {
            sb.append('"').append(value.replace("\\", "\\\\").replace("\"", "\\\"")).append('"');
        } else {
            sb.append(value);
        }
        sb.append(", ");
    }
}
