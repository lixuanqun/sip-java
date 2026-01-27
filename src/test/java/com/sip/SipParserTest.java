package com.sip;

import com.sip.core.SIPMessage;
import com.sip.core.SIPRequest;
import com.sip.core.SIPResponse;
import com.sip.parser.SIPParser;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * SIP 解析器测试
 */
public class SipParserTest {
    
    @Test
    void testParseInviteRequest() throws Exception {
        String message = """
            INVITE sip:bob@biloxi.com SIP/2.0\r
            Via: SIP/2.0/UDP pc33.atlanta.com;branch=z9hG4bK776asdhds\r
            Max-Forwards: 70\r
            To: Bob <sip:bob@biloxi.com>\r
            From: Alice <sip:alice@atlanta.com>;tag=1928301774\r
            Call-ID: a84b4c76e66710@pc33.atlanta.com\r
            CSeq: 314159 INVITE\r
            Contact: <sip:alice@pc33.atlanta.com>\r
            Content-Type: application/sdp\r
            Content-Length: 0\r
            \r
            """;
        
        SIPMessage sipMessage = SIPParser.parse(message);
        
        assertNotNull(sipMessage);
        assertTrue(sipMessage instanceof SIPRequest);
        
        SIPRequest request = (SIPRequest) sipMessage;
        assertEquals("INVITE", request.getMethod());
        assertEquals("sip:bob@biloxi.com", request.getRequestUri());
        assertEquals("SIP/2.0", request.getVersion());
        assertEquals("a84b4c76e66710@pc33.atlanta.com", request.getCallId());
        assertEquals("314159 INVITE", request.getCSeq());
        assertEquals("Alice <sip:alice@atlanta.com>;tag=1928301774", request.getFrom());
        assertEquals("Bob <sip:bob@biloxi.com>", request.getTo());
    }
    
    @Test
    void testParseOkResponse() throws Exception {
        String message = """
            SIP/2.0 200 OK\r
            Via: SIP/2.0/UDP pc33.atlanta.com;branch=z9hG4bK776asdhds;received=192.0.2.1\r
            To: Bob <sip:bob@biloxi.com>;tag=a6c85cf\r
            From: Alice <sip:alice@atlanta.com>;tag=1928301774\r
            Call-ID: a84b4c76e66710@pc33.atlanta.com\r
            CSeq: 314159 INVITE\r
            Contact: <sip:bob@192.0.2.4>\r
            Content-Type: application/sdp\r
            Content-Length: 0\r
            \r
            """;
        
        SIPMessage sipMessage = SIPParser.parse(message);
        
        assertNotNull(sipMessage);
        assertTrue(sipMessage instanceof SIPResponse);
        
        SIPResponse response = (SIPResponse) sipMessage;
        assertEquals(200, response.getStatusCode());
        assertEquals("OK", response.getReasonPhrase());
        assertEquals("SIP/2.0", response.getVersion());
        assertTrue(response.isSuccess());
        assertFalse(response.isProvisional());
        assertFalse(response.isError());
    }
    
    @Test
    void testParseRegisterRequest() throws Exception {
        String message = """
            REGISTER sip:registrar.biloxi.com SIP/2.0\r
            Via: SIP/2.0/UDP bobspc.biloxi.com:5060;branch=z9hG4bKnashds7\r
            Max-Forwards: 70\r
            To: Bob <sip:bob@biloxi.com>\r
            From: Bob <sip:bob@biloxi.com>;tag=456248\r
            Call-ID: 843817637684230@998sdasdh09\r
            CSeq: 1826 REGISTER\r
            Contact: <sip:bob@192.0.2.4>\r
            Expires: 7200\r
            Content-Length: 0\r
            \r
            """;
        
        SIPMessage sipMessage = SIPParser.parse(message);
        
        assertNotNull(sipMessage);
        assertTrue(sipMessage instanceof SIPRequest);
        
        SIPRequest request = (SIPRequest) sipMessage;
        assertEquals("REGISTER", request.getMethod());
        assertEquals("sip:registrar.biloxi.com", request.getRequestUri());
        assertEquals("7200", request.getHeader("Expires"));
    }
    
    @Test
    void testParseProvisionalResponse() throws Exception {
        String message = """
            SIP/2.0 180 Ringing\r
            Via: SIP/2.0/UDP pc33.atlanta.com;branch=z9hG4bK776asdhds\r
            To: Bob <sip:bob@biloxi.com>;tag=a6c85cf\r
            From: Alice <sip:alice@atlanta.com>;tag=1928301774\r
            Call-ID: a84b4c76e66710@pc33.atlanta.com\r
            CSeq: 314159 INVITE\r
            Contact: <sip:bob@192.0.2.4>\r
            Content-Length: 0\r
            \r
            """;
        
        SIPMessage sipMessage = SIPParser.parse(message);
        
        assertNotNull(sipMessage);
        assertTrue(sipMessage instanceof SIPResponse);
        
        SIPResponse response = (SIPResponse) sipMessage;
        assertEquals(180, response.getStatusCode());
        assertEquals("Ringing", response.getReasonPhrase());
        assertTrue(response.isProvisional());
        assertFalse(response.isSuccess());
    }
    
    @Test
    void testParseErrorResponse() throws Exception {
        String message = """
            SIP/2.0 404 Not Found\r
            Via: SIP/2.0/UDP pc33.atlanta.com;branch=z9hG4bK776asdhds\r
            To: Bob <sip:bob@biloxi.com>\r
            From: Alice <sip:alice@atlanta.com>;tag=1928301774\r
            Call-ID: a84b4c76e66710@pc33.atlanta.com\r
            CSeq: 314159 INVITE\r
            Content-Length: 0\r
            \r
            """;
        
        SIPMessage sipMessage = SIPParser.parse(message);
        
        assertNotNull(sipMessage);
        assertTrue(sipMessage instanceof SIPResponse);
        
        SIPResponse response = (SIPResponse) sipMessage;
        assertEquals(404, response.getStatusCode());
        assertTrue(response.isError());
    }
    
    @Test
    void testParseWithBody() throws Exception {
        String sdpBody = """
            v=0\r
            o=- 0 0 IN IP4 127.0.0.1\r
            s=SIP Call\r
            c=IN IP4 127.0.0.1\r
            t=0 0\r
            m=audio 5004 RTP/AVP 0\r
            a=rtpmap:0 PCMU/8000""";
        
        String message = """
            INVITE sip:bob@biloxi.com SIP/2.0\r
            Via: SIP/2.0/UDP pc33.atlanta.com;branch=z9hG4bK776asdhds\r
            To: Bob <sip:bob@biloxi.com>\r
            From: Alice <sip:alice@atlanta.com>;tag=1928301774\r
            Call-ID: a84b4c76e66710@pc33.atlanta.com\r
            CSeq: 314159 INVITE\r
            Content-Type: application/sdp\r
            Content-Length: """ + sdpBody.length() + "\r\n\r\n" + sdpBody;
        
        SIPMessage sipMessage = SIPParser.parse(message);
        
        assertNotNull(sipMessage);
        assertTrue(sipMessage instanceof SIPRequest);
        
        SIPRequest request = (SIPRequest) sipMessage;
        assertNotNull(request.getBody());
        assertTrue(request.getBody().length > 0);
    }
}
