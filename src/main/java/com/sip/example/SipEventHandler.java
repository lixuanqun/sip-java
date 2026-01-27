package com.sip.example;

import com.sip.core.SIPRequest;
import com.sip.core.SIPResponse;
import com.sip.event.*;
import com.sip.server.SipServer;
import com.sip.util.SipResponseBuilder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.net.InetSocketAddress;

/**
 * SIP 事件处理器示例
 * <p>
 * 展示了如何使用 Spring 事件机制处理 SIP 消息
 * </p>
 */
@Component
public class SipEventHandler {
    
    private static final Logger logger = LoggerFactory.getLogger(SipEventHandler.class);
    
    @Autowired
    private SipServer sipServer;
    
    /**
     * 处理所有 SIP 请求事件
     */
    @EventListener
    public void handleSipRequest(SipRequestEvent event) {
        SIPRequest request = event.getRequest();
        InetSocketAddress remoteAddress = event.getRemoteAddress();
        String transport = event.getTransport();
        
        logger.info("收到 {} 请求来自 {} ({})", request.getMethod(), remoteAddress, transport);
        
        // 根据请求方法进行处理
        switch (request.getMethod()) {
            case "REGISTER":
                handleRegister(request, remoteAddress, transport);
                break;
            case "INVITE":
                handleInvite(request, remoteAddress, transport);
                break;
            case "BYE":
                handleBye(request, remoteAddress, transport);
                break;
            case "ACK":
                handleAck(request, remoteAddress, transport);
                break;
            case "CANCEL":
                handleCancel(request, remoteAddress, transport);
                break;
            case "OPTIONS":
                handleOptions(request, remoteAddress, transport);
                break;
            case "MESSAGE":
                handleMessage(request, remoteAddress, transport);
                break;
            default:
                handleUnknownMethod(request, remoteAddress, transport);
                break;
        }
    }
    
    /**
     * 处理 REGISTER 请求
     */
    private void handleRegister(SIPRequest request, InetSocketAddress remoteAddress, String transport) {
        logger.info("处理 REGISTER 请求: {}", request.getFrom());
        
        // 创建 200 OK 响应
        SIPResponse response = SipResponseBuilder.from(request)
            .ok()
            .contact(request.getContact())
            .header("Expires", request.getHeader("Expires"))
            .build();
        
        // 发送响应
        sipServer.send(response, remoteAddress, transport);
        
        logger.info("REGISTER 成功: {}", request.getFrom());
    }
    
    /**
     * 处理 INVITE 请求
     */
    private void handleInvite(SIPRequest request, InetSocketAddress remoteAddress, String transport) {
        logger.info("处理 INVITE 请求: {} -> {}", request.getFrom(), request.getTo());
        
        // 发送 100 Trying
        SIPResponse trying = SipResponseBuilder.from(request)
            .trying()
            .build();
        sipServer.send(trying, remoteAddress, transport);
        
        // 发送 180 Ringing
        SIPResponse ringing = SipResponseBuilder.from(request)
            .ringing()
            .build();
        sipServer.send(ringing, remoteAddress, transport);
        
        // 模拟一段时间后发送 200 OK (实际应用中可能需要异步处理)
        SIPResponse ok = SipResponseBuilder.from(request)
            .ok()
            .contact("<sip:" + sipServer.getProperties().getServer().getDomain() + ":" + 
                     sipServer.getProperties().getServer().getUdpPort() + ">")
            .build();
        sipServer.send(ok, remoteAddress, transport);
        
        logger.info("INVITE 成功: {} -> {}", request.getFrom(), request.getTo());
    }
    
    /**
     * 处理 BYE 请求
     */
    private void handleBye(SIPRequest request, InetSocketAddress remoteAddress, String transport) {
        logger.info("处理 BYE 请求: Call-ID={}", request.getCallId());
        
        // 发送 200 OK
        SIPResponse response = SipResponseBuilder.from(request)
            .ok()
            .build();
        sipServer.send(response, remoteAddress, transport);
        
        logger.info("BYE 成功: Call-ID={}", request.getCallId());
    }
    
    /**
     * 处理 ACK 请求
     */
    private void handleAck(SIPRequest request, InetSocketAddress remoteAddress, String transport) {
        logger.info("收到 ACK: Call-ID={}", request.getCallId());
        // ACK 不需要响应
    }
    
    /**
     * 处理 CANCEL 请求
     */
    private void handleCancel(SIPRequest request, InetSocketAddress remoteAddress, String transport) {
        logger.info("处理 CANCEL 请求: Call-ID={}", request.getCallId());
        
        // 发送 200 OK
        SIPResponse response = SipResponseBuilder.from(request)
            .ok()
            .build();
        sipServer.send(response, remoteAddress, transport);
        
        logger.info("CANCEL 成功: Call-ID={}", request.getCallId());
    }
    
    /**
     * 处理 OPTIONS 请求
     */
    private void handleOptions(SIPRequest request, InetSocketAddress remoteAddress, String transport) {
        logger.info("处理 OPTIONS 请求: {}", remoteAddress);
        
        // 发送 200 OK
        SIPResponse response = SipResponseBuilder.from(request)
            .ok()
            .header("Allow", "INVITE, ACK, CANCEL, BYE, REGISTER, OPTIONS, MESSAGE")
            .header("Accept", "application/sdp, text/plain")
            .build();
        sipServer.send(response, remoteAddress, transport);
    }
    
    /**
     * 处理 MESSAGE 请求
     */
    private void handleMessage(SIPRequest request, InetSocketAddress remoteAddress, String transport) {
        logger.info("处理 MESSAGE 请求: {} -> {}", request.getFrom(), request.getTo());
        
        // 获取消息内容
        byte[] body = request.getBody();
        if (body != null && body.length > 0) {
            String message = new String(body);
            logger.info("消息内容: {}", message);
        }
        
        // 发送 200 OK
        SIPResponse response = SipResponseBuilder.from(request)
            .ok()
            .build();
        sipServer.send(response, remoteAddress, transport);
    }
    
    /**
     * 处理未知方法
     */
    private void handleUnknownMethod(SIPRequest request, InetSocketAddress remoteAddress, String transport) {
        logger.warn("不支持的方法: {}", request.getMethod());
        
        // 发送 501 Not Implemented
        SIPResponse response = SipResponseBuilder.from(request)
            .notImplemented()
            .build();
        sipServer.send(response, remoteAddress, transport);
    }
    
    /**
     * 处理 SIP 响应事件
     */
    @EventListener
    public void handleSipResponse(SipResponseEvent event) {
        SIPResponse response = event.getResponse();
        logger.info("收到 {} {} 响应来自 {} ({})", 
            response.getStatusCode(), 
            response.getReasonPhrase(),
            event.getRemoteAddress(), 
            event.getTransport());
    }
    
    /**
     * 处理服务器事件
     */
    @EventListener
    public void handleServerEvent(SipServerEvent event) {
        switch (event.getType()) {
            case STARTING:
                logger.info("SIP 服务器正在启动...");
                break;
            case STARTED:
                logger.info("SIP 服务器已启动");
                break;
            case STOPPING:
                logger.info("SIP 服务器正在停止...");
                break;
            case STOPPED:
                logger.info("SIP 服务器已停止");
                break;
            case ERROR:
                logger.error("SIP 服务器错误: {}", event.getMessage(), event.getError());
                break;
        }
    }
    
    /**
     * 处理连接事件
     */
    @EventListener
    public void handleConnectionEvent(SipConnectionEvent event) {
        if (event.isConnected()) {
            logger.info("{} 连接建立: {}", event.getTransport(), event.getRemoteAddress());
        } else {
            logger.info("{} 连接断开: {}", event.getTransport(), event.getRemoteAddress());
        }
    }
}
