package com.sip;

import com.sip.core.SIPRequest;
import com.sip.core.SIPResponse;
import com.sip.util.SipRequestBuilder;
import com.sip.util.SipResponseBuilder;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * SIP 请求/响应构建器测试
 */
public class SipBuilderTest {
    
    @Test
    void testBuildInviteRequest() {
        SIPRequest request = SipRequestBuilder.invite("sip:bob@biloxi.com")
            .from("sip:alice@atlanta.com")
            .to("sip:bob@biloxi.com")
            .via("192.168.1.1", 5060)
            .contact("sip:alice@192.168.1.1:5060")
            .build();
        
        assertEquals("INVITE", request.getMethod());
        assertEquals("sip:bob@biloxi.com", request.getRequestUri());
        assertNotNull(request.getCallId());
        assertNotNull(request.getCSeq());
        assertTrue(request.getCSeq().contains("INVITE"));
        assertNotNull(request.getVia());
        assertTrue(request.getVia().contains("192.168.1.1"));
    }
    
    @Test
    void testBuildRegisterRequest() {
        SIPRequest request = SipRequestBuilder.register("sip:registrar.example.com")
            .from("sip:user@example.com")
            .to("sip:user@example.com")
            .expires(3600)
            .via("192.168.1.1", 5060)
            .build();
        
        assertEquals("REGISTER", request.getMethod());
        assertEquals("sip:registrar.example.com", request.getRequestUri());
        assertEquals("3600", request.getHeader("Expires"));
    }
    
    @Test
    void testBuildRequestWithSdpBody() {
        byte[] sdp = "v=0\r\no=- 0 0 IN IP4 127.0.0.1\r\n".getBytes();
        
        SIPRequest request = SipRequestBuilder.invite("sip:bob@biloxi.com")
            .from("sip:alice@atlanta.com")
            .to("sip:bob@biloxi.com")
            .via("192.168.1.1", 5060)
            .sdp(sdp)
            .build();
        
        assertNotNull(request.getBody());
        assertEquals("application/sdp", request.getHeader("Content-Type"));
        assertEquals(String.valueOf(sdp.length), request.getHeader("Content-Length"));
    }
    
    @Test
    void testBuildOkResponse() {
        // 首先创建一个请求
        SIPRequest request = SipRequestBuilder.invite("sip:bob@biloxi.com")
            .from("sip:alice@atlanta.com")
            .to("sip:bob@biloxi.com")
            .via("192.168.1.1", 5060)
            .callId("test-call-id@host")
            .cseq(100)
            .build();
        
        // 从请求构建响应
        SIPResponse response = SipResponseBuilder.from(request)
            .ok()
            .contact("<sip:bob@192.168.1.2:5060>")
            .build();
        
        assertEquals(200, response.getStatusCode());
        assertEquals("OK", response.getReasonPhrase());
        assertEquals(request.getCallId(), response.getCallId());
        assertEquals(request.getCSeq(), response.getCSeq());
        assertNotNull(response.getVia());
        assertTrue(response.isSuccess());
    }
    
    @Test
    void testBuildRingingResponse() {
        SIPRequest request = SipRequestBuilder.invite("sip:bob@biloxi.com")
            .from("sip:alice@atlanta.com")
            .to("sip:bob@biloxi.com")
            .via("192.168.1.1", 5060)
            .build();
        
        SIPResponse response = SipResponseBuilder.from(request)
            .ringing()
            .build();
        
        assertEquals(180, response.getStatusCode());
        assertEquals("Ringing", response.getReasonPhrase());
        assertTrue(response.isProvisional());
    }
    
    @Test
    void testBuildErrorResponse() {
        SIPRequest request = SipRequestBuilder.invite("sip:bob@biloxi.com")
            .from("sip:alice@atlanta.com")
            .to("sip:bob@biloxi.com")
            .via("192.168.1.1", 5060)
            .build();
        
        SIPResponse response = SipResponseBuilder.from(request)
            .notFound()
            .build();
        
        assertEquals(404, response.getStatusCode());
        assertEquals("Not Found", response.getReasonPhrase());
        assertTrue(response.isError());
    }
    
    @Test
    void testBuildMessageRequest() {
        String text = "Hello, World!";
        
        SIPRequest request = SipRequestBuilder.message("sip:bob@biloxi.com")
            .from("sip:alice@atlanta.com")
            .to("sip:bob@biloxi.com")
            .via("192.168.1.1", 5060)
            .textBody(text)
            .build();
        
        assertEquals("MESSAGE", request.getMethod());
        assertEquals("text/plain", request.getHeader("Content-Type"));
        assertArrayEquals(text.getBytes(), request.getBody());
    }
    
    @Test
    void testBuildOptionsRequest() {
        SIPRequest request = SipRequestBuilder.options("sip:server.example.com")
            .from("sip:user@example.com")
            .to("sip:server.example.com")
            .via("192.168.1.1", 5060)
            .build();
        
        assertEquals("OPTIONS", request.getMethod());
    }
    
    @Test
    void testBuildSubscribeRequest() {
        SIPRequest request = SipRequestBuilder.subscribe("sip:presentity@example.com")
            .from("sip:watcher@example.com")
            .to("sip:presentity@example.com")
            .via("192.168.1.1", 5060)
            .header("Event", "presence")
            .expires(3600)
            .build();
        
        assertEquals("SUBSCRIBE", request.getMethod());
        assertEquals("presence", request.getHeader("Event"));
        assertEquals("3600", request.getHeader("Expires"));
    }
}
