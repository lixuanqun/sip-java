package com.sip.examples;

import com.sip.core.SIPRequest;
import com.sip.core.SIPResponse;
import com.sip.ua.SIPUserAgent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.InetSocketAddress;

/**
 * SIP 服务器示例
 */
public class SIPServerExample {
    private static final Logger logger = LoggerFactory.getLogger(SIPServerExample.class);
    
    public static void main(String[] args) {
        // 创建 SIP 用户代理（服务器模式）
        SIPUserAgent ua = new SIPUserAgent("0.0.0.0", 5060);
        
        // 设置消息监听器处理所有请求
        ua.setMessageListener(new SIPUserAgent.SIPMessageListener() {
            @Override
            public void onRequest(SIPRequest request, InetSocketAddress remoteAddress, String transport) {
                logger.info("收到 {} 请求从 {}", request.getMethod(), remoteAddress);
                
                // 根据请求类型处理
                switch (request.getMethod()) {
                    case "REGISTER":
                        handleRegister(request, remoteAddress, transport, ua);
                        break;
                    case "INVITE":
                        handleInvite(request, remoteAddress, transport, ua);
                        break;
                    case "BYE":
                        handleBye(request, remoteAddress, transport, ua);
                        break;
                    case "ACK":
                        handleAck(request, remoteAddress, transport);
                        break;
                    default:
                        sendResponse(501, "Not Implemented", request, remoteAddress, transport, ua);
                        break;
                }
            }
            
            @Override
            public void onResponse(SIPResponse response, InetSocketAddress remoteAddress) {
                logger.info("收到响应: {} {} 从 {}", 
                    response.getStatusCode(), response.getReasonPhrase(), remoteAddress);
            }
        });
        
        // 启动服务器
        ua.start().thenRun(() -> {
            logger.info("SIP 服务器已启动，监听端口 5060");
            logger.info("等待 SIP 请求...");
        }).exceptionally(e -> {
            logger.error("启动 SIP 服务器失败", e);
            return null;
        });
        
        // 保持运行
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            logger.info("正在关闭 SIP 服务器...");
            ua.stop();
        }));
        
        try {
            Thread.sleep(Long.MAX_VALUE);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            ua.stop();
        }
    }
    
    private static void handleRegister(SIPRequest request, InetSocketAddress remoteAddress, 
                                      String transport, SIPUserAgent ua) {
        logger.info("处理 REGISTER 请求: {}", request.getFrom());
        
        // 返回 200 OK
        SIPResponse response = createResponse(200, "OK", request);
        response.setHeader("Contact", request.getHeader("Contact"));
        response.setHeader("Expires", request.getHeader("Expires"));
        
        ua.sendResponse(response, remoteAddress, transport);
        logger.info("已发送 REGISTER 200 OK");
    }
    
    private static void handleInvite(SIPRequest request, InetSocketAddress remoteAddress, 
                                    String transport, SIPUserAgent ua) {
        logger.info("处理 INVITE 请求: {} -> {}", request.getFrom(), request.getTo());
        
        // 先发送 100 Trying
        SIPResponse trying = createResponse(100, "Trying", request);
        ua.sendResponse(trying, remoteAddress, transport);
        
        // 模拟处理延迟
        try {
            Thread.sleep(1000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        
        // 发送 180 Ringing
        SIPResponse ringing = createResponse(180, "Ringing", request);
        ua.sendResponse(ringing, remoteAddress, transport);
        
        // 模拟接听延迟
        try {
            Thread.sleep(2000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        
        // 发送 200 OK
        SIPResponse ok = createResponse(200, "OK", request);
        ok.setHeader("Contact", "<sip:server@127.0.0.1:5060>");
        ok.setHeader("Content-Type", "application/sdp");
        ok.setHeader("Content-Length", "0");
        
        ua.sendResponse(ok, remoteAddress, transport);
        logger.info("已发送 INVITE 200 OK");
    }
    
    private static void handleBye(SIPRequest request, InetSocketAddress remoteAddress, 
                                 String transport, SIPUserAgent ua) {
        logger.info("处理 BYE 请求");
        
        SIPResponse response = createResponse(200, "OK", request);
        ua.sendResponse(response, remoteAddress, transport);
        logger.info("已发送 BYE 200 OK");
    }
    
    private static void handleAck(SIPRequest request, InetSocketAddress remoteAddress, String transport) {
        logger.info("收到 ACK，会话已建立");
    }
    
    private static SIPResponse createResponse(int statusCode, String reasonPhrase, SIPRequest request) {
        SIPResponse response = new SIPResponse(statusCode, reasonPhrase);
        response.setVersion(request.getVersion());
        response.setHeader("Via", request.getVia());
        response.setHeader("From", request.getFrom());
        response.setHeader("To", request.getTo());
        response.setHeader("Call-ID", request.getCallId());
        response.setHeader("CSeq", request.getCSeq());
        response.setHeader("Content-Length", "0");
        return response;
    }
    
    private static void sendResponse(int statusCode, String reasonPhrase, SIPRequest request, 
                                   InetSocketAddress remoteAddress, String transport, SIPUserAgent ua) {
        SIPResponse response = createResponse(statusCode, reasonPhrase, request);
        ua.sendResponse(response, remoteAddress, transport);
    }
}

