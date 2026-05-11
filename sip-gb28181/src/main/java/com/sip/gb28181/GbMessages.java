package com.sip.gb28181;

import com.sip.message.SipMethod;
import com.sip.message.SipRequest;
import com.sip.message.SipVersion;
import com.sip.message.header.Headers;
import com.sip.message.uri.SipUri;
import com.sip.ua.Branch;
import com.sip.ua.SipStackInfo;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Builders for the common GB28181 message bodies and matching SIP
 * envelopes.
 *
 * <p>All MANSCDP bodies are emitted as UTF-8 and carried inside a SIP
 * {@code MESSAGE} request with
 * {@code Content-Type: Application/MANSCDP+xml}.</p>
 */
public final class GbMessages {

    /** MIME media type for MANSCDP XML bodies (GB/T 28181-2016 §9.1). */
    public static final String MANSCDP_CONTENT_TYPE = "Application/MANSCDP+xml";

    private static final AtomicInteger SN = new AtomicInteger();

    private GbMessages() { }

    /** Allocate a unique serial number for a query/response correlation pair. */
    public static int nextSerialNumber() {
        return SN.incrementAndGet();
    }

    /** Build the XML body for a Keepalive notification. */
    public static String keepaliveXml(int sn, String deviceId, String status) {
        return GbXmlBuilder.envelope("Notify")
                .text("CmdType", GbCommand.KEEPALIVE.wireName())
                .text("SN", Integer.toString(sn))
                .text("DeviceID", deviceId)
                .text("Status", status == null ? "OK" : status)
                .build();
    }

    /** Build the XML body for a Catalog query (platform → device). */
    public static String catalogQueryXml(int sn, String deviceId) {
        return GbXmlBuilder.envelope("Query")
                .text("CmdType", GbCommand.CATALOG.wireName())
                .text("SN", Integer.toString(sn))
                .text("DeviceID", deviceId)
                .build();
    }

    /** Build the XML body for a DeviceInfo query (platform → device). */
    public static String deviceInfoQueryXml(int sn, String deviceId) {
        return GbXmlBuilder.envelope("Query")
                .text("CmdType", GbCommand.DEVICE_INFO.wireName())
                .text("SN", Integer.toString(sn))
                .text("DeviceID", deviceId)
                .build();
    }

    /** Build the XML body for a DeviceStatus query. */
    public static String deviceStatusQueryXml(int sn, String deviceId) {
        return GbXmlBuilder.envelope("Query")
                .text("CmdType", GbCommand.DEVICE_STATUS.wireName())
                .text("SN", Integer.toString(sn))
                .text("DeviceID", deviceId)
                .build();
    }

    /**
     * Wrap an arbitrary MANSCDP XML payload in a SIP MESSAGE request
     * suitable for sending to {@code targetAor} from {@code localAor}.
     */
    public static SipRequest manscdpMessage(SipUri targetAor, SipUri localAor,
                                              SipUri requestUri,
                                              String fromTag, String callId,
                                              int cseqNumber, String xmlBody,
                                              String viaSentBy) {
        byte[] body = xmlBody.getBytes(StandardCharsets.UTF_8);
        Headers headers = Headers.builder()
                .add("Via", "SIP/2.0/UDP " + viaSentBy
                        + ";branch=" + Branch.newBranch() + ";rport")
                .add("Max-Forwards", "70")
                .add("From", "<" + localAor.asWire() + ">;tag=" + fromTag)
                .add("To", "<" + targetAor.asWire() + ">")
                .add("Call-ID", callId)
                .add("CSeq", cseqNumber + " MESSAGE")
                .add("Content-Type", MANSCDP_CONTENT_TYPE)
                .add("Content-Length", Integer.toString(body.length))
                .add("User-Agent", SipStackInfo.userAgent())
                .build();
        return new SipRequest(SipMethod.MESSAGE, requestUri,
                SipVersion.SIP_2_0, headers, body);
    }
}
