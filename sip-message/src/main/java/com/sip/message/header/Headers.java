package com.sip.message.header;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * An ordered, multi-valued, immutable list of SIP headers.
 *
 * <p>Construction goes through {@link #builder()} so that:</p>
 * <ul>
 *   <li>Insertion order is preserved (matters for {@code Via}, {@code Route},
 *       {@code Record-Route}).</li>
 *   <li>Repeated headers are kept (RFC 3261 §7.3.1 — comma-separated values
 *       are equivalent to multiple headers and the codec normalizes to the
 *       multi-header form).</li>
 *   <li>Lookups by {@link HeaderName} are O(1) amortized.</li>
 * </ul>
 */
public final class Headers {

    private static final Headers EMPTY = new Headers(List.of(), Map.of());

    private final List<RawHeader> ordered;
    private final Map<HeaderName, List<RawHeader>> byName;

    private Headers(List<RawHeader> ordered, Map<HeaderName, List<RawHeader>> byName) {
        this.ordered = ordered;
        this.byName = byName;
    }

    public static Headers empty() {
        return EMPTY;
    }

    public static Builder builder() {
        return new Builder();
    }

    /** Returns all headers in insertion order. */
    public List<RawHeader> asList() {
        return ordered;
    }

    /** All values for the given name, in insertion order. */
    public List<RawHeader> all(HeaderName name) {
        Objects.requireNonNull(name, "name");
        List<RawHeader> list = byName.get(name);
        return list == null ? List.of() : list;
    }

    /** First value for the given name, if any. */
    public Optional<RawHeader> first(HeaderName name) {
        List<RawHeader> list = all(name);
        return list.isEmpty() ? Optional.empty() : Optional.of(list.get(0));
    }

    public boolean contains(HeaderName name) {
        return !all(name).isEmpty();
    }

    public int size() {
        return ordered.size();
    }

    public boolean isEmpty() {
        return ordered.isEmpty();
    }

    /** Returns a new builder pre-populated with these headers. */
    public Builder toBuilder() {
        Builder b = new Builder();
        b.entries.addAll(this.ordered);
        return b;
    }

    public static final class Builder {

        private final List<RawHeader> entries = new ArrayList<>();

        Builder() { }

        public Builder add(RawHeader header) {
            entries.add(Objects.requireNonNull(header, "header"));
            return this;
        }

        public Builder add(HeaderName name, String value) {
            return add(new RawHeader(name, value));
        }

        public Builder add(String name, String value) {
            return add(RawHeader.of(name, value));
        }

        /** Removes all headers with the given name, then adds a single value. */
        public Builder set(HeaderName name, String value) {
            entries.removeIf(h -> h.name().equals(name));
            return add(new RawHeader(name, value));
        }

        public Headers build() {
            if (entries.isEmpty()) {
                return EMPTY;
            }
            List<RawHeader> ordered = List.copyOf(entries);
            Map<HeaderName, List<RawHeader>> byName = new HashMap<>();
            for (RawHeader h : ordered) {
                byName.computeIfAbsent(h.name(), k -> new ArrayList<>()).add(h);
            }
            Map<HeaderName, List<RawHeader>> immutable = new HashMap<>(byName.size());
            for (Map.Entry<HeaderName, List<RawHeader>> e : byName.entrySet()) {
                immutable.put(e.getKey(), List.copyOf(e.getValue()));
            }
            return new Headers(ordered, Collections.unmodifiableMap(immutable));
        }
    }
}
