package com.sip.parser;

import com.sip.core.SIPMessage;
import com.sip.core.SIPRequest;
import com.sip.core.SIPResponse;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * SIP 消息解析器
 */
public class SIPParser {
    
    private static final Pattern REQUEST_LINE_PATTERN = 
        Pattern.compile("^([A-Z]+)\\s+(\\S+)\\s+(SIP/\\d\\.\\d)$");
    private static final Pattern RESPONSE_LINE_PATTERN = 
        Pattern.compile("^(SIP/\\d\\.\\d)\\s+(\\d{3})\\s+(.+)$");
    private static final Pattern HEADER_PATTERN = 
        Pattern.compile("^([^:]+):\\s*(.+)$");
    
    /**
     * 解析 SIP 消息
     */
    public static SIPMessage parse(byte[] data) throws SIPParseException {
        return parse(new String(data, StandardCharsets.UTF_8));
    }
    
    /**
     * 解析 SIP 消息
     */
    public static SIPMessage parse(String message) throws SIPParseException {
        if (message == null || message.trim().isEmpty()) {
            throw new SIPParseException("Empty message");
        }
        
        String[] lines = message.split("\r\n");
        if (lines.length == 0) {
            throw new SIPParseException("Invalid message format");
        }
        
        String startLine = lines[0];
        SIPMessage sipMessage;
        
        // 判断是请求还是响应
        if (startLine.startsWith("SIP/")) {
            sipMessage = parseResponse(startLine, lines);
        } else {
            sipMessage = parseRequest(startLine, lines);
        }
        
        return sipMessage;
    }
    
    /**
     * 解析 SIP 请求
     */
    private static SIPRequest parseRequest(String startLine, String[] lines) throws SIPParseException {
        Matcher matcher = REQUEST_LINE_PATTERN.matcher(startLine);
        if (!matcher.matches()) {
            throw new SIPParseException("Invalid request line: " + startLine);
        }
        
        String method = matcher.group(1);
        String requestUri = matcher.group(2);
        String version = matcher.group(3);
        
        SIPRequest request = new SIPRequest();
        request.setMethod(method);
        request.setRequestUri(requestUri);
        request.setVersion(version);
        
        parseHeaders(request, lines);
        
        return request;
    }
    
    /**
     * 解析 SIP 响应
     */
    private static SIPResponse parseResponse(String startLine, String[] lines) throws SIPParseException {
        Matcher matcher = RESPONSE_LINE_PATTERN.matcher(startLine);
        if (!matcher.matches()) {
            throw new SIPParseException("Invalid response line: " + startLine);
        }
        
        String version = matcher.group(1);
        int statusCode = Integer.parseInt(matcher.group(2));
        String reasonPhrase = matcher.group(3);
        
        SIPResponse response = new SIPResponse();
        response.setVersion(version);
        response.setStatusCode(statusCode);
        response.setReasonPhrase(reasonPhrase);
        
        parseHeaders(response, lines);
        
        return response;
    }
    
    /**
     * 解析消息头
     */
    private static void parseHeaders(SIPMessage message, String[] lines) throws SIPParseException {
        int i = 1;
        StringBuilder currentHeader = null;
        String currentHeaderName = null;
        
        while (i < lines.length) {
            String line = lines[i];
            
            // 空行表示头部结束
            if (line.trim().isEmpty()) {
                if (currentHeader != null && currentHeaderName != null) {
                    message.addHeader(currentHeaderName, currentHeader.toString().trim());
                }
                break;
            }
            
            // 检查是否是续行（以空格或制表符开头）
            if ((line.startsWith(" ") || line.startsWith("\t")) && currentHeader != null) {
                currentHeader.append(" ").append(line.trim());
            } else {
                // 保存之前的头
                if (currentHeader != null && currentHeaderName != null) {
                    message.addHeader(currentHeaderName, currentHeader.toString().trim());
                }
                
                // 解析新的头
                Matcher headerMatcher = HEADER_PATTERN.matcher(line);
                if (headerMatcher.matches()) {
                    currentHeaderName = headerMatcher.group(1).trim();
                    currentHeader = new StringBuilder(headerMatcher.group(2).trim());
                } else {
                    throw new SIPParseException("Invalid header line: " + line);
                }
            }
            
            i++;
        }
        
        // 处理消息体
        if (i < lines.length - 1) {
            StringBuilder body = new StringBuilder();
            for (int j = i + 1; j < lines.length; j++) {
                if (j > i + 1) {
                    body.append("\r\n");
                }
                body.append(lines[j]);
            }
            if (body.length() > 0) {
                message.setBody(body.toString().getBytes(StandardCharsets.UTF_8));
            }
        }
    }
    
    /**
     * SIP 解析异常
     */
    public static class SIPParseException extends Exception {
        public SIPParseException(String message) {
            super(message);
        }
        
        public SIPParseException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}

