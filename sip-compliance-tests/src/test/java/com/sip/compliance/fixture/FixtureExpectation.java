package com.sip.compliance.fixture;

import java.util.Optional;

/**
 * Declarative expectation attached to each torture fixture.
 *
 * <p>Sealed so the harness can pattern-match exhaustively on the verdict
 * and tests stay total. Two outcomes:</p>
 *
 * <ul>
 *   <li>{@link Accept} — the parser must succeed and produce a message
 *       matching the declared metadata.</li>
 *   <li>{@link Reject} — the parser must throw and the rejection should
 *       fall into the declared category.</li>
 * </ul>
 */
public sealed interface FixtureExpectation
        permits FixtureExpectation.Accept, FixtureExpectation.Reject {

    /** Expected verdict when the parser sees this fixture. */
    record Accept(
            MessageKind kind,
            Optional<String> method,
            Optional<String> requestUri,
            Optional<Integer> status,
            Optional<String> reason,
            String version,
            int headerCount,
            int bodyLength) implements FixtureExpectation { }

    /** The parser must reject this fixture; the category groups the failure. */
    record Reject(String category, String detail) implements FixtureExpectation { }
}
