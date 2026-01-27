package com.sip.util;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * SIP URI 工具类
 * <p>
 * 用于解析和构建 SIP URI
 * </p>
 * 
 * <pre>
 * 使用示例:
 * {@code
 * // 解析 URI
 * SipUri uri = SipUri.parse("sip:user@example.com:5060;transport=tcp");
 * String host = uri.getHost();     // "example.com"
 * int port = uri.getPort();        // 5060
 * String transport = uri.getParameter("transport"); // "tcp"
 * 
 * // 构建 URI
 * String uri = SipUri.builder()
 *     .scheme("sip")
 *     .user("user")
 *     .host("example.com")
 *     .port(5060)
 *     .parameter("transport", "tcp")
 *     .build();
 * // 结果: sip:user@example.com:5060;transport=tcp
 * }
 * </pre>
 */
public class SipUri {
    
    private String scheme = "sip";
    private String user;
    private String password;
    private String host;
    private int port = -1;
    private final Map<String, String> parameters = new LinkedHashMap<>();
    private final Map<String, String> headers = new LinkedHashMap<>();
    
    private SipUri() {
    }
    
    /**
     * 解析 SIP URI
     */
    public static SipUri parse(String uri) {
        SipUri sipUri = new SipUri();
        
        if (uri == null || uri.isEmpty()) {
            return sipUri;
        }
        
        String work = uri.trim();
        
        // 移除尖括号
        if (work.startsWith("<") && work.endsWith(">")) {
            work = work.substring(1, work.length() - 1);
        }
        
        // 解析 scheme
        int colonIndex = work.indexOf(':');
        if (colonIndex > 0) {
            sipUri.scheme = work.substring(0, colonIndex).toLowerCase();
            work = work.substring(colonIndex + 1);
        }
        
        // 解析 headers (在 ? 之后)
        int headerIndex = work.indexOf('?');
        if (headerIndex >= 0) {
            String headerPart = work.substring(headerIndex + 1);
            work = work.substring(0, headerIndex);
            
            String[] headerPairs = headerPart.split("&");
            for (String pair : headerPairs) {
                int eqIndex = pair.indexOf('=');
                if (eqIndex > 0) {
                    String key = pair.substring(0, eqIndex);
                    String value = pair.substring(eqIndex + 1);
                    sipUri.headers.put(key, value);
                }
            }
        }
        
        // 解析 parameters (在 ; 之后)
        int paramIndex = work.indexOf(';');
        if (paramIndex >= 0) {
            String paramPart = work.substring(paramIndex + 1);
            work = work.substring(0, paramIndex);
            
            String[] params = paramPart.split(";");
            for (String param : params) {
                int eqIndex = param.indexOf('=');
                if (eqIndex > 0) {
                    String key = param.substring(0, eqIndex);
                    String value = param.substring(eqIndex + 1);
                    sipUri.parameters.put(key, value);
                } else {
                    sipUri.parameters.put(param, "");
                }
            }
        }
        
        // 解析 user@host:port
        int atIndex = work.indexOf('@');
        if (atIndex >= 0) {
            String userPart = work.substring(0, atIndex);
            work = work.substring(atIndex + 1);
            
            int pwdIndex = userPart.indexOf(':');
            if (pwdIndex > 0) {
                sipUri.user = userPart.substring(0, pwdIndex);
                sipUri.password = userPart.substring(pwdIndex + 1);
            } else {
                sipUri.user = userPart;
            }
        }
        
        // 解析 host:port
        int portIndex = work.lastIndexOf(':');
        if (portIndex > 0 && !work.contains("[")) { // IPv6 检查
            try {
                sipUri.port = Integer.parseInt(work.substring(portIndex + 1));
                sipUri.host = work.substring(0, portIndex);
            } catch (NumberFormatException e) {
                sipUri.host = work;
            }
        } else {
            sipUri.host = work;
        }
        
        return sipUri;
    }
    
    /**
     * 创建构建器
     */
    public static Builder builder() {
        return new Builder();
    }
    
    // ========== Getters ==========
    
    public String getScheme() {
        return scheme;
    }
    
    public String getUser() {
        return user;
    }
    
    public String getPassword() {
        return password;
    }
    
    public String getHost() {
        return host;
    }
    
    public int getPort() {
        return port > 0 ? port : 5060;
    }
    
    public boolean hasPort() {
        return port > 0;
    }
    
    public String getParameter(String name) {
        return parameters.get(name);
    }
    
    public Map<String, String> getParameters() {
        return new LinkedHashMap<>(parameters);
    }
    
    public String getHeader(String name) {
        return headers.get(name);
    }
    
    public Map<String, String> getHeaders() {
        return new LinkedHashMap<>(headers);
    }
    
    public String getTransport() {
        return parameters.getOrDefault("transport", "UDP").toUpperCase();
    }
    
    public boolean isSecure() {
        return "sips".equalsIgnoreCase(scheme);
    }
    
    /**
     * 转为字符串
     */
    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        
        sb.append(scheme).append(":");
        
        if (user != null) {
            sb.append(user);
            if (password != null) {
                sb.append(":").append(password);
            }
            sb.append("@");
        }
        
        sb.append(host);
        
        if (port > 0) {
            sb.append(":").append(port);
        }
        
        for (Map.Entry<String, String> entry : parameters.entrySet()) {
            sb.append(";").append(entry.getKey());
            if (entry.getValue() != null && !entry.getValue().isEmpty()) {
                sb.append("=").append(entry.getValue());
            }
        }
        
        boolean first = true;
        for (Map.Entry<String, String> entry : headers.entrySet()) {
            sb.append(first ? "?" : "&");
            sb.append(entry.getKey()).append("=").append(entry.getValue());
            first = false;
        }
        
        return sb.toString();
    }
    
    /**
     * 转为带尖括号的字符串
     */
    public String toContactString() {
        return "<" + toString() + ">";
    }
    
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        SipUri sipUri = (SipUri) o;
        return port == sipUri.port &&
               Objects.equals(scheme, sipUri.scheme) &&
               Objects.equals(user, sipUri.user) &&
               Objects.equals(host, sipUri.host);
    }
    
    @Override
    public int hashCode() {
        return Objects.hash(scheme, user, host, port);
    }
    
    /**
     * URI 构建器
     */
    public static class Builder {
        private final SipUri uri = new SipUri();
        
        public Builder scheme(String scheme) {
            uri.scheme = scheme;
            return this;
        }
        
        public Builder sip() {
            uri.scheme = "sip";
            return this;
        }
        
        public Builder sips() {
            uri.scheme = "sips";
            return this;
        }
        
        public Builder user(String user) {
            uri.user = user;
            return this;
        }
        
        public Builder password(String password) {
            uri.password = password;
            return this;
        }
        
        public Builder host(String host) {
            uri.host = host;
            return this;
        }
        
        public Builder port(int port) {
            uri.port = port;
            return this;
        }
        
        public Builder parameter(String name, String value) {
            uri.parameters.put(name, value);
            return this;
        }
        
        public Builder transport(String transport) {
            return parameter("transport", transport);
        }
        
        public Builder header(String name, String value) {
            uri.headers.put(name, value);
            return this;
        }
        
        public String build() {
            return uri.toString();
        }
        
        public SipUri buildUri() {
            return uri;
        }
    }
}
