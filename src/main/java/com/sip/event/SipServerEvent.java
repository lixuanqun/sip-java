package com.sip.event;

import org.springframework.context.ApplicationEvent;

/**
 * SIP 服务器事件
 * <p>
 * 当 SIP 服务器启动或停止时发布此事件
 * </p>
 */
public class SipServerEvent extends ApplicationEvent {
    
    public enum Type {
        STARTING,
        STARTED,
        STOPPING,
        STOPPED,
        ERROR
    }
    
    private final Type type;
    private final String message;
    private final Throwable error;
    
    public SipServerEvent(Object source, Type type, String message) {
        this(source, type, message, null);
    }
    
    public SipServerEvent(Object source, Type type, String message, Throwable error) {
        super(source);
        this.type = type;
        this.message = message;
        this.error = error;
    }
    
    public Type getType() {
        return type;
    }
    
    public String getMessage() {
        return message;
    }
    
    public Throwable getError() {
        return error;
    }
    
    public boolean hasError() {
        return error != null;
    }
}
