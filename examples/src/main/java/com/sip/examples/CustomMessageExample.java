package com.sip.examples;

import com.sip.core.SIPMessage;
import com.sip.core.SIPRequest;
import com.sip.core.SIPResponse;
import com.sip.parser.SIPParser;
import com.sip.ua.SIPUserAgent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.InetSocketAddress;

/**
 * 自定义消息处理示例
 * 演示如何自定义构建和处理 SIP 消息
 */
public class CustomMessageExample {
    private static final Logger logger = LoggerFactory.getLogger(CustomMessageExample.class);
    
    public static void main(String[] args) {
        logger.info("=== 自定义消息处理示例 ===");
        
        // 创建 SIP User Agent
        SIPUserAgent ua = new SIPUserAgent("127.0.0.1", 5063);
        
        // 设置消息监听器
        ua.setMessageListener(new SIPUserAgent.SIPMessageListener() {
            @Override
            public void onRequest(SIPRequest request, InetSocketAddress remoteAddress, String transport) {
                logger.info("=== 收到自定义请求 ===");
                logger.info("方法: {}", request.getMethod());
                logger.info("请求 URI: {}", request.getRequestUri());
                logger.info("版本: {}", request.getVersion());
                
                // 显示所有头信息
                logger.info("--- 头信息 ---");
                request.getAllHeaders().forEach((name, values) -> {
                    values.forEach(value -> logger.info("{}: {}", name, value));
                });
                
                // 显示消息体
                if (request.getBody() != null && request.getBody().length > 0) {
                    logger.info("--- 消息体 ---");
                    logger.info(new String(request.getBody()));
                }
                
                // 解析和显示完整的消息字符串
                logger.info("--- 完整消息 ---");
                logger.info(request.toByteString());
                
                // 发送响应
                SIPResponse response = createCustomResponse(request);
                ua.sendResponse(response, remoteAddress, transport);
            }
            
            @Override
            public void onResponse(SIPResponse response, InetSocketAddress remoteAddress) {
                logger.info("=== 收到自定义响应 ===");
                logger.info("状态码: {}", response.getStatusCode());
                logger.info("原因短语: {}", response.getReasonPhrase());
                logger.info("版本: {}", response.getVersion());
                
                // 显示所有头信息
                logger.info("--- 头信息 ---");
                response.getAllHeaders().forEach((name, values) -> {
                    values.forEach(value -> logger.info("{}: {}", name, value));
                });
                
                // 显示完整的消息字符串
                logger.info("--- 完整消息 ---");
                logger.info(response.toByteString());
            }
        });
        
        // 启动 User Agent
        ua.start().thenRun(() -> {
            logger.info("SIP User Agent 已启动");
            logger.info("监听端口: 5063");
            logger.info("等待自定义消息...");
            
            // 演示如何手动构建 SIP 消息
            demonstrateCustomMessageBuilding();
            
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                logger.info("正在关闭...");
                ua.stop();
            }));
        }).exceptionally(e -> {
            logger.error("启动失败", e);
            return null;
        });
        
        // 保持运行
        try {
            Thread.sleep(Long.MAX_VALUE);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            ua.stop();
        }
    }
    
    /**
     * 演示如何手动构建自定义 SIP 消息
     */
    private static void demonstrateCustomMessageBuilding() {
        logger.info("\n=== 演示：手动构建 SIP 消息 ===");
        
        // 构建自定义 INVITE 请求
        SIPRequest customRequest = new SIPRequest("INVITE", "sip:custom@example.com");
        customRequest.setVersion("SIP/2.0");
        customRequest.setHeader("From", "sip:alice@example.com;tag=12345");
        customRequest.setHeader("To", "sip:custom@example.com");
        customRequest.setHeader("Call-ID", "custom-call-id-12345");
        customRequest.setHeader("CSeq", "1 INVITE");
        customRequest.setHeader("Via", "SIP/2.0/UDP 127.0.0.1:5063;branch=z9hG4bKcustom123");
        customRequest.setHeader("Max-Forwards", "70");
        customRequest.setHeader("User-Agent", "Custom-SIP-Client/1.0");
        customRequest.setHeader("Subject", "自定义主题");
        customRequest.setHeader("Content-Type", "application/sdp");
        customRequest.setHeader("Content-Length", "0");
        
        logger.info("构建的自定义请求:");
        logger.info(customRequest.toByteString());
        
        // 演示如何解析 SIP 消息字符串
        try {
            String messageStr = customRequest.toByteString();
            SIPMessage parsed = SIPParser.parse(messageStr);
            logger.info("\n解析后的消息类型: {}", parsed.getClass().getSimpleName());
            if (parsed instanceof SIPRequest) {
                SIPRequest parsedRequest = (SIPRequest) parsed;
                logger.info("方法: {}", parsedRequest.getMethod());
                logger.info("请求 URI: {}", parsedRequest.getRequestUri());
            }
        } catch (Exception e) {
            logger.error("解析消息失败", e);
        }
    }
    
    /**
     * 创建自定义响应
     */
    private static SIPResponse createCustomResponse(SIPRequest request) {
        SIPResponse response = new SIPResponse(200, "OK");
        response.setVersion(request.getVersion());
        response.setHeader("Via", request.getVia());
        response.setHeader("From", request.getFrom());
        response.setHeader("To", request.getTo() + ";tag=server-tag-67890");
        response.setHeader("Call-ID", request.getCallId());
        response.setHeader("CSeq", request.getCSeq());
        response.setHeader("Contact", "<sip:server@127.0.0.1:5063>");
        response.setHeader("Server", "Custom-SIP-Server/1.0");
        response.setHeader("Content-Length", "0");
        return response;
    }
}

