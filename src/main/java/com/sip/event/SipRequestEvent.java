package com.sip.event;

import com.sip.core.SIPRequest;

import java.net.InetSocketAddress;

/**
 * SIP 请求事件
 * <p>
 * 当收到 SIP 请求时发布此事件
 * </p>
 * 
 * <pre>
 * 使用示例:
 * {@code
 * @EventListener
 * public void handleSipRequest(SipRequestEvent event) {
 *     SIPRequest request = event.getRequest();
 *     String method = request.getMethod();
 *     // 处理请求...
 * }
 * 
 * // 或者使用条件监听特定方法
 * @EventListener(condition = "#event.request.method == 'INVITE'")
 * public void handleInvite(SipRequestEvent event) {
 *     // 处理 INVITE 请求...
 * }
 * }
 * </pre>
 */
public class SipRequestEvent extends SipEvent {
    
    public SipRequestEvent(Object source, SIPRequest request, InetSocketAddress remoteAddress, String transport) {
        super(source, request, remoteAddress, transport);
    }
    
    public SIPRequest getRequest() {
        return (SIPRequest) getMessage();
    }
    
    /**
     * 获取请求方法
     */
    public String getMethod() {
        return getRequest().getMethod();
    }
    
    /**
     * 判断是否为指定方法的请求
     */
    public boolean isMethod(String method) {
        return method != null && method.equalsIgnoreCase(getRequest().getMethod());
    }
    
    /**
     * 判断是否为 INVITE 请求
     */
    public boolean isInvite() {
        return isMethod("INVITE");
    }
    
    /**
     * 判断是否为 REGISTER 请求
     */
    public boolean isRegister() {
        return isMethod("REGISTER");
    }
    
    /**
     * 判断是否为 BYE 请求
     */
    public boolean isBye() {
        return isMethod("BYE");
    }
    
    /**
     * 判断是否为 ACK 请求
     */
    public boolean isAck() {
        return isMethod("ACK");
    }
    
    /**
     * 判断是否为 CANCEL 请求
     */
    public boolean isCancel() {
        return isMethod("CANCEL");
    }
    
    /**
     * 判断是否为 OPTIONS 请求
     */
    public boolean isOptions() {
        return isMethod("OPTIONS");
    }
    
    /**
     * 判断是否为 MESSAGE 请求
     */
    public boolean isMessage() {
        return isMethod("MESSAGE");
    }
    
    /**
     * 判断是否为 INFO 请求
     */
    public boolean isInfo() {
        return isMethod("INFO");
    }
    
    /**
     * 判断是否为 SUBSCRIBE 请求
     */
    public boolean isSubscribe() {
        return isMethod("SUBSCRIBE");
    }
    
    /**
     * 判断是否为 NOTIFY 请求
     */
    public boolean isNotify() {
        return isMethod("NOTIFY");
    }
    
    /**
     * 判断是否为 REFER 请求
     */
    public boolean isRefer() {
        return isMethod("REFER");
    }
    
    /**
     * 判断是否为 UPDATE 请求
     */
    public boolean isUpdate() {
        return isMethod("UPDATE");
    }
    
    /**
     * 判断是否为 PRACK 请求
     */
    public boolean isPrack() {
        return isMethod("PRACK");
    }
}
