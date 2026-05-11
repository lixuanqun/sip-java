package com.sip.codec;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Locks in the public surface of the codec while the implementation is
 * scaffolded. As soon as the parser implementation lands, these tests
 * graduate to real behavioural assertions and the RFC 4475 fixtures
 * (in the compliance-tests module) become the conformance gate.
 */
class SipParserContractTest {

    @Test
    void parserSurfaceIsReachable() {
        assertThatThrownBy(() -> SipParser.parse("OPTIONS sip:carol@chicago.com SIP/2.0\r\n\r\n"))
                .isInstanceOf(UnsupportedOperationException.class);
    }
}
