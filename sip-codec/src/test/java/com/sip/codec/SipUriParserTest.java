package com.sip.codec;

import com.sip.message.uri.OpaqueUri;
import com.sip.message.uri.SipUri;
import com.sip.message.uri.Uri;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SipUriParserTest {

    @Test
    void parsesBareHost() {
        Uri uri = SipUriParser.parse("sip:example.com");
        assertThat(uri).isInstanceOf(SipUri.class);
        SipUri sip = (SipUri) uri;
        assertThat(sip.secure()).isFalse();
        assertThat(sip.host()).isEqualTo("example.com");
        assertThat(sip.user()).isEmpty();
        assertThat(sip.hasPort()).isFalse();
    }

    @Test
    void parsesSipsScheme() {
        SipUri uri = (SipUri) SipUriParser.parse("sips:alice@atlanta.example.com");
        assertThat(uri.secure()).isTrue();
        assertThat(uri.user()).contains("alice");
    }

    @Test
    void parsesUserAndHost() {
        SipUri uri = (SipUri) SipUriParser.parse("sip:alice@atlanta.example.com");
        assertThat(uri.user()).contains("alice");
        assertThat(uri.host()).isEqualTo("atlanta.example.com");
    }

    @Test
    void parsesUserPasswordHostPort() {
        SipUri uri = (SipUri) SipUriParser.parse("sip:alice:secret@atlanta:5070");
        assertThat(uri.user()).contains("alice");
        assertThat(uri.password()).contains("secret");
        assertThat(uri.host()).isEqualTo("atlanta");
        assertThat(uri.port()).isEqualTo(5070);
    }

    @Test
    void parsesUriParameters() {
        SipUri uri = (SipUri) SipUriParser.parse(
                "sip:bob@biloxi.com;transport=tcp;user=phone;lr");
        assertThat(uri.params()).containsEntry("transport", "tcp");
        assertThat(uri.params()).containsEntry("user", "phone");
        assertThat(uri.params()).containsEntry("lr", "");
        assertThat(uri.transport()).contains("tcp");
    }

    @Test
    void parsesUriHeaders() {
        SipUri uri = (SipUri) SipUriParser.parse(
                "sip:carol@chicago.com?Subject=meeting&Priority=urgent");
        assertThat(uri.headers()).containsEntry("Subject", "meeting");
        assertThat(uri.headers()).containsEntry("Priority", "urgent");
    }

    @Test
    void parsesIpv6Reference() {
        SipUri uri = (SipUri) SipUriParser.parse("sip:alice@[2001:db8::1]:5060");
        assertThat(uri.host()).isEqualTo("[2001:db8::1]");
        assertThat(uri.port()).isEqualTo(5060);
    }

    @Test
    void parsesIpv6ReferenceWithoutPort() {
        SipUri uri = (SipUri) SipUriParser.parse("sip:[2001:db8::1]");
        assertThat(uri.host()).isEqualTo("[2001:db8::1]");
        assertThat(uri.hasPort()).isFalse();
    }

    @Test
    void parsesSemicolonInUserpart() {
        // RFC 4475 §3.1.1.9 example — the user contains an escaped @ and a ;
        SipUri uri = (SipUri) SipUriParser.parse(
                "sip:user;par=u%40example.net@example.com");
        // The user-part splitter on '@' is RIGHTMOST, so 'user;par=u%40example.net'
        // is treated as user and 'example.com' is host. Verify this.
        assertThat(uri.user()).contains("user;par=u%40example.net");
        assertThat(uri.host()).isEqualTo("example.com");
    }

    @Test
    void nonSipSchemeBecomesOpaqueUri() {
        Uri uri = SipUriParser.parse("tel:+14155551212");
        assertThat(uri).isInstanceOf(OpaqueUri.class);
        assertThat(uri.scheme()).isEqualTo("tel");
        assertThat(((OpaqueUri) uri).schemeSpecificPart()).isEqualTo("+14155551212");
    }

    @Test
    void roundtripsViaAsWire() {
        String[] cases = {
                "sip:example.com",
                "sips:alice@atlanta.example.com",
                "sip:bob@biloxi.com;transport=tcp;lr",
                "sip:carol@chicago.com:5070",
                "sip:alice@[2001:db8::1]:5060",
                "sip:user@example.com?Subject=meeting"
        };
        for (String in : cases) {
            Uri parsed = SipUriParser.parse(in);
            String back = parsed.asWire();
            assertThat(SipUriParser.parse(back).asWire())
                    .as("roundtrip for: " + in)
                    .isEqualTo(back);
        }
    }

    @Test
    void rejectsEmptyHost() {
        assertThatThrownBy(() -> SipUriParser.parse("sip:alice@"))
                .isInstanceOf(SipCodecException.class)
                .satisfies(t -> assertThat(((SipCodecException) t).category())
                        .isEqualTo(SipCodecException.Category.MALFORMED_HEADER));
    }

    @Test
    void rejectsInvalidPort() {
        assertThatThrownBy(() -> SipUriParser.parse("sip:host:99999"))
                .isInstanceOf(SipCodecException.class);
    }

    @Test
    void rejectsBadIpv6Reference() {
        assertThatThrownBy(() -> SipUriParser.parse("sip:[2001:db8::1"))
                .isInstanceOf(SipCodecException.class);
    }

    @Test
    void rejectsEmptyInput() {
        assertThatThrownBy(() -> SipUriParser.parse(""))
                .isInstanceOf(SipCodecException.class);
    }

    @Test
    void rejectsMissingScheme() {
        assertThatThrownBy(() -> SipUriParser.parse("alice@example.com"))
                .isInstanceOf(SipCodecException.class);
    }
}
