package com.sip.core;

import java.util.*;

/**
 * SIP 消息基类
 */
public abstract class SIPMessage {
    protected String version = "SIP/2.0";
    protected Map<String, List<String>> headers = new LinkedHashMap<>();
    protected byte[] body;
    
    public String getVersion() {
        return version;
    }
    
    public void setVersion(String version) {
        this.version = version;
    }
    
    public void addHeader(String name, String value) {
        headers.computeIfAbsent(name.toLowerCase(), k -> new ArrayList<>()).add(value);
    }
    
    public void setHeader(String name, String value) {
        headers.put(name.toLowerCase(), new ArrayList<>(Collections.singletonList(value)));
    }
    
    public String getHeader(String name) {
        List<String> values = headers.get(name.toLowerCase());
        return values != null && !values.isEmpty() ? values.get(0) : null;
    }
    
    public List<String> getHeaders(String name) {
        return headers.getOrDefault(name.toLowerCase(), Collections.emptyList());
    }
    
    public Map<String, List<String>> getAllHeaders() {
        return Collections.unmodifiableMap(headers);
    }
    
    public void removeHeader(String name) {
        headers.remove(name.toLowerCase());
    }
    
    public byte[] getBody() {
        return body;
    }
    
    public void setBody(byte[] body) {
        this.body = body;
    }
    
    public abstract String getStartLine();
    
    public String toByteString() {
        StringBuilder sb = new StringBuilder();
        sb.append(getStartLine()).append("\r\n");
        
        for (Map.Entry<String, List<String>> entry : headers.entrySet()) {
            for (String value : entry.getValue()) {
                sb.append(entry.getKey()).append(": ").append(value).append("\r\n");
            }
        }
        
        sb.append("\r\n");
        
        if (body != null && body.length > 0) {
            sb.append(new String(body));
        }
        
        return sb.toString();
    }
}

