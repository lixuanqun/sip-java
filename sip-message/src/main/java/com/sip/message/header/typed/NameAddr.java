package com.sip.message.header.typed;

import com.sip.message.uri.Uri;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * RFC 3261 §25 {@code name-addr} construction used by From, To, Contact,
 * Route and Record-Route header field values.
 *
 * <pre>
 *   name-addr        =  [ display-name ] LAQUOT addr-spec RAQUOT
 *   addr-spec        =  SIP-URI / SIPS-URI / absoluteURI
 *   display-name     =  *(token LWS) / quoted-string
 * </pre>
 *
 * <p>This record additionally carries header parameters (everything that
 * follows the {@code <addr-spec>} or the {@code addr-spec} itself, separated
 * by semicolons). Examples include {@code ;tag=xyz} on From / To and
 * {@code ;q=0.5;expires=3600} on Contact.</p>
 *
 * @param displayName optional human-readable label (already unquoted)
 * @param uri         the contained URI (already parsed)
 * @param params      header parameters in declaration order
 */
public record NameAddr(
        Optional<String> displayName,
        Uri uri,
        Map<String, String> params) {

    public NameAddr {
        Objects.requireNonNull(displayName, "displayName");
        Objects.requireNonNull(uri, "uri");
        Objects.requireNonNull(params, "params");
        params = Collections.unmodifiableMap(new LinkedHashMap<>(params));
    }

    public Optional<String> tag() {
        return Optional.ofNullable(params.get("tag"));
    }

    public Optional<String> param(String name) {
        return Optional.ofNullable(params.get(name));
    }

    /** Canonical wire form matching RFC 3261 §25. */
    public String asWire() {
        StringBuilder sb = new StringBuilder(64);
        displayName.ifPresent(d -> sb.append(quoteIfNeeded(d)).append(' '));
        sb.append('<').append(uri.asWire()).append('>');
        for (var entry : params.entrySet()) {
            sb.append(';').append(entry.getKey());
            if (!entry.getValue().isEmpty()) {
                sb.append('=').append(entry.getValue());
            }
        }
        return sb.toString();
    }

    private static String quoteIfNeeded(String displayName) {
        if (displayName.isEmpty()) {
            return "\"\"";
        }
        boolean safe = true;
        for (int i = 0; i < displayName.length(); i++) {
            char c = displayName.charAt(i);
            if (c == ' ' || c == '\t' || c == ',' || c == ';' || c == '<' || c == '>'
                    || c == '"' || c == '\\' || (c & 0x80) != 0) {
                safe = false;
                break;
            }
        }
        if (safe) {
            return displayName;
        }
        StringBuilder sb = new StringBuilder(displayName.length() + 2);
        sb.append('"');
        for (int i = 0; i < displayName.length(); i++) {
            char c = displayName.charAt(i);
            if (c == '"' || c == '\\') {
                sb.append('\\');
            }
            sb.append(c);
        }
        sb.append('"');
        return sb.toString();
    }

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {
        private String displayName;
        private Uri uri;
        private final Map<String, String> params = new LinkedHashMap<>();

        Builder() { }

        public Builder displayName(String d) { this.displayName = d; return this; }
        public Builder uri(Uri u)            { this.uri = u; return this; }
        public Builder param(String name, String value) {
            params.put(name, value == null ? "" : value);
            return this;
        }
        public Builder tag(String t)         { return param("tag", t); }

        public NameAddr build() {
            return new NameAddr(Optional.ofNullable(displayName), uri, params);
        }
    }
}
