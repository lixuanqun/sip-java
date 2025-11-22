package com.sip.examples;

import com.sip.core.SIPRequest;
import com.sip.core.SIPResponse;
import com.sip.ua.SIPUserAgent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.InetSocketAddress;
import java.util.concurrent.CompletableFuture;

/**
 * SIP 代理服务器示例
 * 演示如何实现一个简单的 SIP 代理服务器，转发请求和响应
 */
public class ProxyExample {
    private static final Logger logger = LoggerFactory.getLogger(ProxyExample.class);
    
    // 代理服务器配置
    private static final String PROXY_HOST = "127.0.0.1";
    private static final int PROXY_PORT = 5060;
    private static final String TARGET_HOST = "127.0.0.1";
    private static final int TARGET_PORT = 5061;
    
    public static void main(String[] args) {
        logger.info("=== SIP 代理服务器示例 ===");
        logger.info("代理服务器: {}:{}", PROXY_HOST, PROXY_PORT);
        logger.info("目标服务器: {}:{}", TARGET_HOST, TARGET_PORT);
        
        // 创建代理服务器
        SIPUserAgent proxy = new SIPUserAgent(PROXY_HOST, PROXY_PORT);
        
        // 创建目标服务器客户端（用于转发请求）
        SIPUserAgent targetClient = new SIPUserAgent("127.0.0.1", 5062);
        
        // 设置代理服务器的消息监听器
        proxy.setMessageListener(new SIPUserAgent.SIPMessageListener() {
            @Override
            public void onRequest(SIPRequest request, InetSocketAddress remoteAddress, String transport) {
                logger.info("=== 代理收到请求 ===");
                logger.info("方法: {}", request.getMethod());
                logger.info("From: {}", request.getFrom());
                logger.info("To: {}", request.getTo());
                logger.info("来源地址: {}:{}", remoteAddress.getHostString(), remoteAddress.getPort());
                
                // 添加 Via 头（记录代理路径）
                String existingVia = request.getVia();
                String newVia = "SIP/2.0/UDP " + PROXY_HOST + ":" + PROXY_PORT + ";branch=z9hG4bKproxy" + 
                               System.currentTimeMillis();
                if (existingVia != null) {
                    request.setHeader("Via", newVia + "," + existingVia);
                } else {
                    request.setHeader("Via", newVia);
                }
                
                // 转发请求到目标服务器
                logger.info("转发请求到目标服务器: {}:{}", TARGET_HOST, TARGET_PORT);
                InetSocketAddress targetAddress = new InetSocketAddress(TARGET_HOST, TARGET_PORT);
                
                // 启动目标客户端（如果需要）
                targetClient.start().thenRun(() -> {
                    // 发送请求到目标服务器
                    CompletableFuture<SIPResponse> future = targetClient.sendInvite(
                        request.getRequestUri(),
                        request.getFrom(),
                        request.getContact() != null ? request.getContact() : "<sip:proxy@127.0.0.1:5060>"
                    );
                    
                    future.thenAccept(response -> {
                        logger.info("=== 收到目标服务器响应 ===");
                        logger.info("状态码: {} {}", response.getStatusCode(), response.getReasonPhrase());
                        
                        // 移除最顶层的 Via 头
                        String viaHeader = response.getVia();
                        if (viaHeader != null && viaHeader.contains(",")) {
                            String[] vias = viaHeader.split(",", 2);
                            if (vias.length > 1) {
                                response.setHeader("Via", vias[1].trim());
                            }
                        }
                        
                        // 转发响应回原始客户端
                        logger.info("转发响应回客户端: {}:{}", remoteAddress.getHostString(), remoteAddress.getPort());
                        proxy.sendResponse(response, remoteAddress, transport);
                    }).exceptionally(e -> {
                        logger.error("转发请求失败", e);
                        // 发送错误响应
                        SIPResponse errorResponse = new SIPResponse(502, "Bad Gateway");
                        errorResponse.setVersion(request.getVersion());
                        errorResponse.setHeader("Via", request.getVia());
                        errorResponse.setHeader("From", request.getFrom());
                        errorResponse.setHeader("To", request.getTo());
                        errorResponse.setHeader("Call-ID", request.getCallId());
                        errorResponse.setHeader("CSeq", request.getCSeq());
                        errorResponse.setHeader("Content-Length", "0");
                        proxy.sendResponse(errorResponse, remoteAddress, transport);
                        return null;
                    });
                });
            }
            
            @Override
            public void onResponse(SIPResponse response, InetSocketAddress remoteAddress) {
                logger.info("代理收到响应: {} {} 从 {}:{}", 
                    response.getStatusCode(), 
                    response.getReasonPhrase(),
                    remoteAddress.getHostString(),
                    remoteAddress.getPort());
            }
        });
        
        // 设置目标客户端的消息监听器（用于接收目标服务器的响应）
        targetClient.setMessageListener(new SIPUserAgent.SIPMessageListener() {
            @Override
            public void onRequest(SIPRequest request, InetSocketAddress remoteAddress, String transport) {
                // 目标客户端不处理请求
            }
            
            @Override
            public void onResponse(SIPResponse response, InetSocketAddress remoteAddress) {
                logger.info("目标客户端收到响应: {} {}", response.getStatusCode(), response.getReasonPhrase());
            }
        });
        
        // 启动代理服务器
        proxy.start().thenRun(() -> {
            logger.info("SIP 代理服务器已启动");
            logger.info("监听地址: {}:{}", PROXY_HOST, PROXY_PORT);
            logger.info("等待请求...");
            
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                logger.info("正在关闭代理服务器...");
                proxy.stop();
                targetClient.stop();
            }));
        }).exceptionally(e -> {
            logger.error("启动代理服务器失败", e);
            return null;
        });
        
        // 保持运行
        try {
            Thread.sleep(Long.MAX_VALUE);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            proxy.stop();
            targetClient.stop();
        }
    }
}

