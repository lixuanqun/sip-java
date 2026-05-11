package com.sip.codec;

import com.sip.message.SipMessage;
import com.sip.message.SipMethod;
import com.sip.message.SipRequest;
import com.sip.message.SipResponse;
import com.sip.message.SipVersion;
import com.sip.message.header.HeaderName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SipParserTest {

    @Test
    void parsesMinimalOptionsRequest() {
        String raw =
                "OPTIONS sip:carol@example.com SIP/2.0\r\n"
                        + "Via: SIP/2.0/UDP host;branch=z9hG4bK1\r\n"
                        + "Max-Forwards: 70\r\n"
                        + "Content-Length: 0\r\n"
                        + "\r\n";

        SipMessage msg = SipParser.parse(raw);

        assertThat(msg).isInstanceOf(SipRequest.class);
        SipRequest req = (SipRequest) msg;
        assertThat(req.method()).isEqualTo(SipMethod.OPTIONS);
        assertThat(req.requestUri().asWire()).isEqualTo("sip:carol@example.com");
        assertThat(req.version()).isEqualTo(SipVersion.SIP_2_0);
        assertThat(req.headers().size()).isEqualTo(3);
        assertThat(req.body()).isEmpty();
    }

    @Test
    void parsesMinimal200OkResponse() {
        String raw =
                "SIP/2.0 200 OK\r\n"
                        + "Via: SIP/2.0/UDP host;branch=z9hG4bK1\r\n"
                        + "Content-Length: 0\r\n"
                        + "\r\n";

        SipMessage msg = SipParser.parse(raw);

        assertThat(msg).isInstanceOf(SipResponse.class);
        SipResponse rsp = (SipResponse) msg;
        assertThat(rsp.status()).isEqualTo(200);
        assertThat(rsp.reason()).isEqualTo("OK");
        assertThat(rsp.isSuccess()).isTrue();
        assertThat(rsp.headers().size()).isEqualTo(2);
    }

    @Test
    void unfoldsContinuationHeaders() {
        String raw =
                "OPTIONS sip:u@e.com SIP/2.0\r\n"
                        + "Accept: application/sdp,\r\n"
                        + " application/json\r\n"
                        + "Content-Length: 0\r\n"
                        + "\r\n";

        SipMessage msg = SipParser.parse(raw);
        SipRequest req = (SipRequest) msg;

        assertThat(req.headers().first(HeaderName.of("Accept")).orElseThrow().value())
                .isEqualTo("application/sdp, application/json");
        assertThat(req.headers().size()).isEqualTo(2);
    }

    @Test
    void framesBodyByContentLength() {
        byte[] body = "v=0\r\no=- 0 0 IN IP4 127.0.0.1\r\n".getBytes();
        String head =
                "INVITE sip:u@e.com SIP/2.0\r\n"
                        + "Via: SIP/2.0/UDP host;branch=z9hG4bK1\r\n"
                        + "Content-Type: application/sdp\r\n"
                        + "Content-Length: " + body.length + "\r\n"
                        + "\r\n";

        byte[] bytes = new byte[head.length() + body.length];
        System.arraycopy(head.getBytes(), 0, bytes, 0, head.length());
        System.arraycopy(body, 0, bytes, head.length(), body.length);

        SipRequest req = (SipRequest) SipParser.parse(bytes);
        assertThat(req.method()).isEqualTo(SipMethod.INVITE);
        assertThat(req.body()).isEqualTo(body);
    }

    @Test
    void rejectsMissingSipVersion() {
        String raw = "OPTIONS sip:carol@example.com\r\n\r\n";
        assertThatThrownBy(() -> SipParser.parse(raw))
                .isInstanceOf(SipCodecException.class)
                .satisfies(t -> {
                    SipCodecException e = (SipCodecException) t;
                    assertThat(e.category())
                            .isEqualTo(SipCodecException.Category.MALFORMED_START_LINE);
                });
    }

    @Test
    void rejectsUnknownSipVersion() {
        String raw = "OPTIONS sip:carol@example.com SIP/1.0\r\n\r\n";
        assertThatThrownBy(() -> SipParser.parse(raw))
                .isInstanceOf(SipCodecException.class)
                .satisfies(t -> assertThat(((SipCodecException) t).category())
                        .isEqualTo(SipCodecException.Category.UNKNOWN_VERSION));
    }

    @Test
    void rejectsContentLengthLargerThanBody() {
        String raw =
                "OPTIONS sip:u@e.com SIP/2.0\r\n"
                        + "Content-Length: 100\r\n"
                        + "\r\n"
                        + "short";
        assertThatThrownBy(() -> SipParser.parse(raw))
                .isInstanceOf(SipCodecException.class)
                .satisfies(t -> assertThat(((SipCodecException) t).category())
                        .isEqualTo(SipCodecException.Category.BAD_CONTENT_LENGTH));
    }

    @Test
    void rejectsTruncatedHeader() {
        String raw = "OPT";
        assertThatThrownBy(() -> SipParser.parse(raw))
                .isInstanceOf(SipCodecException.class)
                .satisfies(t -> assertThat(((SipCodecException) t).category())
                        .isEqualTo(SipCodecException.Category.TRUNCATED));
    }
}
