package com.sip.examples;

import com.sip.core.SIPRequest;
import com.sip.core.SIPResponse;
import com.sip.ua.SIPUserAgent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.InetSocketAddress;
import java.util.concurrent.CompletableFuture;

/**
 * SIP 呼叫示例
 * 演示完整的 SIP 呼叫流程：INVITE -> 200 OK -> ACK -> BYE
 */
public class CallExample {
    private static final Logger logger = LoggerFactory.getLogger(CallExample.class);
    
    public static void main(String[] args) {
        logger.info("=== SIP 呼叫示例 ===");
        
        // 解析命令行参数
        String targetHost = args.length > 0 ? args[0] : "127.0.0.1";
        int targetPort = args.length > 1 ? Integer.parseInt(args[1]) : 5060;
        String caller = args.length > 2 ? args[2] : "alice";
        String callee = args.length > 3 ? args[3] : "bob";
        int localPort = args.length > 4 ? Integer.parseInt(args[4]) : 5062;
        
        // 创建 SIP User Agent
        SIPUserAgent ua = new SIPUserAgent("127.0.0.1", localPort);
        
        String callId = null;
        int cseq = 1;
        
        // 设置消息监听器
        ua.setMessageListener(new SIPUserAgent.SIPMessageListener() {
            @Override
            public void onRequest(SIPRequest request, InetSocketAddress remoteAddress, String transport) {
                logger.info("收到请求: {} 从 {}", request.getMethod(), remoteAddress);
                
                // 处理 INVITE 请求
                if ("INVITE".equals(request.getMethod())) {
                    logger.info("处理 INVITE 请求...");
                    
                    // 发送 100 Trying
                    SIPResponse trying = createResponse(100, "Trying", request);
                    ua.sendResponse(trying, remoteAddress, transport);
                    
                    // 发送 180 Ringing
                    try {
                        Thread.sleep(500);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                    
                    SIPResponse ringing = createResponse(180, "Ringing", request);
                    ua.sendResponse(ringing, remoteAddress, transport);
                    
                    // 发送 200 OK
                    try {
                        Thread.sleep(1000);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                    
                    SIPResponse ok = createResponse(200, "OK", request);
                    ok.setHeader("Contact", "<sip:" + callee + "@127.0.0.1:" + localPort + ">");
                    ua.sendResponse(ok, remoteAddress, transport);
                    logger.info("已发送 200 OK");
                }
                
                // 处理 BYE 请求
                if ("BYE".equals(request.getMethod())) {
                    logger.info("收到 BYE 请求，结束通话");
                    SIPResponse ok = createResponse(200, "OK", request);
                    ua.sendResponse(ok, remoteAddress, transport);
                }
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
            logger.info("发起呼叫: {} -> {}", caller, callee);
            
            // 构建呼叫信息
            String toUri = "sip:" + callee + "@" + targetHost + ":" + targetPort;
            String fromUri = "sip:" + caller + "@127.0.0.1:" + localPort;
            String contactUri = "sip:" + caller + "@127.0.0.1:" + localPort;
            
            // 发送 INVITE 请求
            CompletableFuture<SIPResponse> inviteFuture = ua.sendInvite(toUri, fromUri, contactUri);
            
            inviteFuture.thenAccept(response -> {
                if (response.isSuccess()) {
                    logger.info("✓ 呼叫成功建立！");
                    callId = response.getCallId();
                    String cseqHeader = response.getCSeq();
                    if (cseqHeader != null) {
                        cseq = Integer.parseInt(cseqHeader.split(" ")[0]);
                    }
                    
                    // 发送 ACK
                    logger.info("发送 ACK...");
                    ua.sendAck(toUri, fromUri, contactUri, callId, cseq);
                    
                    // 等待一段时间后发送 BYE
                    try {
                        Thread.sleep(5000);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                    
                    logger.info("发送 BYE 结束通话...");
                    CompletableFuture<SIPResponse> byeFuture = ua.sendBye(
                        toUri, fromUri, contactUri, callId, cseq + 1);
                    
                    byeFuture.thenAccept(byeResponse -> {
                        logger.info("✓ 通话已结束");
                        ua.stop();
                    }).exceptionally(e -> {
                        logger.error("BYE 请求失败", e);
                        ua.stop();
                        return null;
                    });
                    
                } else if (response.isProvisional()) {
                    logger.info("收到临时响应: {} {}", response.getStatusCode(), response.getReasonPhrase());
                } else {
                    logger.warn("✗ 呼叫失败: {} {}", response.getStatusCode(), response.getReasonPhrase());
                    ua.stop();
                }
            }).exceptionally(e -> {
                logger.error("INVITE 请求失败", e);
                ua.stop();
                return null;
            });
            
        }).exceptionally(e -> {
            logger.error("启动失败", e);
            return null;
        });
        
        // 保持运行
        try {
            Thread.sleep(30000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        
        ua.stop();
    }
    
    /**
     * 创建 SIP 响应
     */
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

