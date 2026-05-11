package com.sip.message.uri;

import java.util.Locale;
import java.util.Objects;

/**
 * Catch-all URI representation for schemes the codec does not parse natively
 * (e.g. {@code tel:}, {@code http:}, {@code urn:}).
 *
 * <p>Stores the scheme and the rest of the URI verbatim. Useful for routing
 * pass-through scenarios where we forward the URI without interpretation.</p>
 */
public record OpaqueUri(String scheme, String schemeSpecificPart) implements Uri {

    public OpaqueUri {
        Objects.requireNonNull(scheme, "scheme");
        Objects.requireNonNull(schemeSpecificPart, "schemeSpecificPart");
        if (scheme.isEmpty()) {
            throw new IllegalArgumentException("scheme must not be empty");
        }
        scheme = scheme.toLowerCase(Locale.ROOT);
    }

    @Override
    public String asWire() {
        return scheme + ":" + schemeSpecificPart;
    }
}
