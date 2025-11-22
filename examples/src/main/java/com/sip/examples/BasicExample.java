package com.sip.examples;

import com.sip.core.SIPRequest;
import com.sip.core.SIPResponse;
import com.sip.ua.SIPUserAgent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.InetSocketAddress;

/**
 * 基本使用示例
 * 演示如何创建 SIP User Agent 并处理消息
 */
public class BasicExample {
    private static final Logger logger = LoggerFactory.getLogger(BasicExample.class);
    
    public static void main(String[] args) {
        logger.info("=== SIP 基本使用示例 ===");
        
        // 创建 SIP User Agent，绑定到本地地址和端口
        SIPUserAgent ua = new SIPUserAgent("127.0.0.1", 5060);
        
        // 设置消息监听器
        ua.setMessageListener(new SIPUserAgent.SIPMessageListener() {
            @Override
            public void onRequest(SIPRequest request, InetSocketAddress remoteAddress, String transport) {
                logger.info("收到请求: {} 从 {}", request.getMethod(), remoteAddress);
                logger.info("请求 URI: {}", request.getRequestUri());
                logger.info("From: {}", request.getFrom());
                logger.info("To: {}", request.getTo());
                logger.info("Call-ID: {}", request.getCallId());
                
                // 自动回复 200 OK
                if ("INVITE".equals(request.getMethod())) {
                    SIPResponse response = createOkResponse(request);
                    ua.sendResponse(response, remoteAddress, transport);
                    logger.info("已发送 200 OK 响应");
                }
            }
            
            @Override
            public void onResponse(SIPResponse response, InetSocketAddress remoteAddress) {
                logger.info("收到响应: {} {} 从 {}", 
                    response.getStatusCode(), response.getReasonPhrase(), remoteAddress);
                logger.info("Call-ID: {}", response.getCallId());
            }
        });
        
        // 启动 User Agent
        ua.start().thenRun(() -> {
            logger.info("SIP User Agent 已成功启动");
            logger.info("监听地址: 127.0.0.1:5060");
            logger.info("等待消息...");
            
            // 保持运行
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                logger.info("正在关闭...");
                ua.stop();
            }));
        }).exceptionally(e -> {
            logger.error("启动失败", e);
            return null;
        });
        
        // 保持程序运行
        try {
            Thread.sleep(Long.MAX_VALUE);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            ua.stop();
        }
    }
    
    /**
     * 创建 200 OK 响应
     */
    private static SIPResponse createOkResponse(SIPRequest request) {
        SIPResponse response = new SIPResponse(200, "OK");
        response.setVersion(request.getVersion());
        response.setHeader("Via", request.getVia());
        response.setHeader("From", request.getFrom());
        response.setHeader("To", request.getTo());
        response.setHeader("Call-ID", request.getCallId());
        response.setHeader("CSeq", request.getCSeq());
        response.setHeader("Contact", "<sip:server@127.0.0.1:5060>");
        response.setHeader("Content-Length", "0");
        return response;
    }
}

