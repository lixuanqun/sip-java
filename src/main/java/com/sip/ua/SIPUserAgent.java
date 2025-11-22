package com.sip.ua;

import com.sip.core.*;
import com.sip.transaction.SIPTransaction;
import com.sip.transaction.SIPTransactionManager;
import com.sip.transport.SIPTransport;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.InetSocketAddress;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * SIP 用户代理
 */
public class SIPUserAgent {
    private static final Logger logger = LoggerFactory.getLogger(SIPUserAgent.class);
    
    private SIPTransport transport;
    private SIPTransactionManager transactionManager;
    private String localAddress;
    private int localPort;
    private String userAgentName = "SIP-Java/1.0";
    private SIPMessageListener messageListener;
    
    public SIPUserAgent(String localAddress, int localPort) {
        this.localAddress = localAddress;
        this.localPort = localPort;
        this.transport = new SIPTransport();
        this.transactionManager = new SIPTransactionManager();
        
        // 设置消息处理器
        transport.setMessageHandler((message, remoteAddress, transportType) -> {
            handleIncomingMessage(message, remoteAddress, transportType);
        });
    }
    
    /**
     * 启动用户代理
     */
    public CompletableFuture<Void> start() {
        CompletableFuture<Void> future = new CompletableFuture<>();
        
        transport.startUDP(localPort).thenRun(() -> {
            transport.startTCP(localPort).thenRun(() -> {
                logger.info("SIP User Agent started on {}:{}", localAddress, localPort);
                future.complete(null);
            }).exceptionally(e -> {
                logger.error("Failed to start TCP transport", e);
                future.completeExceptionally(e);
                return null;
            });
        }).exceptionally(e -> {
            logger.error("Failed to start UDP transport", e);
            future.completeExceptionally(e);
            return null;
        });
        
        return future;
    }
    
    /**
     * 停止用户代理
     */
    public void stop() {
        transport.stop();
        transactionManager.shutdown();
        logger.info("SIP User Agent stopped");
    }
    
    /**
     * 发送 INVITE 请求
     */
    public CompletableFuture<SIPResponse> sendInvite(String toUri, String fromUri, String contactUri) {
        SIPRequest request = createRequest("INVITE", toUri, fromUri, contactUri);
        return sendRequest(request);
    }
    
    /**
     * 发送 REGISTER 请求
     */
    public CompletableFuture<SIPResponse> sendRegister(String registrarUri, String fromUri, String contactUri, int expires) {
        SIPRequest request = createRequest("REGISTER", registrarUri, fromUri, contactUri);
        request.setHeader("Expires", String.valueOf(expires));
        return sendRequest(request);
    }
    
    /**
     * 发送 BYE 请求
     */
    public CompletableFuture<SIPResponse> sendBye(String toUri, String fromUri, String contactUri, String callId, int cseq) {
        SIPRequest request = createRequest("BYE", toUri, fromUri, contactUri);
        request.setHeader("Call-ID", callId);
        request.setHeader("CSeq", cseq + " BYE");
        return sendRequest(request);
    }
    
    /**
     * 发送 ACK 请求
     */
    public void sendAck(String toUri, String fromUri, String contactUri, String callId, int cseq) {
        SIPRequest request = createRequest("ACK", toUri, fromUri, contactUri);
        request.setHeader("Call-ID", callId);
        request.setHeader("CSeq", cseq + " ACK");
        sendRequestWithoutResponse(request);
    }
    
    /**
     * 发送 CANCEL 请求
     */
    public CompletableFuture<SIPResponse> sendCancel(String toUri, String fromUri, String contactUri, String callId, int cseq) {
        SIPRequest request = createRequest("CANCEL", toUri, fromUri, contactUri);
        request.setHeader("Call-ID", callId);
        request.setHeader("CSeq", cseq + " CANCEL");
        return sendRequest(request);
    }
    
    /**
     * 创建 SIP 请求
     */
    private SIPRequest createRequest(String method, String requestUri, String fromUri, String contactUri) {
        SIPRequest request = new SIPRequest(method, requestUri);
        
        // 生成 Call-ID
        String callId = UUID.randomUUID().toString().replace("-", "") + "@" + localAddress;
        request.setHeader("Call-ID", callId);
        
        // From
        request.setHeader("From", fromUri);
        
        // To
        request.setHeader("To", requestUri);
        
        // Contact
        request.setHeader("Contact", "<" + contactUri + ">");
        
        // CSeq
        int cseq = new Random().nextInt(1000000);
        request.setHeader("CSeq", cseq + " " + method);
        
        // Via
        String via = "SIP/2.0/UDP " + localAddress + ":" + localPort + ";branch=z9hG4bK" + 
                     UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        request.setHeader("Via", via);
        
        // Max-Forwards
        request.setHeader("Max-Forwards", "70");
        
        // User-Agent
        request.setHeader("User-Agent", userAgentName);
        
        // Content-Length
        request.setHeader("Content-Length", "0");
        
        return request;
    }
    
    /**
     * 发送请求并等待响应
     */
    private CompletableFuture<SIPResponse> sendRequest(SIPRequest request) {
        CompletableFuture<SIPResponse> future = new CompletableFuture<>();
        
        // 从 To 头中提取目标地址
        String toHeader = request.getTo();
        InetSocketAddress remoteAddress = parseAddressFromUri(toHeader != null ? toHeader : request.getRequestUri());
        
        // 创建事务
        SIPTransaction transaction = transactionManager.createClientTransaction(request, remoteAddress, "UDP");
        
        // 发送请求
        transport.sendUDP(request, remoteAddress);
        
        // 等待响应
        transaction.getResponseFuture().orTimeout(32, TimeUnit.SECONDS)
                .thenAccept(response -> {
                    future.complete(response);
                    transactionManager.removeTransaction(transaction);
                })
                .exceptionally(e -> {
                    future.completeExceptionally(e);
                    transactionManager.removeTransaction(transaction);
                    return null;
                });
        
        return future;
    }
    
    /**
     * 发送请求但不等待响应
     */
    private void sendRequestWithoutResponse(SIPRequest request) {
        String toHeader = request.getTo();
        InetSocketAddress remoteAddress = parseAddressFromUri(toHeader != null ? toHeader : request.getRequestUri());
        transport.sendUDP(request, remoteAddress);
    }
    
    /**
     * 发送响应
     */
    public void sendResponse(SIPResponse response, InetSocketAddress remoteAddress, String transportType) {
        if ("UDP".equals(transportType)) {
            transport.sendUDP(response, remoteAddress);
        } else {
            transport.sendTCP(response, remoteAddress);
        }
    }
    
    /**
     * 处理接收到的消息
     */
    private void handleIncomingMessage(SIPMessage message, InetSocketAddress remoteAddress, String transportType) {
        if (message instanceof SIPRequest) {
            handleIncomingRequest((SIPRequest) message, remoteAddress, transportType);
        } else if (message instanceof SIPResponse) {
            handleIncomingResponse((SIPResponse) message, remoteAddress);
        }
    }
    
    /**
     * 处理接收到的请求
     */
    private void handleIncomingRequest(SIPRequest request, InetSocketAddress remoteAddress, String transportType) {
        logger.info("Received {} request from {}", request.getMethod(), remoteAddress);
        
        if (messageListener != null) {
            messageListener.onRequest(request, remoteAddress, transportType);
        }
    }
    
    /**
     * 处理接收到的响应
     */
    private void handleIncomingResponse(SIPResponse response, InetSocketAddress remoteAddress) {
        logger.info("Received {} response from {}", response.getStatusCode(), remoteAddress);
        
        SIPTransaction transaction = transactionManager.findTransaction(response);
        if (transaction != null) {
            transaction.setResponse(response);
        }
        
        if (messageListener != null) {
            messageListener.onResponse(response, remoteAddress);
        }
    }
    
    /**
     * 从 URI 解析地址
     */
    private InetSocketAddress parseAddressFromUri(String uri) {
        try {
            // 简单的 URI 解析：sip:user@host:port
            String addressPart = uri;
            if (addressPart.contains("<")) {
                addressPart = addressPart.substring(addressPart.indexOf("<") + 1);
            }
            if (addressPart.contains(">")) {
                addressPart = addressPart.substring(0, addressPart.indexOf(">"));
            }
            if (addressPart.startsWith("sip:")) {
                addressPart = addressPart.substring(4);
            }
            
            String host = addressPart;
            int port = 5060;
            
            if (addressPart.contains("@")) {
                host = addressPart.substring(addressPart.indexOf("@") + 1);
            }
            if (host.contains(":")) {
                String[] parts = host.split(":");
                host = parts[0];
                port = Integer.parseInt(parts[1]);
            }
            
            return new InetSocketAddress(host, port);
        } catch (Exception e) {
            logger.error("Failed to parse address from URI: " + uri, e);
            return new InetSocketAddress("127.0.0.1", 5060);
        }
    }
    
    /**
     * 设置消息监听器
     */
    public void setMessageListener(SIPMessageListener listener) {
        this.messageListener = listener;
    }
    
    /**
     * SIP 消息监听器接口
     */
    public interface SIPMessageListener {
        void onRequest(SIPRequest request, InetSocketAddress remoteAddress, String transport);
        void onResponse(SIPResponse response, InetSocketAddress remoteAddress);
    }
}

