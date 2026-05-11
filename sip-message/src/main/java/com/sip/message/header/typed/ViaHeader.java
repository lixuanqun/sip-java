package com.sip.message.header.typed;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Typed view of a single Via header field value (RFC 3261 §20.42, §25 ABNF).
 *
 * <pre>
 *   Via             =  ( "Via" / "v" ) HCOLON via-parm *(COMMA via-parm)
 *   via-parm        =  sent-protocol LWS sent-by *( SEMI via-params )
 *   sent-protocol   =  protocol-name SLASH protocol-version
 *                       SLASH transport
 *   sent-by         =  host [ COLON port ]
 *   via-params      =  via-ttl / via-maddr / via-received
 *                    / via-branch / via-extension
 * </pre>
 *
 * <p>A single Via header field MAY carry multiple {@code via-parm} values
 * separated by commas; each is represented by one {@link ViaHeader}
 * instance.</p>
 *
 * @param protocolName    typically {@code "SIP"}
 * @param protocolVersion typically {@code "2.0"}
 * @param transport       typically {@code "UDP"} / {@code "TCP"} / {@code "TLS"}
 *                        / {@code "SCTP"} / {@code "WS"} / {@code "WSS"}
 *                        — uppercase by convention
 * @param sentBy          host[:port] of the originator
 * @param params          via-params (branch, received, rport, ttl, maddr, …)
 *                        preserving insertion order
 */
public record ViaHeader(
        String protocolName,
        String protocolVersion,
        String transport,
        HostPort sentBy,
        Map<String, String> params) {

    public ViaHeader {
        Objects.requireNonNull(protocolName, "protocolName");
        Objects.requireNonNull(protocolVersion, "protocolVersion");
        Objects.requireNonNull(transport, "transport");
        Objects.requireNonNull(sentBy, "sentBy");
        Objects.requireNonNull(params, "params");
        params = Collections.unmodifiableMap(new LinkedHashMap<>(params));
    }

    /** RFC 3261 §17 — the transaction-identifying parameter. */
    public Optional<String> branch() {
        return Optional.ofNullable(params.get("branch"));
    }

    /** RFC 3581 — {@code received} parameter (set by next-hop server). */
    public Optional<String> received() {
        return Optional.ofNullable(params.get("received"));
    }

    /** RFC 3581 — {@code rport} parameter (present, present=value, or absent). */
    public Optional<String> rport() {
        return Optional.ofNullable(params.get("rport"));
    }

    public Optional<String> ttl() {
        return Optional.ofNullable(params.get("ttl"));
    }

    public Optional<String> maddr() {
        return Optional.ofNullable(params.get("maddr"));
    }

    /** Canonical wire form (matches RFC 3261 §25 ABNF). */
    public String asWire() {
        StringBuilder sb = new StringBuilder(64);
        sb.append(protocolName).append('/').append(protocolVersion).append('/')
                .append(transport).append(' ').append(sentBy.asWire());
        for (var entry : params.entrySet()) {
            sb.append(';').append(entry.getKey());
            if (!entry.getValue().isEmpty()) {
                sb.append('=').append(entry.getValue());
            }
        }
        return sb.toString();
    }

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {
        private String protocolName = "SIP";
        private String protocolVersion = "2.0";
        private String transport;
        private HostPort sentBy;
        private final Map<String, String> params = new LinkedHashMap<>();

        Builder() { }

        public Builder protocolName(String v)    { this.protocolName = v; return this; }
        public Builder protocolVersion(String v) { this.protocolVersion = v; return this; }
        public Builder transport(String v)       { this.transport = v; return this; }
        public Builder sentBy(HostPort v)        { this.sentBy = v; return this; }
        public Builder sentBy(String host, int port) {
            return sentBy(new HostPort(host, port));
        }
        public Builder param(String name, String value) {
            params.put(name, value == null ? "" : value);
            return this;
        }
        public Builder branch(String b)   { return param("branch", b); }
        public Builder received(String r) { return param("received", r); }
        public Builder rport(String r)    { return param("rport", r == null ? "" : r); }

        public ViaHeader build() {
            return new ViaHeader(protocolName, protocolVersion, transport, sentBy, params);
        }
    }
}
