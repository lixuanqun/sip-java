package com.sip.event;

import com.sip.core.SIPMessage;
import org.springframework.context.ApplicationEvent;

import java.net.InetSocketAddress;

/**
 * SIP 事件基类
 * <p>
 * 所有 SIP 事件的基类，用于 Spring 事件发布/订阅机制
 * </p>
 */
public abstract class SipEvent extends ApplicationEvent {
    
    private final SIPMessage message;
    private final InetSocketAddress remoteAddress;
    private final String transport;
    
    public SipEvent(Object source, SIPMessage message, InetSocketAddress remoteAddress, String transport) {
        super(source);
        this.message = message;
        this.remoteAddress = remoteAddress;
        this.transport = transport;
    }
    
    public SIPMessage getMessage() {
        return message;
    }
    
    public InetSocketAddress getRemoteAddress() {
        return remoteAddress;
    }
    
    public String getTransport() {
        return transport;
    }
}
