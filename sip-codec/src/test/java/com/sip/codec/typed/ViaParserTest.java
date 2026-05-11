package com.sip.codec.typed;

import com.sip.codec.SipCodecException;
import com.sip.message.header.Headers;
import com.sip.message.header.typed.ViaHeader;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ViaParserTest {

    @Test
    void parsesSingleViaHeader() {
        ViaHeader v = ViaParser.parseSingle(
                "SIP/2.0/UDP pc33.atlanta.example.com;branch=z9hG4bKnashds10");
        assertThat(v.protocolName()).isEqualTo("SIP");
        assertThat(v.protocolVersion()).isEqualTo("2.0");
        assertThat(v.transport()).isEqualTo("UDP");
        assertThat(v.sentBy().host()).isEqualTo("pc33.atlanta.example.com");
        assertThat(v.sentBy().hasPort()).isFalse();
        assertThat(v.branch()).contains("z9hG4bKnashds10");
    }

    @Test
    void parsesIpv6SentBy() {
        ViaHeader v = ViaParser.parseSingle(
                "SIP/2.0/UDP [2001:db8::1]:5060;branch=z9hG4bK1");
        assertThat(v.sentBy().host()).isEqualTo("[2001:db8::1]");
        assertThat(v.sentBy().port()).isEqualTo(5060);
    }

    @Test
    void parsesMultipleViaValuesInSingleHeader() {
        Headers h = Headers.builder()
                .add("Via", "SIP/2.0/UDP h1;branch=b1, SIP/2.0/TCP h2;branch=b2")
                .build();
        List<ViaHeader> all = ViaParser.parseAll(h);
        assertThat(all).hasSize(2);
        assertThat(all.get(0).transport()).isEqualTo("UDP");
        assertThat(all.get(0).branch()).contains("b1");
        assertThat(all.get(1).transport()).isEqualTo("TCP");
        assertThat(all.get(1).branch()).contains("b2");
    }

    @Test
    void parsesAllAcrossMultipleViaHeaders() {
        Headers h = Headers.builder()
                .add("Via", "SIP/2.0/UDP h1;branch=b1")
                .add("Via", "SIP/2.0/TLS h2;branch=b2")
                .add("Via", "SIP/2.0/SCTP h3;branch=b3")
                .build();
        List<ViaHeader> all = ViaParser.parseAll(h);
        assertThat(all).hasSize(3);
        assertThat(all).extracting(ViaHeader::transport)
                .containsExactly("UDP", "TLS", "SCTP");
    }

    @Test
    void parsesReceivedAndRport() {
        ViaHeader v = ViaParser.parseSingle(
                "SIP/2.0/UDP host;branch=z9hG4bK1;received=192.0.2.5;rport=5060");
        assertThat(v.received()).contains("192.0.2.5");
        assertThat(v.rport()).contains("5060");
    }

    @Test
    void parsesValuelessRport() {
        ViaHeader v = ViaParser.parseSingle("SIP/2.0/UDP host;branch=z;rport");
        assertThat(v.rport()).contains("");
    }

    @Test
    void rejectsBadinv01StyleEmptySeparators() {
        // RFC 4475 §3.1.2.1 Via: "SIP/2.0/UDP 192.0.2.15;;,;,,"
        // The trailing `;;,;,,` produces empty parameter slots — must be rejected.
        assertThatThrownBy(() -> ViaParser.parseAll(Headers.builder()
                .add("Via", "SIP/2.0/UDP 192.0.2.15;;,;,,")
                .build()))
                .isInstanceOf(SipCodecException.class)
                .satisfies(t -> assertThat(((SipCodecException) t).category())
                        .isEqualTo(SipCodecException.Category.MALFORMED_HEADER));
    }

    @Test
    void rejectsMissingTransport() {
        assertThatThrownBy(() -> ViaParser.parseSingle("SIP/2.0 host"))
                .isInstanceOf(SipCodecException.class);
    }

    @Test
    void rejectsMissingSentBy() {
        assertThatThrownBy(() -> ViaParser.parseSingle("SIP/2.0/UDP"))
                .isInstanceOf(SipCodecException.class);
    }

    @Test
    void asWireRoundtrips() {
        String[] cases = {
                "SIP/2.0/UDP host.example.com;branch=z9hG4bK1",
                "SIP/2.0/TCP host;branch=b;received=192.0.2.1;rport=5060",
                "SIP/2.0/UDP [2001:db8::1]:5060;branch=z"
        };
        for (String in : cases) {
            ViaHeader parsed = ViaParser.parseSingle(in);
            String back = parsed.asWire();
            assertThat(ViaParser.parseSingle(back).asWire())
                    .as("roundtrip: " + in)
                    .isEqualTo(back);
        }
    }
}
