package com.sip;

import com.sip.util.SipUri;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * SIP URI 测试
 */
public class SipUriTest {
    
    @Test
    void testParseSimpleUri() {
        SipUri uri = SipUri.parse("sip:user@example.com");
        
        assertEquals("sip", uri.getScheme());
        assertEquals("user", uri.getUser());
        assertEquals("example.com", uri.getHost());
        assertEquals(5060, uri.getPort());
        assertFalse(uri.hasPort());
    }
    
    @Test
    void testParseUriWithPort() {
        SipUri uri = SipUri.parse("sip:user@example.com:5080");
        
        assertEquals("user", uri.getUser());
        assertEquals("example.com", uri.getHost());
        assertEquals(5080, uri.getPort());
        assertTrue(uri.hasPort());
    }
    
    @Test
    void testParseUriWithParameters() {
        SipUri uri = SipUri.parse("sip:user@example.com;transport=tcp;lr");
        
        assertEquals("user", uri.getUser());
        assertEquals("example.com", uri.getHost());
        assertEquals("tcp", uri.getParameter("transport"));
        assertEquals("TCP", uri.getTransport());
        assertEquals("", uri.getParameter("lr"));
    }
    
    @Test
    void testParseSecureUri() {
        SipUri uri = SipUri.parse("sips:user@example.com");
        
        assertEquals("sips", uri.getScheme());
        assertTrue(uri.isSecure());
    }
    
    @Test
    void testParseUriWithBrackets() {
        SipUri uri = SipUri.parse("<sip:user@example.com>");
        
        assertEquals("sip", uri.getScheme());
        assertEquals("user", uri.getUser());
        assertEquals("example.com", uri.getHost());
    }
    
    @Test
    void testParseUriWithoutUser() {
        SipUri uri = SipUri.parse("sip:example.com:5060");
        
        assertNull(uri.getUser());
        assertEquals("example.com", uri.getHost());
        assertEquals(5060, uri.getPort());
    }
    
    @Test
    void testBuildUri() {
        String uri = SipUri.builder()
            .sip()
            .user("alice")
            .host("atlanta.com")
            .port(5060)
            .transport("tcp")
            .build();
        
        assertEquals("sip:alice@atlanta.com:5060;transport=tcp", uri);
    }
    
    @Test
    void testBuildSecureUri() {
        String uri = SipUri.builder()
            .sips()
            .user("bob")
            .host("biloxi.com")
            .build();
        
        assertEquals("sips:bob@biloxi.com", uri);
    }
    
    @Test
    void testToContactString() {
        SipUri uri = SipUri.parse("sip:user@example.com");
        assertEquals("<sip:user@example.com>", uri.toContactString());
    }
    
    @Test
    void testUriEquality() {
        SipUri uri1 = SipUri.parse("sip:user@example.com:5060");
        SipUri uri2 = SipUri.parse("sip:user@example.com:5060");
        SipUri uri3 = SipUri.parse("sip:other@example.com:5060");
        
        assertEquals(uri1, uri2);
        assertNotEquals(uri1, uri3);
    }
}
