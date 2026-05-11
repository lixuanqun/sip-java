package com.sip.message.header.typed;

import java.util.Objects;
import java.util.Optional;

/**
 * Contact header field value (RFC 3261 §20.10).
 *
 * <p>A Contact value is either:</p>
 * <ul>
 *   <li>A {@link #wildcard() wildcard} ("*") — only valid in a REGISTER
 *       intended to remove all bindings;</li>
 *   <li>A {@code name-addr} with optional parameters
 *       ({@code expires}, {@code q}, custom).</li>
 * </ul>
 */
public final class ContactValue {

    private static final ContactValue WILDCARD = new ContactValue(null);

    private final NameAddr nameAddr;

    private ContactValue(NameAddr nameAddr) {
        this.nameAddr = nameAddr;
    }

    public static ContactValue wildcard() {
        return WILDCARD;
    }

    public static ContactValue of(NameAddr nameAddr) {
        return new ContactValue(Objects.requireNonNull(nameAddr, "nameAddr"));
    }

    public boolean isWildcard() {
        return nameAddr == null;
    }

    public Optional<NameAddr> nameAddr() {
        return Optional.ofNullable(nameAddr);
    }

    /** RFC 3261 §20.10 — {@code expires} parameter (seconds), if present. */
    public Optional<Integer> expires() {
        if (nameAddr == null) return Optional.empty();
        return nameAddr.param("expires").map(Integer::parseInt);
    }

    /** RFC 3261 §20.10 — {@code q} parameter (preference 0..1), if present. */
    public Optional<Double> qValue() {
        if (nameAddr == null) return Optional.empty();
        return nameAddr.param("q").map(Double::parseDouble);
    }

    public String asWire() {
        return isWildcard() ? "*" : nameAddr.asWire();
    }

    @Override
    public boolean equals(Object obj) {
        return obj instanceof ContactValue other && Objects.equals(nameAddr, other.nameAddr);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(nameAddr);
    }

    @Override
    public String toString() {
        return asWire();
    }
}
