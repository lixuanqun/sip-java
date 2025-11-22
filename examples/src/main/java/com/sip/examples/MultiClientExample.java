package com.sip.examples;

import com.sip.core.SIPRequest;
import com.sip.core.SIPResponse;
import com.sip.ua.SIPUserAgent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.InetSocketAddress;
import java.util.concurrent.CompletableFuture;

/**
 * 多客户端示例
 * 演示如何同时处理多个 SIP 客户端连接
 */
public class MultiClientExample {
    private static final Logger logger = LoggerFactory.getLogger(MultiClientExample.class);
    
    public static void main(String[] args) {
        logger.info("=== 多客户端 SIP 服务器示例 ===");
        
        // 创建 SIP User Agent（服务器模式）
        SIPUserAgent server = new SIPUserAgent("0.0.0.0", 5060);
        
        // 使用计数器跟踪客户端连接
        final int[] clientCount = {0};
        
        // 设置消息监听器
        server.setMessageListener(new SIPUserAgent.SIPMessageListener() {
            @Override
            public void onRequest(SIPRequest request, InetSocketAddress remoteAddress, String transport) {
                clientCount[0]++;
                int currentClient = clientCount[0];
                
                logger.info("=== 客户端 #{} ===", currentClient);
                logger.info("地址: {}:{}", remoteAddress.getHostString(), remoteAddress.getPort());
                logger.info("传输协议: {}", transport);
                logger.info("请求方法: {}", request.getMethod());
                logger.info("From: {}", request.getFrom());
                logger.info("To: {}", request.getTo());
                logger.info("Call-ID: {}", request.getCallId());
                
                // 根据请求类型处理
                switch (request.getMethod()) {
                    case "REGISTER":
                        handleRegister(request, remoteAddress, transport, server, currentClient);
                        break;
                    case "INVITE":
                        handleInvite(request, remoteAddress, transport, server, currentClient);
                        break;
                    case "BYE":
                        handleBye(request, remoteAddress, transport, server, currentClient);
                        break;
                    case "ACK":
                        logger.info("客户端 #{} 已确认连接", currentClient);
                        break;
                    default:
                        SIPResponse notImplemented = createResponse(501, "Not Implemented", request);
                        server.sendResponse(notImplemented, remoteAddress, transport);
                        break;
                }
            }
            
            @Override
            public void onResponse(SIPResponse response, InetSocketAddress remoteAddress) {
                logger.info("收到响应: {} {} 从 {}:{}", 
                    response.getStatusCode(), 
                    response.getReasonPhrase(),
                    remoteAddress.getHostString(),
                    remoteAddress.getPort());
            }
        });
        
        // 启动服务器
        server.start().thenRun(() -> {
            logger.info("多客户端 SIP 服务器已启动");
            logger.info("监听地址: 0.0.0.0:5060");
            logger.info("等待客户端连接...");
            logger.info("可以同时处理多个客户端请求");
            
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                logger.info("正在关闭服务器...");
                logger.info("总共处理了 {} 个客户端", clientCount[0]);
                server.stop();
            }));
        }).exceptionally(e -> {
            logger.error("启动服务器失败", e);
            return null;
        });
        
        // 保持运行
        try {
            Thread.sleep(Long.MAX_VALUE);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            server.stop();
        }
    }
    
    private static void handleRegister(SIPRequest request, InetSocketAddress remoteAddress, 
                                      String transport, SIPUserAgent server, int clientNum) {
        logger.info("处理客户端 #{} 的 REGISTER 请求", clientNum);
        
        SIPResponse response = createResponse(200, "OK", request);
        response.setHeader("Contact", request.getHeader("Contact"));
        String expires = request.getHeader("Expires");
        if (expires != null) {
            response.setHeader("Expires", expires);
        }
        
        server.sendResponse(response, remoteAddress, transport);
        logger.info("已向客户端 #{} 发送 REGISTER 200 OK", clientNum);
    }
    
    private static void handleInvite(SIPRequest request, InetSocketAddress remoteAddress, 
                                    String transport, SIPUserAgent server, int clientNum) {
        logger.info("处理客户端 #{} 的 INVITE 请求", clientNum);
        
        // 发送 100 Trying
        SIPResponse trying = createResponse(100, "Trying", request);
        server.sendResponse(trying, remoteAddress, transport);
        
        // 发送 180 Ringing
        try {
            Thread.sleep(500);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        
        SIPResponse ringing = createResponse(180, "Ringing", request);
        server.sendResponse(ringing, remoteAddress, transport);
        
        // 发送 200 OK
        try {
            Thread.sleep(1000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        
        SIPResponse ok = createResponse(200, "OK", request);
        ok.setHeader("Contact", "<sip:server@127.0.0.1:5060>");
        server.sendResponse(ok, remoteAddress, transport);
        logger.info("已向客户端 #{} 发送 INVITE 200 OK", clientNum);
    }
    
    private static void handleBye(SIPRequest request, InetSocketAddress remoteAddress, 
                                 String transport, SIPUserAgent server, int clientNum) {
        logger.info("处理客户端 #{} 的 BYE 请求", clientNum);
        
        SIPResponse response = createResponse(200, "OK", request);
        server.sendResponse(response, remoteAddress, transport);
        logger.info("已向客户端 #{} 发送 BYE 200 OK", clientNum);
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
}

