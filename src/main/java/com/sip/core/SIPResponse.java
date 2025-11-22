package com.sip.core;

/**
 * SIP 响应消息
 */
public class SIPResponse extends SIPMessage {
    private int statusCode;
    private String reasonPhrase;
    
    public SIPResponse() {
    }
    
    public SIPResponse(int statusCode, String reasonPhrase) {
        this.statusCode = statusCode;
        this.reasonPhrase = reasonPhrase;
    }
    
    public int getStatusCode() {
        return statusCode;
    }
    
    public void setStatusCode(int statusCode) {
        this.statusCode = statusCode;
    }
    
    public String getReasonPhrase() {
        return reasonPhrase;
    }
    
    public void setReasonPhrase(String reasonPhrase) {
        this.reasonPhrase = reasonPhrase;
    }
    
    @Override
    public String getStartLine() {
        return version + " " + statusCode + " " + reasonPhrase;
    }
    
    public boolean isSuccess() {
        return statusCode >= 200 && statusCode < 300;
    }
    
    public boolean isProvisional() {
        return statusCode >= 100 && statusCode < 200;
    }
    
    public boolean isError() {
        return statusCode >= 300;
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

