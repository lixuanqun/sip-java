package com.sip.message;

import java.util.Objects;

/**
 * A SIP method as defined by RFC 3261 and its extensions.
 *
 * <p>Method tokens are case-sensitive and uppercase by convention (RFC 3261 §7.1).
 * This type interns the well-known methods so that equality checks on hot paths
 * can use {@code ==}, while still permitting custom/experimental methods.</p>
 */
public final class SipMethod {

    /* RFC 3261 core */
    public static final SipMethod INVITE   = new SipMethod("INVITE");
    public static final SipMethod ACK      = new SipMethod("ACK");
    public static final SipMethod BYE      = new SipMethod("BYE");
    public static final SipMethod CANCEL   = new SipMethod("CANCEL");
    public static final SipMethod OPTIONS  = new SipMethod("OPTIONS");
    public static final SipMethod REGISTER = new SipMethod("REGISTER");

    /* Common extensions */
    public static final SipMethod INFO      = new SipMethod("INFO");      // RFC 6086
    public static final SipMethod PRACK     = new SipMethod("PRACK");     // RFC 3262
    public static final SipMethod SUBSCRIBE = new SipMethod("SUBSCRIBE"); // RFC 6665
    public static final SipMethod NOTIFY    = new SipMethod("NOTIFY");    // RFC 6665
    public static final SipMethod UPDATE    = new SipMethod("UPDATE");    // RFC 3311
    public static final SipMethod REFER     = new SipMethod("REFER");     // RFC 3515
    public static final SipMethod MESSAGE   = new SipMethod("MESSAGE");   // RFC 3428
    public static final SipMethod PUBLISH   = new SipMethod("PUBLISH");   // RFC 3903

    private final String name;

    private SipMethod(String name) {
        this.name = name;
    }

    /**
     * Returns a {@link SipMethod} for the given token. Returns the interned
     * constant when the token matches a well-known method (case-sensitive).
     *
     * @throws IllegalArgumentException if {@code token} is null, empty, or
     *         contains characters disallowed by RFC 3261 token ABNF.
     */
    public static SipMethod of(String token) {
        Objects.requireNonNull(token, "token");
        if (token.isEmpty()) {
            throw new IllegalArgumentException("empty method");
        }
        validate(token);
        return switch (token) {
            case "INVITE"    -> INVITE;
            case "ACK"       -> ACK;
            case "BYE"       -> BYE;
            case "CANCEL"    -> CANCEL;
            case "OPTIONS"   -> OPTIONS;
            case "REGISTER"  -> REGISTER;
            case "INFO"      -> INFO;
            case "PRACK"     -> PRACK;
            case "SUBSCRIBE" -> SUBSCRIBE;
            case "NOTIFY"    -> NOTIFY;
            case "UPDATE"    -> UPDATE;
            case "REFER"     -> REFER;
            case "MESSAGE"   -> MESSAGE;
            case "PUBLISH"   -> PUBLISH;
            default          -> new SipMethod(token);
        };
    }

    /**
     * RFC 3261 token = 1*(alphanum / "-" / "." / "!" / "%" / "*"
     *                    / "_" / "+" / "`" / "'" / "~")
     */
    private static void validate(String token) {
        for (int i = 0, n = token.length(); i < n; i++) {
            char c = token.charAt(i);
            boolean ok = (c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9')
                    || c == '-' || c == '.' || c == '!' || c == '%' || c == '*'
                    || c == '_' || c == '+' || c == '`' || c == '\'' || c == '~';
            if (!ok) {
                throw new IllegalArgumentException(
                        "invalid SIP method character at index " + i + ": " + token);
            }
        }
    }

    public String name() {
        return name;
    }

    @Override
    public boolean equals(Object obj) {
        return obj instanceof SipMethod other && name.equals(other.name);
    }

    @Override
    public int hashCode() {
        return name.hashCode();
    }

    @Override
    public String toString() {
        return name;
    }
}
