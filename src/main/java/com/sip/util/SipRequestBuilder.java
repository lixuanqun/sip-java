package com.sip.util;

import com.sip.core.SIPRequest;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * SIP 请求构建器
 * <p>
 * 用于快速构建 SIP 请求消息
 * </p>
 * 
 * <pre>
 * 使用示例:
 * {@code
 * // 创建 INVITE 请求
 * SIPRequest request = SipRequestBuilder.invite("sip:callee@example.com")
 *     .from("sip:caller@example.com")
 *     .to("sip:callee@example.com")
 *     .via("192.168.1.1", 5060)
 *     .contact("sip:caller@192.168.1.1:5060")
 *     .sdp(sdpBody)
 *     .build();
 * 
 * // 创建 REGISTER 请求
 * SIPRequest request = SipRequestBuilder.register("sip:registrar.example.com")
 *     .from("sip:user@example.com")
 *     .to("sip:user@example.com")
 *     .expires(3600)
 *     .build();
 * }
 * </pre>
 */
public class SipRequestBuilder {
    
    private String method;
    private String requestUri;
    private String from;
    private String fromTag;
    private String to;
    private String toTag;
    private String callId;
    private int cseq = -1;
    private String viaHost;
    private int viaPort = 5060;
    private String viaTransport = "UDP";
    private String viaBranch;
    private String contact;
    private int maxForwards = 70;
    private int expires = -1;
    private String userAgent = "SIP-Netty-SpringBoot/1.0";
    private byte[] body;
    private String contentType;
    private final Map<String, String> additionalHeaders = new LinkedHashMap<>();
    
    private SipRequestBuilder(String method, String requestUri) {
        this.method = method;
        this.requestUri = requestUri;
    }
    
    // ========== Factory Methods ==========
    
    /**
     * 创建 INVITE 请求
     */
    public static SipRequestBuilder invite(String requestUri) {
        return new SipRequestBuilder("INVITE", requestUri);
    }
    
    /**
     * 创建 REGISTER 请求
     */
    public static SipRequestBuilder register(String requestUri) {
        return new SipRequestBuilder("REGISTER", requestUri);
    }
    
    /**
     * 创建 BYE 请求
     */
    public static SipRequestBuilder bye(String requestUri) {
        return new SipRequestBuilder("BYE", requestUri);
    }
    
    /**
     * 创建 ACK 请求
     */
    public static SipRequestBuilder ack(String requestUri) {
        return new SipRequestBuilder("ACK", requestUri);
    }
    
    /**
     * 创建 CANCEL 请求
     */
    public static SipRequestBuilder cancel(String requestUri) {
        return new SipRequestBuilder("CANCEL", requestUri);
    }
    
    /**
     * 创建 OPTIONS 请求
     */
    public static SipRequestBuilder options(String requestUri) {
        return new SipRequestBuilder("OPTIONS", requestUri);
    }
    
    /**
     * 创建 MESSAGE 请求
     */
    public static SipRequestBuilder message(String requestUri) {
        return new SipRequestBuilder("MESSAGE", requestUri);
    }
    
    /**
     * 创建 SUBSCRIBE 请求
     */
    public static SipRequestBuilder subscribe(String requestUri) {
        return new SipRequestBuilder("SUBSCRIBE", requestUri);
    }
    
    /**
     * 创建 NOTIFY 请求
     */
    public static SipRequestBuilder notify(String requestUri) {
        return new SipRequestBuilder("NOTIFY", requestUri);
    }
    
    /**
     * 创建 INFO 请求
     */
    public static SipRequestBuilder info(String requestUri) {
        return new SipRequestBuilder("INFO", requestUri);
    }
    
    /**
     * 创建 REFER 请求
     */
    public static SipRequestBuilder refer(String requestUri) {
        return new SipRequestBuilder("REFER", requestUri);
    }
    
    /**
     * 创建 UPDATE 请求
     */
    public static SipRequestBuilder update(String requestUri) {
        return new SipRequestBuilder("UPDATE", requestUri);
    }
    
    /**
     * 创建 PRACK 请求
     */
    public static SipRequestBuilder prack(String requestUri) {
        return new SipRequestBuilder("PRACK", requestUri);
    }
    
    /**
     * 创建自定义方法请求
     */
    public static SipRequestBuilder method(String method, String requestUri) {
        return new SipRequestBuilder(method, requestUri);
    }
    
    // ========== Headers ==========
    
    /**
     * 设置 From 头
     */
    public SipRequestBuilder from(String from) {
        this.from = from;
        return this;
    }
    
    /**
     * 设置 From tag
     */
    public SipRequestBuilder fromTag(String tag) {
        this.fromTag = tag;
        return this;
    }
    
    /**
     * 设置 To 头
     */
    public SipRequestBuilder to(String to) {
        this.to = to;
        return this;
    }
    
    /**
     * 设置 To tag
     */
    public SipRequestBuilder toTag(String tag) {
        this.toTag = tag;
        return this;
    }
    
    /**
     * 设置 Call-ID
     */
    public SipRequestBuilder callId(String callId) {
        this.callId = callId;
        return this;
    }
    
    /**
     * 设置 CSeq
     */
    public SipRequestBuilder cseq(int cseq) {
        this.cseq = cseq;
        return this;
    }
    
    /**
     * 设置 Via
     */
    public SipRequestBuilder via(String host, int port) {
        this.viaHost = host;
        this.viaPort = port;
        return this;
    }
    
    /**
     * 设置 Via 传输协议
     */
    public SipRequestBuilder viaTransport(String transport) {
        this.viaTransport = transport;
        return this;
    }
    
    /**
     * 设置 Via branch
     */
    public SipRequestBuilder viaBranch(String branch) {
        this.viaBranch = branch;
        return this;
    }
    
    /**
     * 设置 Contact
     */
    public SipRequestBuilder contact(String contact) {
        this.contact = contact;
        return this;
    }
    
    /**
     * 设置 Max-Forwards
     */
    public SipRequestBuilder maxForwards(int maxForwards) {
        this.maxForwards = maxForwards;
        return this;
    }
    
    /**
     * 设置 Expires
     */
    public SipRequestBuilder expires(int expires) {
        this.expires = expires;
        return this;
    }
    
    /**
     * 设置 User-Agent
     */
    public SipRequestBuilder userAgent(String userAgent) {
        this.userAgent = userAgent;
        return this;
    }
    
    /**
     * 添加自定义头
     */
    public SipRequestBuilder header(String name, String value) {
        this.additionalHeaders.put(name, value);
        return this;
    }
    
    /**
     * 设置消息体
     */
    public SipRequestBuilder body(byte[] body, String contentType) {
        this.body = body;
        this.contentType = contentType;
        return this;
    }
    
    /**
     * 设置 SDP 消息体
     */
    public SipRequestBuilder sdp(byte[] sdpBody) {
        return body(sdpBody, "application/sdp");
    }
    
    /**
     * 设置文本消息体
     */
    public SipRequestBuilder textBody(String text) {
        return body(text.getBytes(java.nio.charset.StandardCharsets.UTF_8), "text/plain");
    }
    
    /**
     * 构建请求
     */
    public SIPRequest build() {
        SIPRequest request = new SIPRequest(method, requestUri);
        
        // Call-ID
        if (callId == null) {
            callId = generateCallId();
        }
        request.setHeader("Call-ID", callId);
        
        // From
        if (from != null) {
            String fromHeader = formatUri(from);
            if (fromTag == null) {
                fromTag = generateTag();
            }
            fromHeader += ";tag=" + fromTag;
            request.setHeader("From", fromHeader);
        }
        
        // To
        if (to != null) {
            String toHeader = formatUri(to);
            if (toTag != null) {
                toHeader += ";tag=" + toTag;
            }
            request.setHeader("To", toHeader);
        }
        
        // CSeq
        if (cseq < 0) {
            cseq = new Random().nextInt(10000) + 1;
        }
        request.setHeader("CSeq", cseq + " " + method);
        
        // Via
        if (viaHost != null) {
            if (viaBranch == null) {
                viaBranch = generateBranch();
            }
            String via = "SIP/2.0/" + viaTransport + " " + viaHost + ":" + viaPort + ";branch=" + viaBranch + ";rport";
            request.setHeader("Via", via);
        }
        
        // Contact
        if (contact != null) {
            request.setHeader("Contact", formatUri(contact));
        }
        
        // Max-Forwards
        request.setHeader("Max-Forwards", String.valueOf(maxForwards));
        
        // Expires
        if (expires >= 0) {
            request.setHeader("Expires", String.valueOf(expires));
        }
        
        // User-Agent
        if (userAgent != null) {
            request.setHeader("User-Agent", userAgent);
        }
        
        // 额外的头
        for (Map.Entry<String, String> entry : additionalHeaders.entrySet()) {
            request.setHeader(entry.getKey(), entry.getValue());
        }
        
        // Body
        if (body != null && body.length > 0) {
            request.setBody(body);
            request.setHeader("Content-Type", contentType);
            request.setHeader("Content-Length", String.valueOf(body.length));
        } else {
            request.setHeader("Content-Length", "0");
        }
        
        return request;
    }
    
    private String formatUri(String uri) {
        if (uri.startsWith("<") && uri.endsWith(">")) {
            return uri;
        }
        if (!uri.startsWith("<")) {
            return "<" + uri + ">";
        }
        return uri;
    }
    
    private String generateCallId() {
        return UUID.randomUUID().toString().replace("-", "") + "@" + (viaHost != null ? viaHost : "localhost");
    }
    
    private String generateTag() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 8);
    }
    
    private String generateBranch() {
        return "z9hG4bK" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);
    }
}
