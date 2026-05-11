package com.sip.gb28181;

import com.sip.codec.SipEncoder;
import com.sip.codec.SipParser;
import com.sip.message.SipMessage;
import com.sip.message.SipMethod;
import com.sip.message.SipRequest;
import com.sip.message.header.HeaderName;
import com.sip.message.uri.SipUri;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

class GbMessagesTest {

    @Test
    void manscdpMessageEncodesAndParsesIdentically() {
        SipUri target = SipUri.builder()
                .user("34020000001320000001").host("3402000000").build();
        SipUri local = SipUri.builder()
                .user("34020000002000000001").host("3402000000").build();
        String xml = GbMessages.keepaliveXml(1, "34020000001320000001", "OK");

        SipRequest req = GbMessages.manscdpMessage(target, local, target,
                "ftag-1", "callid@gb28181", 1, xml, "127.0.0.1:5060");

        // wire encode → parse → verify
        byte[] bytes = SipEncoder.encode(req);
        SipMessage parsed = SipParser.parse(bytes);
        assertThat(parsed).isInstanceOf(SipRequest.class);
        SipRequest got = (SipRequest) parsed;
        assertThat(got.method()).isEqualTo(SipMethod.MESSAGE);
        assertThat(got.requestUri().asWire())
                .isEqualTo("sip:34020000001320000001@3402000000");
        assertThat(got.headers().first(HeaderName.CONTENT_TYPE).orElseThrow().value())
                .isEqualTo(GbMessages.MANSCDP_CONTENT_TYPE);

        String parsedBody = new String(got.body(), StandardCharsets.UTF_8);
        assertThat(parsedBody).contains("<CmdType>Keepalive</CmdType>");
        assertThat(parsedBody).contains("<DeviceID>34020000001320000001</DeviceID>");

        GbXmlParser.Parsed xmlParsed = GbXmlParser.parse(parsedBody);
        assertThat(xmlParsed.command()).contains(GbCommand.KEEPALIVE);
    }

    @Test
    void catalogQueryRoundtripsThroughSipAndXml() {
        SipUri target = SipUri.builder().user("dev").host("h").build();
        SipUri local = SipUri.builder().user("plat").host("h").build();
        int sn = GbMessages.nextSerialNumber();
        String xml = GbMessages.catalogQueryXml(sn, "34020000001320000001");

        SipRequest req = GbMessages.manscdpMessage(target, local, target,
                "ftag-2", "cid@x", 1, xml, "127.0.0.1:5060");
        byte[] bytes = SipEncoder.encode(req);

        SipRequest parsed = (SipRequest) SipParser.parse(bytes);
        String body = new String(parsed.body(), StandardCharsets.UTF_8);
        GbXmlParser.Parsed p = GbXmlParser.parse(body);
        assertThat(p.rootElement()).isEqualTo("Query");
        assertThat(p.command()).contains(GbCommand.CATALOG);
        assertThat(p.get("SN")).contains(Integer.toString(sn));
    }

    @Test
    void serialNumbersAreMonotonic() {
        int a = GbMessages.nextSerialNumber();
        int b = GbMessages.nextSerialNumber();
        int c = GbMessages.nextSerialNumber();
        assertThat(a).isLessThan(b).isLessThan(c);
    }
}
