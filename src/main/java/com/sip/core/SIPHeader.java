package com.sip.core;

import java.util.HashMap;
import java.util.Map;

/**
 * SIP 头信息解析工具类
 */
public class SIPHeader {
    
    /**
     * 解析 Contact 头
     */
    public static ContactInfo parseContact(String contactHeader) {
        if (contactHeader == null || contactHeader.trim().isEmpty()) {
            return null;
        }
        
        ContactInfo info = new ContactInfo();
        String[] parts = contactHeader.split(";");
        
        // 解析 URI
        String uri = parts[0].trim();
        if (uri.startsWith("<") && uri.endsWith(">")) {
            uri = uri.substring(1, uri.length() - 1);
        }
        info.setUri(uri);
        
        // 解析参数
        Map<String, String> params = new HashMap<>();
        for (int i = 1; i < parts.length; i++) {
            String param = parts[i].trim();
            int eqIndex = param.indexOf('=');
            if (eqIndex > 0) {
                String key = param.substring(0, eqIndex).trim();
                String value = param.substring(eqIndex + 1).trim();
                params.put(key, value);
            }
        }
        info.setParams(params);
        
        return info;
    }
    
    /**
     * 解析 Via 头
     */
    public static ViaInfo parseVia(String viaHeader) {
        if (viaHeader == null || viaHeader.trim().isEmpty()) {
            return null;
        }
        
        ViaInfo info = new ViaInfo();
        String[] parts = viaHeader.split(";");
        
        // 解析协议版本和传输
        String firstPart = parts[0].trim();
        String[] protocolParts = firstPart.split("/");
        if (protocolParts.length >= 2) {
            info.setProtocol(protocolParts[0]);
            info.setVersion(protocolParts[1]);
            if (protocolParts.length >= 3) {
                info.setTransport(protocolParts[2]);
            }
        }
        
        // 解析地址
        if (protocolParts.length > 0) {
            String addrPart = protocolParts[protocolParts.length - 1];
            int colonIndex = addrPart.indexOf(':');
            if (colonIndex > 0) {
                info.setHost(addrPart.substring(0, colonIndex).trim());
                try {
                    info.setPort(Integer.parseInt(addrPart.substring(colonIndex + 1).trim()));
                } catch (NumberFormatException e) {
                    // 忽略
                }
            } else {
                info.setHost(addrPart.trim());
            }
        }
        
        // 解析参数
        Map<String, String> params = new HashMap<>();
        for (int i = 1; i < parts.length; i++) {
            String param = parts[i].trim();
            int eqIndex = param.indexOf('=');
            if (eqIndex > 0) {
                String key = param.substring(0, eqIndex).trim();
                String value = param.substring(eqIndex + 1).trim();
                params.put(key, value);
            }
        }
        info.setParams(params);
        
        return info;
    }
    
    /**
     * Contact 信息
     */
    public static class ContactInfo {
        private String uri;
        private Map<String, String> params = new HashMap<>();
        
        public String getUri() {
            return uri;
        }
        
        public void setUri(String uri) {
            this.uri = uri;
        }
        
        public Map<String, String> getParams() {
            return params;
        }
        
        public void setParams(Map<String, String> params) {
            this.params = params;
        }
        
        public String getParam(String key) {
            return params.get(key);
        }
    }
    
    /**
     * Via 信息
     */
    public static class ViaInfo {
        private String protocol = "SIP";
        private String version = "2.0";
        private String transport = "UDP";
        private String host;
        private int port = 5060;
        private Map<String, String> params = new HashMap<>();
        
        public String getProtocol() {
            return protocol;
        }
        
        public void setProtocol(String protocol) {
            this.protocol = protocol;
        }
        
        public String getVersion() {
            return version;
        }
        
        public void setVersion(String version) {
            this.version = version;
        }
        
        public String getTransport() {
            return transport;
        }
        
        public void setTransport(String transport) {
            this.transport = transport;
        }
        
        public String getHost() {
            return host;
        }
        
        public void setHost(String host) {
            this.host = host;
        }
        
        public int getPort() {
            return port;
        }
        
        public void setPort(int port) {
            this.port = port;
        }
        
        public Map<String, String> getParams() {
            return params;
        }
        
        public void setParams(Map<String, String> params) {
            this.params = params;
        }
        
        public String getParam(String key) {
            return params.get(key);
        }
    }
}

