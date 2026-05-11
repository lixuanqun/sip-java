package com.sip.compliance.fixture;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.DynamicTest.dynamicTest;

/**
 * Self-test for the torture-fixture harness.
 *
 * <p>The parser itself does not exist yet — this test class verifies that the
 * fixture authoring pipeline works end-to-end: every {@code .raw} file
 * has a paired {@code .expect.properties}, every manifest is well-formed,
 * every fixture preserves CRLF byte exactness, and the declared metadata
 * is internally consistent with the raw bytes (e.g. {@code body.length}
 * matches the actual number of bytes after {@code CRLFCRLF}).</p>
 *
 * <p>Once the parser lands, a sibling test class will iterate the same
 * fixture set and feed each one to {@link com.sip.codec.SipParser}.</p>
 */
class FixtureRepositoryTest {

    private static final List<TortureFixture> FIXTURES = FixtureRepository.loadAll();

    @Test
    void repositoryFindsAllFixturesInDeterministicOrder() {
        assertThat(FIXTURES)
                .as("expected at least one fixture under each source bucket")
                .isNotEmpty();
        assertThat(FIXTURES).extracting(TortureFixture::source)
                .as("self-test and rfc4475 buckets must both be populated")
                .contains("self-test", "rfc4475");

        List<String> ids = FIXTURES.stream().map(TortureFixture::id).toList();
        assertThat(ids)
                .as("fixture ids must be unique")
                .doesNotHaveDuplicates();
        assertThat(ids)
                .as("fixture order is path-sorted for deterministic test runs")
                .isSortedAccordingTo(String::compareTo);
    }

    @TestFactory
    Iterable<DynamicTest> everyFixturePreservesCrlfByteExactness() {
        return FIXTURES.stream()
                .map(fx -> dynamicTest("CRLF: " + fx.id(), () -> assertCrlfClean(fx)))
                .toList();
    }

    @TestFactory
    Iterable<DynamicTest> everyAcceptFixtureIsInternallyConsistent() {
        return FIXTURES.stream()
                .filter(fx -> fx.expectation() instanceof FixtureExpectation.Accept)
                .map(fx -> dynamicTest("accept: " + fx.id(), () -> assertAcceptConsistent(fx)))
                .toList();
    }

    @TestFactory
    Iterable<DynamicTest> everyRejectFixtureCarriesACategory() {
        return FIXTURES.stream()
                .filter(fx -> fx.expectation() instanceof FixtureExpectation.Reject)
                .map(fx -> dynamicTest("reject: " + fx.id(), () -> assertRejectWellFormed(fx)))
                .toList();
    }

    private static void assertCrlfClean(TortureFixture fx) {
        byte[] b = fx.bytes();
        for (int i = 0; i < b.length; i++) {
            if (b[i] == '\n') {
                assertThat(i > 0 && b[i - 1] == '\r')
                        .as("fixture " + fx.id() + " offset " + i
                                + ": LF must be preceded by CR (wire-format CRLF)")
                        .isTrue();
            }
            if (b[i] == '\r') {
                assertThat(i + 1 < b.length && b[i + 1] == '\n')
                        .as("fixture " + fx.id() + " offset " + i
                                + ": CR must be followed by LF (no lone CR)")
                        .isTrue();
            }
        }
    }

    private static void assertAcceptConsistent(TortureFixture fx) {
        FixtureExpectation.Accept e = (FixtureExpectation.Accept) fx.expectation();

        byte[] bytes = fx.bytes();
        int sep = indexOfCrlfCrlf(bytes);
        assertThat(sep)
                .as("accept fixture " + fx.id() + ": header block must terminate in CRLFCRLF")
                .isGreaterThanOrEqualTo(0);

        int actualBody = bytes.length - (sep + 4);
        assertThat(actualBody)
                .as("accept fixture " + fx.id() + ": body.length manifest disagrees with raw")
                .isEqualTo(e.bodyLength());

        switch (e.kind()) {
            case REQUEST -> {
                assertThat(e.method())
                        .as(fx.id() + ": request must declare request.method")
                        .isPresent();
                assertThat(e.requestUri())
                        .as(fx.id() + ": request must declare request.uri")
                        .isPresent();
            }
            case RESPONSE -> {
                assertThat(e.status())
                        .as(fx.id() + ": response must declare response.status")
                        .isPresent();
                assertThat(e.reason())
                        .as(fx.id() + ": response must declare response.reason")
                        .isPresent();
                int s = e.status().orElseThrow();
                assertThat(s).isBetween(100, 699);
            }
        }

        assertThat(e.version()).startsWith("SIP/");
        assertThat(e.headerCount()).isGreaterThan(0);
    }

    private static void assertRejectWellFormed(TortureFixture fx) {
        FixtureExpectation.Reject r = (FixtureExpectation.Reject) fx.expectation();
        assertThat(r.category()).isNotBlank();
        assertThat(r.category()).matches("[a-z0-9][a-z0-9\\-]*[a-z0-9]");
    }

    /** Returns the offset of the first CRLFCRLF in {@code data}, or -1. */
    private static int indexOfCrlfCrlf(byte[] data) {
        for (int i = 0; i + 3 < data.length; i++) {
            if (data[i] == '\r' && data[i + 1] == '\n'
                    && data[i + 2] == '\r' && data[i + 3] == '\n') {
                return i;
            }
        }
        return -1;
    }
}
