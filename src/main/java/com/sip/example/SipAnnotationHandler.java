package com.sip.example;

import com.sip.annotation.SipHandler;
import com.sip.annotation.SipMethod;
import com.sip.core.SIPRequest;
import com.sip.server.SipServer;
import com.sip.util.SipResponseBuilder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;

import java.net.InetSocketAddress;

/**
 * 使用注解方式的 SIP 处理器示例
 * <p>
 * 展示了如何使用 @SipHandler 和 @SipMethod 注解处理 SIP 请求
 * </p>
 * 
 * <p>
 * 注意：这个类和 SipEventHandler 展示了两种不同的处理方式。
 * 在实际应用中，选择其中一种即可。
 * </p>
 */
// 取消注释以下注解来启用此处理器（同时需要禁用 SipEventHandler 中的相应处理）
// @SipHandler
public class SipAnnotationHandler {
    
    private static final Logger logger = LoggerFactory.getLogger(SipAnnotationHandler.class);
    
    @Autowired
    private SipServer sipServer;
    
    /**
     * 处理 INVITE 请求
     */
    @SipMethod("INVITE")
    public void handleInvite(SIPRequest request, InetSocketAddress remoteAddress, String transport) {
        logger.info("[@SipMethod] 处理 INVITE: {} -> {}", request.getFrom(), request.getTo());
        
        // 发送 100 Trying
        sipServer.send(
            SipResponseBuilder.from(request).trying().build(),
            remoteAddress, 
            transport
        );
        
        // 发送 200 OK
        sipServer.send(
            SipResponseBuilder.from(request).ok().build(),
            remoteAddress,
            transport
        );
    }
    
    /**
     * 处理 REGISTER 请求
     */
    @SipMethod("REGISTER")
    public void handleRegister(SIPRequest request, InetSocketAddress remoteAddress, String transport) {
        logger.info("[@SipMethod] 处理 REGISTER: {}", request.getFrom());
        
        sipServer.send(
            SipResponseBuilder.from(request)
                .ok()
                .contact(request.getContact())
                .build(),
            remoteAddress,
            transport
        );
    }
    
    /**
     * 处理 BYE 请求
     */
    @SipMethod("BYE")
    public void handleBye(SIPRequest request, InetSocketAddress remoteAddress) {
        logger.info("[@SipMethod] 处理 BYE: Call-ID={}", request.getCallId());
        
        sipServer.send(
            SipResponseBuilder.from(request).ok().build(),
            remoteAddress,
            "UDP"
        );
    }
    
    /**
     * 处理 OPTIONS 请求
     */
    @SipMethod("OPTIONS")
    public void handleOptions(SIPRequest request, InetSocketAddress remoteAddress, String transport) {
        logger.info("[@SipMethod] 处理 OPTIONS: {}", remoteAddress);
        
        sipServer.send(
            SipResponseBuilder.from(request)
                .ok()
                .header("Allow", "INVITE, ACK, CANCEL, BYE, REGISTER, OPTIONS, MESSAGE")
                .build(),
            remoteAddress,
            transport
        );
    }
}
