package com.sip.core;

/**
 * SIP 请求消息
 */
public class SIPRequest extends SIPMessage {
    private String method;
    private String requestUri;
    
    public SIPRequest() {
    }
    
    public SIPRequest(String method, String requestUri) {
        this.method = method;
        this.requestUri = requestUri;
    }
    
    public String getMethod() {
        return method;
    }
    
    public void setMethod(String method) {
        this.method = method;
    }
    
    public String getRequestUri() {
        return requestUri;
    }
    
    public void setRequestUri(String requestUri) {
        this.requestUri = requestUri;
    }
    
    @Override
    public String getStartLine() {
        return method + " " + requestUri + " " + version;
    }
    
    public String getCallId() {
        return getHeader("Call-ID");
    }
    
    public String getFrom() {
        return getHeader("From");
    }
    
    public String getTo() {
        return getHeader("To");
    }
    
    public String getVia() {
        return getHeader("Via");
    }
    
    public String getContact() {
        return getHeader("Contact");
    }
    
    public String getCSeq() {
        return getHeader("CSeq");
    }
}

