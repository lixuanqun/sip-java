package com.sip.compliance.fixture;

import java.util.Objects;

/**
 * A single conformance fixture.
 *
 * @param id          identifier of the form {@code source/name} (e.g.
 *                    {@code rfc4475/3.1.1.1-short-tortuous-invite}).
 *                    Used in test names and diagnostics.
 * @param source      source taxonomy bucket ({@code rfc4475}, {@code rfc5118},
 *                    {@code self-test}).
 * @param bytes       byte-exact wire representation, including CRLF and body.
 * @param expectation declarative outcome the parser must satisfy.
 */
public record TortureFixture(
        String id,
        String source,
        byte[] bytes,
        FixtureExpectation expectation) {

    public TortureFixture {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(bytes, "bytes");
        Objects.requireNonNull(expectation, "expectation");
        bytes = bytes.clone();
    }

    @Override
    public byte[] bytes() {
        return bytes.clone();
    }

    public int size() {
        return bytes.length;
    }
}
