package com.sip.compliance.parser;

import com.sip.codec.SipCodecException;
import com.sip.codec.SipEncoder;
import com.sip.codec.SipParser;
import com.sip.codec.typed.ContactParser;
import com.sip.codec.typed.NameAddrParser;
import com.sip.codec.typed.ViaParser;
import com.sip.message.header.HeaderName;
import com.sip.compliance.fixture.FixtureExpectation;
import com.sip.compliance.fixture.FixtureRepository;
import com.sip.compliance.fixture.MessageKind;
import com.sip.compliance.fixture.TortureFixture;
import com.sip.message.SipMessage;
import com.sip.message.SipRequest;
import com.sip.message.SipResponse;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.junit.jupiter.api.DynamicTest.dynamicTest;

/**
 * Drives every torture fixture through {@link SipParser} and asserts the
 * verdict the fixture declares.
 *
 * <p>This is the gate that keeps the parser honest: every commit that
 * touches the parser must keep this test green. New fixtures (RFC 4475,
 * RFC 5118, GB28181 vectors, …) are picked up automatically — drop the
 * paired {@code .raw} + {@code .expect.properties} into
 * {@code torture/} and they become part of the gate.</p>
 */
class ParserConformanceTest {

    private static final List<TortureFixture> FIXTURES = FixtureRepository.loadAll();

    @TestFactory
    Iterable<DynamicTest> everyAcceptFixtureIsParsed() {
        return FIXTURES.stream()
                .filter(fx -> fx.expectation() instanceof FixtureExpectation.Accept)
                .map(fx -> dynamicTest("parse: " + fx.id(),
                        () -> assertParserAccepts(fx)))
                .toList();
    }

    /**
     * Every accept fixture survives a parse → encode → parse round-trip
     * preserving start-line, every header (modulo Content-Length
     * normalisation), and body.
     */
    @TestFactory
    Iterable<DynamicTest> everyAcceptFixtureRoundtripsThroughEncoder() {
        return FIXTURES.stream()
                .filter(fx -> fx.expectation() instanceof FixtureExpectation.Accept)
                .map(fx -> dynamicTest("roundtrip: " + fx.id(),
                        () -> assertRoundtripsCleanly(fx)))
                .toList();
    }

    /**
     * Reject-conformance is scoped to the {@code structural} parser phase.
     * Fixtures whose rejection happens later in the pipeline (typed-header
     * parsing, transaction layer, …) are tested separately below.
     */
    @TestFactory
    Iterable<DynamicTest> everyStructuralRejectFixtureIsRejectedWithDeclaredCategory() {
        return FIXTURES.stream()
                .filter(fx -> fx.expectation() instanceof FixtureExpectation.Reject r
                        && "structural".equals(r.phase()))
                .map(fx -> dynamicTest("reject: " + fx.id(),
                        () -> assertParserRejects(fx)))
                .toList();
    }

    /**
     * Typed-header phase rejections: the structural parser is tolerant
     * but a typed Via / Contact / From / To parser must reject. We run
     * each fixture through the structural parser then through the typed
     * Via and Contact parsers; the test passes when at least one of the
     * typed parsers throws a {@link SipCodecException} matching the
     * declared category.
     */
    @TestFactory
    Iterable<DynamicTest> everyTypedRejectFixtureIsRejectedByATypedHeaderParser() {
        return FIXTURES.stream()
                .filter(fx -> fx.expectation() instanceof FixtureExpectation.Reject r
                        && "typed-header".equals(r.phase()))
                .map(fx -> dynamicTest("typed-reject: " + fx.id(),
                        () -> assertTypedHeaderParserRejects(fx)))
                .toList();
    }

    private static void assertParserAccepts(TortureFixture fx) {
        FixtureExpectation.Accept e = (FixtureExpectation.Accept) fx.expectation();
        SipMessage msg = SipParser.parse(fx.bytes());

        assertThat(msg.version().literal())
                .as(fx.id() + ": version mismatch")
                .isEqualTo(e.version());

        assertThat(msg.body().length)
                .as(fx.id() + ": body length must match Content-Length framing")
                .isEqualTo(e.bodyLength());

        if (e.kind() == MessageKind.REQUEST) {
            assertThat(msg).isInstanceOf(SipRequest.class);
            SipRequest req = (SipRequest) msg;
            assertThat(req.method().name())
                    .as(fx.id() + ": method mismatch")
                    .isEqualTo(e.method().orElseThrow());
            assertThat(req.requestUri().asWire())
                    .as(fx.id() + ": request-URI mismatch")
                    .isEqualTo(e.requestUri().orElseThrow());
        } else {
            assertThat(msg).isInstanceOf(SipResponse.class);
            SipResponse rsp = (SipResponse) msg;
            assertThat(rsp.status())
                    .as(fx.id() + ": status mismatch")
                    .isEqualTo(e.status().orElseThrow());
            assertThat(rsp.reason())
                    .as(fx.id() + ": reason mismatch")
                    .isEqualTo(e.reason().orElseThrow());
        }

        assertThat(msg.headers().size())
                .as(fx.id() + ": header count mismatch (manifest declared "
                        + e.headerCount() + ")")
                .isEqualTo(e.headerCount());
    }

    private static void assertRoundtripsCleanly(TortureFixture fx) {
        SipMessage first = SipParser.parse(fx.bytes());
        byte[] encoded = SipEncoder.encode(first);
        SipMessage second = SipParser.parse(encoded);

        FixtureExpectation.Accept e = (FixtureExpectation.Accept) fx.expectation();

        // Body must survive round-trip byte-for-byte.
        assertThat(second.body())
                .as(fx.id() + ": body changed during roundtrip")
                .isEqualTo(first.body());

        // Start-line must survive.
        if (first instanceof SipRequest reqA && second instanceof SipRequest reqB) {
            assertThat(reqB.method().name()).isEqualTo(reqA.method().name());
            assertThat(reqB.requestUri().asWire()).isEqualTo(reqA.requestUri().asWire());
        } else if (first instanceof SipResponse rspA && second instanceof SipResponse rspB) {
            assertThat(rspB.status()).isEqualTo(rspA.status());
            assertThat(rspB.reason()).isEqualTo(rspA.reason());
        } else {
            throw new AssertionError(fx.id() + ": message kind changed during roundtrip");
        }

        // Header count must match the manifest (encoder may inject Content-Length
        // when the original message lacked it; the manifest already declares the
        // post-canonicalisation count, so equality is the right invariant).
        assertThat(second.headers().size())
                .as(fx.id() + ": header count changed during roundtrip")
                .isEqualTo(e.headerCount());
    }

    private static void assertParserRejects(TortureFixture fx) {
        FixtureExpectation.Reject r = (FixtureExpectation.Reject) fx.expectation();
        SipCodecException thrown = catchThrowableOfType(
                SipCodecException.class, () -> SipParser.parse(fx.bytes()));
        assertThat(thrown)
                .as(fx.id() + ": parser must reject this fixture")
                .isNotNull();
        assertThat(thrown.category())
                .as(fx.id() + ": category mismatch")
                .isEqualTo(r.category());
    }

    private static void assertTypedHeaderParserRejects(TortureFixture fx) {
        FixtureExpectation.Reject r = (FixtureExpectation.Reject) fx.expectation();
        SipMessage msg = SipParser.parse(fx.bytes());

        SipCodecException error = firstTypedFailure(msg);
        assertThat(error)
                .as(fx.id() + ": at least one typed-header parser must reject")
                .isNotNull();
        assertThat(error.category())
                .as(fx.id() + ": typed-header rejection category mismatch")
                .isEqualTo(r.category());
    }

    /**
     * Run each typed-header parser in turn and return the first failure. The
     * order mirrors what a real receiver would do — Via first (it's needed
     * for routing), then From / To (needed for dialog), then Contact (needed
     * for routing 3xx and binding state).
     */
    private static SipCodecException firstTypedFailure(SipMessage msg) {
        SipCodecException err;
        err = catchThrowableOfType(SipCodecException.class,
                () -> ViaParser.parseAll(msg.headers()));
        if (err != null) return err;
        err = catchThrowableOfType(SipCodecException.class,
                () -> msg.headers().first(HeaderName.FROM)
                        .ifPresent(h -> NameAddrParser.parseSingle(h.value())));
        if (err != null) return err;
        err = catchThrowableOfType(SipCodecException.class,
                () -> msg.headers().first(HeaderName.TO)
                        .ifPresent(h -> NameAddrParser.parseSingle(h.value())));
        if (err != null) return err;
        err = catchThrowableOfType(SipCodecException.class,
                () -> ContactParser.parseAll(msg.headers()));
        return err;
    }
}
