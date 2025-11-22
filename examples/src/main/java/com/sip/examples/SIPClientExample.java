package com.sip.examples;

import com.sip.core.SIPRequest;
import com.sip.core.SIPResponse;
import com.sip.ua.SIPUserAgent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.InetSocketAddress;
import java.util.concurrent.CompletableFuture;

/**
 * SIP 客户端示例
 */
public class SIPClientExample {
    private static final Logger logger = LoggerFactory.getLogger(SIPClientExample.class);
    
    public static void main(String[] args) {
        // 创建 SIP 用户代理
        SIPUserAgent ua = new SIPUserAgent("127.0.0.1", 5060);
        
        // 设置消息监听器
        ua.setMessageListener(new SIPUserAgent.SIPMessageListener() {
            @Override
            public void onRequest(SIPRequest request, InetSocketAddress remoteAddress, String transport) {
                logger.info("收到请求: {} 从 {}", request.getMethod(), remoteAddress);
                
                // 自动回复 200 OK
                if ("INVITE".equals(request.getMethod())) {
                    SIPResponse response = new SIPResponse(200, "OK");
                    response.setHeader("Via", request.getVia());
                    response.setHeader("From", request.getFrom());
                    response.setHeader("To", request.getTo());
                    response.setHeader("Call-ID", request.getCallId());
                    response.setHeader("CSeq", request.getCSeq());
                    response.setHeader("Contact", request.getContact());
                    response.setHeader("Content-Length", "0");
                    
                    ua.sendResponse(response, remoteAddress, transport);
                }
            }
            
            @Override
            public void onResponse(SIPResponse response, InetSocketAddress remoteAddress) {
                logger.info("收到响应: {} {} 从 {}", 
                    response.getStatusCode(), response.getReasonPhrase(), remoteAddress);
            }
        });
        
        // 启动用户代理
        ua.start().thenRun(() -> {
            logger.info("SIP 客户端已启动");
            
            // 示例：发送 REGISTER 请求
            String registrarUri = "sip:registrar.example.com";
            String fromUri = "sip:alice@example.com";
            String contactUri = "sip:alice@127.0.0.1:5060";
            
            CompletableFuture<SIPResponse> registerFuture = ua.sendRegister(
                registrarUri, fromUri, contactUri, 3600);
            
            registerFuture.thenAccept(response -> {
                logger.info("REGISTER 响应: {} {}", response.getStatusCode(), response.getReasonPhrase());
            }).exceptionally(e -> {
                logger.error("REGISTER 请求失败", e);
                return null;
            });
            
            // 示例：发送 INVITE 请求
            try {
                Thread.sleep(2000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            
            String toUri = "sip:bob@example.com";
            CompletableFuture<SIPResponse> inviteFuture = ua.sendInvite(toUri, fromUri, contactUri);
            
            inviteFuture.thenAccept(response -> {
                logger.info("INVITE 响应: {} {}", response.getStatusCode(), response.getReasonPhrase());
                
                if (response.isSuccess()) {
                    // 发送 ACK
                    String callId = response.getCallId();
                    String cseq = response.getCSeq();
                    int cseqNum = Integer.parseInt(cseq.split(" ")[0]);
                    ua.sendAck(toUri, fromUri, contactUri, callId, cseqNum);
                    logger.info("已发送 ACK");
                }
            }).exceptionally(e -> {
                logger.error("INVITE 请求失败", e);
                return null;
            });
        }).exceptionally(e -> {
            logger.error("启动 SIP 客户端失败", e);
            return null;
        });
        
        // 保持运行
        try {
            Thread.sleep(60000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        
        ua.stop();
    }
}

