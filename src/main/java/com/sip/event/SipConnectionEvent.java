package com.sip.event;

import org.springframework.context.ApplicationEvent;

import java.net.InetSocketAddress;

/**
 * SIP 连接事件
 * <p>
 * 当 TCP/WebSocket 连接建立或断开时发布此事件
 * </p>
 */
public class SipConnectionEvent extends ApplicationEvent {
    
    public enum Type {
        CONNECTED,
        DISCONNECTED
    }
    
    private final Type type;
    private final InetSocketAddress remoteAddress;
    private final String transport;
    
    public SipConnectionEvent(Object source, Type type, InetSocketAddress remoteAddress, String transport) {
        super(source);
        this.type = type;
        this.remoteAddress = remoteAddress;
        this.transport = transport;
    }
    
    public Type getType() {
        return type;
    }
    
    public boolean isConnected() {
        return type == Type.CONNECTED;
    }
    
    public boolean isDisconnected() {
        return type == Type.DISCONNECTED;
    }
    
    public InetSocketAddress getRemoteAddress() {
        return remoteAddress;
    }
    
    public String getTransport() {
        return transport;
    }
}
