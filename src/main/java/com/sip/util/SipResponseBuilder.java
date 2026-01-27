package com.sip.util;

import com.sip.core.SIPRequest;
import com.sip.core.SIPResponse;

import java.util.List;
import java.util.Map;

/**
 * SIP 响应构建器
 * <p>
 * 用于快速构建 SIP 响应消息
 * </p>
 * 
 * <pre>
 * 使用示例:
 * {@code
 * // 创建 200 OK 响应
 * SIPResponse response = SipResponseBuilder.from(request)
 *     .ok()
 *     .contact("<sip:server@example.com>")
 *     .build();
 * 
 * // 创建 180 Ringing 响应
 * SIPResponse response = SipResponseBuilder.from(request)
 *     .ringing()
 *     .build();
 * 
 * // 创建自定义响应
 * SIPResponse response = SipResponseBuilder.from(request)
 *     .status(486, "Busy Here")
 *     .build();
 * }
 * </pre>
 */
public class SipResponseBuilder {
    
    private final SIPRequest request;
    private int statusCode;
    private String reasonPhrase;
    private String contact;
    private byte[] body;
    private String contentType;
    private final java.util.Map<String, String> additionalHeaders = new java.util.LinkedHashMap<>();
    
    private SipResponseBuilder(SIPRequest request) {
        this.request = request;
    }
    
    /**
     * 从请求创建响应构建器
     */
    public static SipResponseBuilder from(SIPRequest request) {
        return new SipResponseBuilder(request);
    }
    
    /**
     * 设置状态码和原因短语
     */
    public SipResponseBuilder status(int statusCode, String reasonPhrase) {
        this.statusCode = statusCode;
        this.reasonPhrase = reasonPhrase;
        return this;
    }
    
    // ========== 1xx Provisional ==========
    
    /**
     * 100 Trying
     */
    public SipResponseBuilder trying() {
        return status(100, "Trying");
    }
    
    /**
     * 180 Ringing
     */
    public SipResponseBuilder ringing() {
        return status(180, "Ringing");
    }
    
    /**
     * 181 Call Is Being Forwarded
     */
    public SipResponseBuilder callIsBeingForwarded() {
        return status(181, "Call Is Being Forwarded");
    }
    
    /**
     * 182 Queued
     */
    public SipResponseBuilder queued() {
        return status(182, "Queued");
    }
    
    /**
     * 183 Session Progress
     */
    public SipResponseBuilder sessionProgress() {
        return status(183, "Session Progress");
    }
    
    // ========== 2xx Success ==========
    
    /**
     * 200 OK
     */
    public SipResponseBuilder ok() {
        return status(200, "OK");
    }
    
    /**
     * 202 Accepted
     */
    public SipResponseBuilder accepted() {
        return status(202, "Accepted");
    }
    
    // ========== 3xx Redirection ==========
    
    /**
     * 300 Multiple Choices
     */
    public SipResponseBuilder multipleChoices() {
        return status(300, "Multiple Choices");
    }
    
    /**
     * 301 Moved Permanently
     */
    public SipResponseBuilder movedPermanently() {
        return status(301, "Moved Permanently");
    }
    
    /**
     * 302 Moved Temporarily
     */
    public SipResponseBuilder movedTemporarily() {
        return status(302, "Moved Temporarily");
    }
    
    // ========== 4xx Client Error ==========
    
    /**
     * 400 Bad Request
     */
    public SipResponseBuilder badRequest() {
        return status(400, "Bad Request");
    }
    
    /**
     * 401 Unauthorized
     */
    public SipResponseBuilder unauthorized() {
        return status(401, "Unauthorized");
    }
    
    /**
     * 403 Forbidden
     */
    public SipResponseBuilder forbidden() {
        return status(403, "Forbidden");
    }
    
    /**
     * 404 Not Found
     */
    public SipResponseBuilder notFound() {
        return status(404, "Not Found");
    }
    
    /**
     * 405 Method Not Allowed
     */
    public SipResponseBuilder methodNotAllowed() {
        return status(405, "Method Not Allowed");
    }
    
    /**
     * 406 Not Acceptable
     */
    public SipResponseBuilder notAcceptable() {
        return status(406, "Not Acceptable");
    }
    
    /**
     * 407 Proxy Authentication Required
     */
    public SipResponseBuilder proxyAuthenticationRequired() {
        return status(407, "Proxy Authentication Required");
    }
    
    /**
     * 408 Request Timeout
     */
    public SipResponseBuilder requestTimeout() {
        return status(408, "Request Timeout");
    }
    
    /**
     * 480 Temporarily Unavailable
     */
    public SipResponseBuilder temporarilyUnavailable() {
        return status(480, "Temporarily Unavailable");
    }
    
    /**
     * 481 Call/Transaction Does Not Exist
     */
    public SipResponseBuilder callDoesNotExist() {
        return status(481, "Call/Transaction Does Not Exist");
    }
    
    /**
     * 482 Loop Detected
     */
    public SipResponseBuilder loopDetected() {
        return status(482, "Loop Detected");
    }
    
    /**
     * 483 Too Many Hops
     */
    public SipResponseBuilder tooManyHops() {
        return status(483, "Too Many Hops");
    }
    
    /**
     * 486 Busy Here
     */
    public SipResponseBuilder busyHere() {
        return status(486, "Busy Here");
    }
    
    /**
     * 487 Request Terminated
     */
    public SipResponseBuilder requestTerminated() {
        return status(487, "Request Terminated");
    }
    
    /**
     * 488 Not Acceptable Here
     */
    public SipResponseBuilder notAcceptableHere() {
        return status(488, "Not Acceptable Here");
    }
    
    // ========== 5xx Server Error ==========
    
    /**
     * 500 Server Internal Error
     */
    public SipResponseBuilder serverInternalError() {
        return status(500, "Server Internal Error");
    }
    
    /**
     * 501 Not Implemented
     */
    public SipResponseBuilder notImplemented() {
        return status(501, "Not Implemented");
    }
    
    /**
     * 502 Bad Gateway
     */
    public SipResponseBuilder badGateway() {
        return status(502, "Bad Gateway");
    }
    
    /**
     * 503 Service Unavailable
     */
    public SipResponseBuilder serviceUnavailable() {
        return status(503, "Service Unavailable");
    }
    
    /**
     * 504 Server Time-out
     */
    public SipResponseBuilder serverTimeout() {
        return status(504, "Server Time-out");
    }
    
    // ========== 6xx Global Failure ==========
    
    /**
     * 600 Busy Everywhere
     */
    public SipResponseBuilder busyEverywhere() {
        return status(600, "Busy Everywhere");
    }
    
    /**
     * 603 Decline
     */
    public SipResponseBuilder decline() {
        return status(603, "Decline");
    }
    
    /**
     * 604 Does Not Exist Anywhere
     */
    public SipResponseBuilder doesNotExistAnywhere() {
        return status(604, "Does Not Exist Anywhere");
    }
    
    // ========== Headers ==========
    
    /**
     * 设置 Contact 头
     */
    public SipResponseBuilder contact(String contact) {
        this.contact = contact;
        return this;
    }
    
    /**
     * 添加头
     */
    public SipResponseBuilder header(String name, String value) {
        this.additionalHeaders.put(name, value);
        return this;
    }
    
    /**
     * 设置消息体
     */
    public SipResponseBuilder body(byte[] body, String contentType) {
        this.body = body;
        this.contentType = contentType;
        return this;
    }
    
    /**
     * 设置 SDP 消息体
     */
    public SipResponseBuilder sdp(byte[] sdpBody) {
        return body(sdpBody, "application/sdp");
    }
    
    /**
     * 构建响应
     */
    public SIPResponse build() {
        SIPResponse response = new SIPResponse(statusCode, reasonPhrase);
        
        // 从请求复制必要的头
        copyHeader("Via");
        copyHeader("From");
        copyHeader("To");
        copyHeader("Call-ID");
        copyHeader("CSeq");
        
        // Via
        List<String> vias = request.getHeaders("via");
        for (String via : vias) {
            response.addHeader("Via", via);
        }
        
        // From
        String from = request.getFrom();
        if (from != null) {
            response.setHeader("From", from);
        }
        
        // To
        String to = request.getTo();
        if (to != null) {
            // 如果是成功响应且 To 头没有 tag，添加一个
            if (statusCode >= 200 && statusCode < 300 && !to.contains("tag=")) {
                to = to + ";tag=" + java.util.UUID.randomUUID().toString().replace("-", "").substring(0, 8);
            }
            response.setHeader("To", to);
        }
        
        // Call-ID
        String callId = request.getCallId();
        if (callId != null) {
            response.setHeader("Call-ID", callId);
        }
        
        // CSeq
        String cseq = request.getCSeq();
        if (cseq != null) {
            response.setHeader("CSeq", cseq);
        }
        
        // Contact
        if (contact != null) {
            response.setHeader("Contact", contact);
        }
        
        // 添加额外的头
        for (Map.Entry<String, String> entry : additionalHeaders.entrySet()) {
            response.setHeader(entry.getKey(), entry.getValue());
        }
        
        // Body
        if (body != null && body.length > 0) {
            response.setBody(body);
            response.setHeader("Content-Type", contentType);
            response.setHeader("Content-Length", String.valueOf(body.length));
        } else {
            response.setHeader("Content-Length", "0");
        }
        
        return response;
    }
    
    private void copyHeader(String name) {
        String value = request.getHeader(name);
        if (value != null) {
            // 头值会在 build() 方法中设置
        }
    }
}
