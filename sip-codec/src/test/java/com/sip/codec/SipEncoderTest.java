package com.sip.codec;

import com.sip.message.SipMessage;
import com.sip.message.SipMethod;
import com.sip.message.SipRequest;
import com.sip.message.SipResponse;
import com.sip.message.SipVersion;
import com.sip.message.header.Headers;
import com.sip.message.uri.OpaqueUri;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

class SipEncoderTest {

    @Test
    void encodesMinimalOptionsRequest() {
        SipRequest req = new SipRequest(
                SipMethod.OPTIONS,
                new OpaqueUri("sip", "carol@example.com"),
                SipVersion.SIP_2_0,
                Headers.builder()
                        .add("Via", "SIP/2.0/UDP host;branch=z9hG4bK1")
                        .add("Max-Forwards", "70")
                        .build(),
                new byte[0]);

        byte[] bytes = SipEncoder.encode(req);
        String text = new String(bytes, StandardCharsets.US_ASCII);

        assertThat(text).isEqualTo(
                "OPTIONS sip:carol@example.com SIP/2.0\r\n"
                        + "Via: SIP/2.0/UDP host;branch=z9hG4bK1\r\n"
                        + "Max-Forwards: 70\r\n"
                        + "Content-Length: 0\r\n"
                        + "\r\n");
    }

    @Test
    void encodesResponseWith3DigitStatus() {
        SipResponse rsp = new SipResponse(
                SipVersion.SIP_2_0, 200, "OK",
                Headers.empty(),
                new byte[0]);

        String text = new String(SipEncoder.encode(rsp), StandardCharsets.UTF_8);

        assertThat(text).startsWith("SIP/2.0 200 OK\r\n");
        assertThat(text).endsWith("Content-Length: 0\r\n\r\n");
    }

    @Test
    void contentLengthIsAlwaysDerivedFromActualBody() {
        // Even though the message carries Content-Length: 999, the encoder must
        // emit the real body length to keep the wire output self-consistent.
        byte[] body = "hello".getBytes(StandardCharsets.UTF_8);
        SipRequest req = new SipRequest(
                SipMethod.MESSAGE,
                new OpaqueUri("sip", "u@e.com"),
                SipVersion.SIP_2_0,
                Headers.builder()
                        .add("Content-Type", "text/plain")
                        .add("Content-Length", "999")
                        .build(),
                body);

        String text = new String(SipEncoder.encode(req), StandardCharsets.UTF_8);
        assertThat(text)
                .contains("Content-Length: 5\r\n")
                .doesNotContain("Content-Length: 999")
                .endsWith("\r\n\r\nhello");
    }

    @Test
    void encoderInjectsContentLengthEvenWhenAbsent() {
        SipRequest req = new SipRequest(
                SipMethod.OPTIONS,
                new OpaqueUri("sip", "u@e.com"),
                SipVersion.SIP_2_0,
                Headers.empty(),
                new byte[0]);

        String text = new String(SipEncoder.encode(req), StandardCharsets.US_ASCII);
        assertThat(text).contains("Content-Length: 0");
    }

    @Test
    void roundtripPreservesParsedMessage() {
        String wire =
                "INVITE sip:bob@biloxi.example.com SIP/2.0\r\n"
                        + "Via: SIP/2.0/UDP pc33.atlanta;branch=z9hG4bK1\r\n"
                        + "From: Alice <sip:alice@atlanta>;tag=1\r\n"
                        + "To: Bob <sip:bob@biloxi>\r\n"
                        + "Call-ID: a84b4c76e66710\r\n"
                        + "CSeq: 314159 INVITE\r\n"
                        + "Max-Forwards: 70\r\n"
                        + "Content-Length: 0\r\n"
                        + "\r\n";

        SipMessage first = SipParser.parse(wire);
        byte[] encoded = SipEncoder.encode(first);
        SipMessage second = SipParser.parse(encoded);

        assertThat(((SipRequest) second).method()).isEqualTo(SipMethod.INVITE);
        assertThat(((SipRequest) second).headers().size())
                .isEqualTo(((SipRequest) first).headers().size());
        assertThat(second.body()).isEqualTo(first.body());
    }
}
