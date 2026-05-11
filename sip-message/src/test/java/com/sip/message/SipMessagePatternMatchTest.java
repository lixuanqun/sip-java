package com.sip.message;

import com.sip.message.header.Headers;
import com.sip.message.uri.SipUri;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Demonstrates that {@link SipMessage} is a sealed hierarchy and pattern
 * matching is exhaustive without a default branch. If a new permitted subtype
 * is ever added, this test will fail to compile — a desired property.
 */
class SipMessagePatternMatchTest {

    @Test
    void switchOnSipMessageIsExhaustive() {
        SipMessage req = SipRequest.builder()
                .method(SipMethod.OPTIONS)
                .requestUri(SipUri.builder().host("example.com").build())
                .headers(Headers.empty())
                .build();
        SipMessage rsp = SipResponse.builder().status(200).reason("OK").build();

        assertThat(summarize(req)).startsWith("REQ ");
        assertThat(summarize(rsp)).isEqualTo("RSP 200");
    }

    private static String summarize(SipMessage m) {
        return switch (m) {
            case SipRequest r  -> "REQ " + r.method();
            case SipResponse r -> "RSP " + r.status();
        };
    }
}
