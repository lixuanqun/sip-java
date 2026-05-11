package com.sip.codec.typed;

import com.sip.codec.SipCodecException;
import com.sip.message.header.typed.NameAddr;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class NameAddrParserTest {

    @Test
    void parsesBareAddrSpec() {
        NameAddr a = NameAddrParser.parseSingle("sip:alice@atlanta.example.com");
        assertThat(a.displayName()).isEmpty();
        assertThat(a.uri().asWire()).isEqualTo("sip:alice@atlanta.example.com");
        assertThat(a.params()).isEmpty();
    }

    @Test
    void parsesBareAddrSpecWithTag() {
        NameAddr a = NameAddrParser.parseSingle("sip:alice@atlanta.example.com;tag=1928301774");
        assertThat(a.displayName()).isEmpty();
        assertThat(a.tag()).contains("1928301774");
    }

    @Test
    void parsesAngleBracketedAddrSpec() {
        NameAddr a = NameAddrParser.parseSingle("<sip:bob@biloxi.example.com>;tag=a6c85cf");
        assertThat(a.displayName()).isEmpty();
        assertThat(a.uri().scheme()).isEqualTo("sip");
        assertThat(a.tag()).contains("a6c85cf");
    }

    @Test
    void parsesTokenDisplayName() {
        NameAddr a = NameAddrParser.parseSingle("Alice <sip:alice@atlanta>;tag=1");
        assertThat(a.displayName()).contains("Alice");
        assertThat(a.tag()).contains("1");
    }

    @Test
    void parsesNoLwsBetweenDisplayNameAndAngle() {
        // RFC 4475 §3.1.1.6 lwsdisp: "caller<sip:caller@example.com>;tag=323"
        NameAddr a = NameAddrParser.parseSingle("caller<sip:caller@example.com>;tag=323");
        assertThat(a.displayName()).contains("caller");
        assertThat(a.tag()).contains("323");
    }

    @Test
    void parsesQuotedDisplayName() {
        NameAddr a = NameAddrParser.parseSingle(
                "\"J Doe\" <sip:j.doe@example.com>;tag=t1");
        assertThat(a.displayName()).contains("J Doe");
        assertThat(a.tag()).contains("t1");
    }

    @Test
    void parsesQuotedDisplayNameWithEscapes() {
        NameAddr a = NameAddrParser.parseSingle(
                "\"J Rosenberg \\\\\\\"\" <sip:jr@example.com>");
        // Quoted "J Rosenberg \\\"" → unescaped to: J Rosenberg \"
        assertThat(a.displayName()).contains("J Rosenberg \\\"");
    }

    @Test
    void parsesListOfNameAddrs() {
        List<NameAddr> list = NameAddrParser.parseList(
                "<sip:a@h.com>, Bob <sip:b@h.com>, \"Carol\" <sip:c@h.com>;tag=t");
        assertThat(list).hasSize(3);
        assertThat(list.get(1).displayName()).contains("Bob");
        assertThat(list.get(2).tag()).contains("t");
    }

    @Test
    void rejectsMissingClosingAngle() {
        assertThatThrownBy(() -> NameAddrParser.parseSingle("Alice <sip:a@b"))
                .isInstanceOf(SipCodecException.class)
                .satisfies(t -> assertThat(((SipCodecException) t).category())
                        .isEqualTo(SipCodecException.Category.MALFORMED_HEADER));
    }

    @Test
    void rejectsUnterminatedQuotedString() {
        assertThatThrownBy(() -> NameAddrParser.parseSingle("\"never closed <sip:a@b>"))
                .isInstanceOf(SipCodecException.class);
    }

    @Test
    void rejectsBadinv01StyleContact() {
        // RFC 4475 §3.1.2.1 Contact: "\"Joe\" <sip:joe@example.org>;;;;"
        assertThatThrownBy(() -> NameAddrParser.parseSingle(
                "\"Joe\" <sip:joe@example.org>;;;;"))
                .isInstanceOf(SipCodecException.class)
                .satisfies(t -> assertThat(((SipCodecException) t).category())
                        .isEqualTo(SipCodecException.Category.MALFORMED_HEADER));
    }

    @Test
    void asWireRoundtrips() {
        String[] cases = {
                "sip:alice@atlanta",
                "<sip:bob@biloxi>;tag=t",
                "Alice <sip:alice@atlanta>;tag=1",
                "\"J Doe\" <sip:jd@example.com>;tag=u"
        };
        for (String in : cases) {
            NameAddr parsed = NameAddrParser.parseSingle(in);
            String back = parsed.asWire();
            assertThat(NameAddrParser.parseSingle(back).asWire())
                    .as("roundtrip: " + in)
                    .isEqualTo(back);
        }
    }
}
