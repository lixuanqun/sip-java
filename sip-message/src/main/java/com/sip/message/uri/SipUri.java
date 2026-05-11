package com.sip.message.uri;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * A {@code sip:} or {@code sips:} URI (RFC 3261 §19.1).
 *
 * <p>Modeled as an immutable value object. Parsing is not done here; the
 * codec module provides {@code SipUriParser} and constructs this type via
 * the {@link #builder()}.</p>
 *
 * @param secure   {@code true} for {@code sips:}, {@code false} for {@code sip:}
 * @param user     optional user part (decoded)
 * @param password optional password part (deprecated by RFC 3261 but parsed)
 * @param host     host or IP literal (without brackets)
 * @param port     optional explicit port; {@code -1} means "not set"
 * @param params   URI parameters in declaration order
 * @param headers  URI headers in declaration order
 */
public record SipUri(
        boolean secure,
        Optional<String> user,
        Optional<String> password,
        String host,
        int port,
        Map<String, String> params,
        Map<String, String> headers) implements Uri {

    public SipUri {
        Objects.requireNonNull(user, "user");
        Objects.requireNonNull(password, "password");
        Objects.requireNonNull(host, "host");
        Objects.requireNonNull(params, "params");
        Objects.requireNonNull(headers, "headers");
        if (host.isEmpty()) {
            throw new IllegalArgumentException("host must not be empty");
        }
        if (port < -1 || port > 65535) {
            throw new IllegalArgumentException("invalid port: " + port);
        }
        params  = Collections.unmodifiableMap(new LinkedHashMap<>(params));
        headers = Collections.unmodifiableMap(new LinkedHashMap<>(headers));
    }

    @Override
    public String scheme() {
        return secure ? "sips" : "sip";
    }

    @Override
    public String asWire() {
        StringBuilder sb = new StringBuilder(64);
        sb.append(scheme()).append(':');
        user.ifPresent(u -> {
            sb.append(u);
            password.ifPresent(p -> sb.append(':').append(p));
            sb.append('@');
        });
        sb.append(host);
        if (port >= 0) {
            sb.append(':').append(port);
        }
        for (var entry : params.entrySet()) {
            sb.append(';').append(entry.getKey());
            if (!entry.getValue().isEmpty()) {
                sb.append('=').append(entry.getValue());
            }
        }
        boolean first = true;
        for (var entry : headers.entrySet()) {
            sb.append(first ? '?' : '&');
            first = false;
            sb.append(entry.getKey()).append('=').append(entry.getValue());
        }
        return sb.toString();
    }

    public boolean hasPort() {
        return port >= 0;
    }

    /** Returns the value of the {@code transport} parameter, lowercase. */
    public Optional<String> transport() {
        return Optional.ofNullable(params.get("transport"))
                .map(s -> s.toLowerCase(java.util.Locale.ROOT));
    }

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {
        private boolean secure;
        private String user;
        private String password;
        private String host;
        private int port = -1;
        private final Map<String, String> params  = new LinkedHashMap<>();
        private final Map<String, String> headers = new LinkedHashMap<>();

        Builder() { }

        public Builder secure(boolean secure)        { this.secure = secure; return this; }
        public Builder user(String user)             { this.user = user; return this; }
        public Builder password(String password)     { this.password = password; return this; }
        public Builder host(String host)             { this.host = host; return this; }
        public Builder port(int port)                { this.port = port; return this; }
        public Builder param(String name, String v)  { params.put(name, v == null ? "" : v); return this; }
        public Builder header(String name, String v) { headers.put(name, v == null ? "" : v); return this; }

        public SipUri build() {
            return new SipUri(
                    secure,
                    Optional.ofNullable(user),
                    Optional.ofNullable(password),
                    host,
                    port,
                    params,
                    headers);
        }
    }
}
