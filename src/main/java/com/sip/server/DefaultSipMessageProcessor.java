package com.sip.server;

import com.sip.core.SIPRequest;
import com.sip.core.SIPResponse;
import com.sip.event.SipRequestEvent;
import com.sip.event.SipResponseEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;

import java.net.InetSocketAddress;

/**
 * 默认 SIP 消息处理器
 * <p>
 * 将接收到的消息发布为 Spring 事件，便于应用程序订阅处理
 * </p>
 */
public class DefaultSipMessageProcessor implements SipMessageProcessor {
    
    private static final Logger logger = LoggerFactory.getLogger(DefaultSipMessageProcessor.class);
    
    private final ApplicationEventPublisher eventPublisher;
    
    public DefaultSipMessageProcessor(ApplicationEventPublisher eventPublisher) {
        this.eventPublisher = eventPublisher;
    }
    
    @Override
    public void processRequest(SIPRequest request, InetSocketAddress remoteAddress, String transport) {
        logger.debug("Processing {} request from {} via {}", request.getMethod(), remoteAddress, transport);
        
        // 发布请求事件
        eventPublisher.publishEvent(new SipRequestEvent(this, request, remoteAddress, transport));
    }
    
    @Override
    public void processResponse(SIPResponse response, InetSocketAddress remoteAddress, String transport) {
        logger.debug("Processing {} {} response from {} via {}", 
            response.getStatusCode(), response.getReasonPhrase(), remoteAddress, transport);
        
        // 发布响应事件
        eventPublisher.publishEvent(new SipResponseEvent(this, response, remoteAddress, transport));
    }
    
    @Override
    public void processError(Throwable error, InetSocketAddress remoteAddress, String transport) {
        logger.error("Error processing message from {} via {}: {}", remoteAddress, transport, error.getMessage());
    }
}
