package com.sip.gb28181;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GbXmlTest {

    @Test
    void buildsKeepaliveXml() {
        String xml = GbMessages.keepaliveXml(42, "34020000001320000001", "OK");
        assertThat(xml).contains("<?xml version=\"1.0\" encoding=\"UTF-8\"?>");
        assertThat(xml).contains("<CmdType>Keepalive</CmdType>");
        assertThat(xml).contains("<SN>42</SN>");
        assertThat(xml).contains("<DeviceID>34020000001320000001</DeviceID>");
        assertThat(xml).contains("<Status>OK</Status>");
    }

    @Test
    void buildsCatalogQueryXml() {
        String xml = GbMessages.catalogQueryXml(7, "34020000001320000001");
        assertThat(xml).contains("<CmdType>Catalog</CmdType>");
        assertThat(xml).contains("<SN>7</SN>");
    }

    @Test
    void parsesFlatEnvelope() {
        String xml = """
                <?xml version="1.0" encoding="UTF-8"?>
                <Notify>
                  <CmdType>Keepalive</CmdType>
                  <SN>1</SN>
                  <DeviceID>34020000001320000001</DeviceID>
                  <Status>OK</Status>
                </Notify>
                """;
        GbXmlParser.Parsed p = GbXmlParser.parse(xml);
        assertThat(p.rootElement()).isEqualTo("Notify");
        assertThat(p.command()).contains(GbCommand.KEEPALIVE);
        assertThat(p.get("SN")).contains("1");
        assertThat(p.get("DeviceID")).contains("34020000001320000001");
    }

    @Test
    void roundtripsKeepalive() {
        String original = GbMessages.keepaliveXml(99, "34020000001320000001", "OK");
        GbXmlParser.Parsed p = GbXmlParser.parse(original);
        assertThat(p.rootElement()).isEqualTo("Notify");
        assertThat(p.command()).contains(GbCommand.KEEPALIVE);
        assertThat(p.get("SN")).contains("99");
        assertThat(p.get("Status")).contains("OK");
    }

    @Test
    void unescapesEntities() {
        String xml = """
                <Foo>
                  <Name>A &amp; B &lt;test&gt;</Name>
                </Foo>
                """;
        GbXmlParser.Parsed p = GbXmlParser.parse(xml);
        assertThat(p.get("Name")).contains("A & B <test>");
    }

    @Test
    void escapesSpecialChars() {
        String xml = GbXmlBuilder.envelope("Foo")
                .text("Bar", "A & B <test>")
                .build();
        assertThat(xml).contains("&amp;");
        assertThat(xml).contains("&lt;");
        assertThat(xml).contains("&gt;");
        // round-trip
        assertThat(GbXmlParser.parse(xml).get("Bar"))
                .contains("A & B <test>");
    }

    @Test
    void rejectsUnknownCmdType() {
        assertThatThrownBy(() -> GbCommand.of("WhatIsThis"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void recognizesAllStandardCommands() {
        assertThat(GbCommand.of("Catalog")).isEqualTo(GbCommand.CATALOG);
        assertThat(GbCommand.of("DeviceInfo")).isEqualTo(GbCommand.DEVICE_INFO);
        assertThat(GbCommand.of("Alarm")).isEqualTo(GbCommand.ALARM);
        assertThat(GbCommand.of("MobilePosition")).isEqualTo(GbCommand.MOBILE_POSITION);
        // case insensitive
        assertThat(GbCommand.of("catalog")).isEqualTo(GbCommand.CATALOG);
    }
}
