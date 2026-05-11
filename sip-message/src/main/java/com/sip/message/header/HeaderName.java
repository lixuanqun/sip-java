package com.sip.message.header;

import java.util.Objects;

/**
 * A SIP header name (RFC 3261 §7.3).
 *
 * <p>Header names are <b>case-insensitive</b> for matching, but the canonical
 * (long) form is preserved on the wire. The class interns common names and
 * accepts the standardized compact forms (RFC 3261 §7.3.3 and §20).</p>
 *
 * <p>This is a value type: equality and hashing are based on the lowercase
 * canonical form.</p>
 */
public final class HeaderName {

    /* Generic hop-by-hop */
    public static final HeaderName VIA            = canonical("Via");
    public static final HeaderName MAX_FORWARDS   = canonical("Max-Forwards");
    public static final HeaderName CONTENT_LENGTH = canonical("Content-Length");
    public static final HeaderName CONTENT_TYPE   = canonical("Content-Type");
    public static final HeaderName CSEQ           = canonical("CSeq");
    public static final HeaderName CALL_ID        = canonical("Call-ID");
    public static final HeaderName FROM           = canonical("From");
    public static final HeaderName TO             = canonical("To");
    public static final HeaderName CONTACT        = canonical("Contact");
    public static final HeaderName ROUTE          = canonical("Route");
    public static final HeaderName RECORD_ROUTE   = canonical("Record-Route");
    public static final HeaderName EXPIRES        = canonical("Expires");
    public static final HeaderName USER_AGENT     = canonical("User-Agent");
    public static final HeaderName SERVER         = canonical("Server");
    public static final HeaderName ALLOW          = canonical("Allow");
    public static final HeaderName SUPPORTED      = canonical("Supported");
    public static final HeaderName REQUIRE        = canonical("Require");
    public static final HeaderName SUBJECT        = canonical("Subject");
    public static final HeaderName WWW_AUTHENTICATE   = canonical("WWW-Authenticate");
    public static final HeaderName AUTHORIZATION      = canonical("Authorization");
    public static final HeaderName PROXY_AUTHENTICATE = canonical("Proxy-Authenticate");
    public static final HeaderName PROXY_AUTHORIZATION = canonical("Proxy-Authorization");

    /** "Canonical name" → constant. Built lazily as constants are initialized. */
    private final String canonical;
    private final String lowercase;

    private HeaderName(String canonical) {
        this.canonical = canonical;
        this.lowercase = canonical.toLowerCase(java.util.Locale.ROOT);
    }

    private static HeaderName canonical(String name) {
        return new HeaderName(name);
    }

    /**
     * Returns a {@link HeaderName} for the given token. The lookup is case
     * insensitive and recognizes the RFC 3261 compact forms (e.g. {@code "v"}
     * → {@code "Via"}).
     *
     * @throws IllegalArgumentException if {@code token} contains characters
     *         disallowed by RFC 3261 header name ABNF.
     */
    public static HeaderName of(String token) {
        Objects.requireNonNull(token, "token");
        if (token.isEmpty()) {
            throw new IllegalArgumentException("empty header name");
        }
        String expanded = expandCompact(token);
        validate(expanded);
        return new HeaderName(expanded);
    }

    /** RFC 3261 §20: single-letter compact forms. */
    private static String expandCompact(String token) {
        if (token.length() != 1) {
            return token;
        }
        return switch (Character.toLowerCase(token.charAt(0))) {
            case 'a' -> "Accept-Contact";   // RFC 3841
            case 'b' -> "Referred-By";      // RFC 3892
            case 'c' -> "Content-Type";
            case 'd' -> "Request-Disposition"; // RFC 3841
            case 'e' -> "Content-Encoding";
            case 'f' -> "From";
            case 'i' -> "Call-ID";
            case 'k' -> "Supported";
            case 'l' -> "Content-Length";
            case 'm' -> "Contact";
            case 'o' -> "Event";            // RFC 6665
            case 'r' -> "Refer-To";         // RFC 3515
            case 's' -> "Subject";
            case 't' -> "To";
            case 'u' -> "Allow-Events";     // RFC 6665
            case 'v' -> "Via";
            case 'x' -> "Session-Expires";  // RFC 4028
            case 'y' -> "Identity";         // RFC 8224
            default  -> token;
        };
    }

    /** RFC 3261 token ABNF — the same legal characters as method names. */
    private static void validate(String name) {
        for (int i = 0, n = name.length(); i < n; i++) {
            char c = name.charAt(i);
            boolean ok = (c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9')
                    || c == '-' || c == '.' || c == '!' || c == '%' || c == '*'
                    || c == '_' || c == '+' || c == '`' || c == '\'' || c == '~';
            if (!ok) {
                throw new IllegalArgumentException(
                        "invalid header-name character at index " + i + ": " + name);
            }
        }
    }

    /** Canonical (long, mixed-case) header name. */
    public String canonical() {
        return canonical;
    }

    /** Lowercase form, suitable for hashing / map keys. */
    public String lowercase() {
        return lowercase;
    }

    @Override
    public boolean equals(Object obj) {
        return obj instanceof HeaderName other && lowercase.equals(other.lowercase);
    }

    @Override
    public int hashCode() {
        return lowercase.hashCode();
    }

    @Override
    public String toString() {
        return canonical;
    }
}
