package com.sip.examples;

import com.sip.core.SIPRequest;
import com.sip.core.SIPResponse;
import com.sip.ua.SIPUserAgent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.InetSocketAddress;
import java.util.concurrent.CompletableFuture;

/**
 * SIP 注册示例
 * 演示如何向 SIP 注册服务器注册用户
 */
public class RegisterExample {
    private static final Logger logger = LoggerFactory.getLogger(RegisterExample.class);
    
    public static void main(String[] args) {
        logger.info("=== SIP 注册示例 ===");
        
        // 解析命令行参数
        String registrarHost = args.length > 0 ? args[0] : "127.0.0.1";
        int registrarPort = args.length > 1 ? Integer.parseInt(args[1]) : 5060;
        String username = args.length > 2 ? args[2] : "alice";
        int localPort = args.length > 3 ? Integer.parseInt(args[3]) : 5061;
        
        // 创建 SIP User Agent
        SIPUserAgent ua = new SIPUserAgent("127.0.0.1", localPort);
        
        // 设置消息监听器
        ua.setMessageListener(new SIPUserAgent.SIPMessageListener() {
            @Override
            public void onRequest(SIPRequest request, InetSocketAddress remoteAddress, String transport) {
                logger.info("收到请求: {} 从 {}", request.getMethod(), remoteAddress);
            }
            
            @Override
            public void onResponse(SIPResponse response, InetSocketAddress remoteAddress) {
                logger.info("收到响应: {} {} 从 {}", 
                    response.getStatusCode(), response.getReasonPhrase(), remoteAddress);
            }
        });
        
        // 启动 User Agent
        ua.start().thenRun(() -> {
            logger.info("SIP User Agent 已启动，本地端口: {}", localPort);
            
            // 构建注册信息
            String registrarUri = "sip:" + registrarHost + ":" + registrarPort;
            String fromUri = "sip:" + username + "@" + registrarHost;
            String contactUri = "sip:" + username + "@127.0.0.1:" + localPort;
            int expires = 3600; // 1小时
            
            logger.info("正在向 {} 注册用户 {}", registrarUri, username);
            logger.info("From: {}", fromUri);
            logger.info("Contact: {}", contactUri);
            logger.info("Expires: {} 秒", expires);
            
            // 发送 REGISTER 请求
            CompletableFuture<SIPResponse> registerFuture = ua.sendRegister(
                registrarUri, fromUri, contactUri, expires);
            
            registerFuture.thenAccept(response -> {
                if (response.isSuccess()) {
                    logger.info("✓ 注册成功！");
                    logger.info("响应: {} {}", response.getStatusCode(), response.getReasonPhrase());
                    
                    // 显示 Contact 和 Expires 头
                    String contact = response.getContact();
                    String expiresHeader = response.getHeader("Expires");
                    if (contact != null) {
                        logger.info("Contact: {}", contact);
                    }
                    if (expiresHeader != null) {
                        logger.info("Expires: {} 秒", expiresHeader);
                    }
                } else {
                    logger.warn("✗ 注册失败: {} {}", response.getStatusCode(), response.getReasonPhrase());
                }
                
                // 关闭连接
                ua.stop();
            }).exceptionally(e -> {
                logger.error("注册请求失败", e);
                ua.stop();
                return null;
            });
            
        }).exceptionally(e -> {
            logger.error("启动失败", e);
            return null;
        });
        
        // 保持运行直到完成
        try {
            Thread.sleep(10000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        
        ua.stop();
    }
}

