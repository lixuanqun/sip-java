package com.sip.event;

import com.sip.core.SIPResponse;

import java.net.InetSocketAddress;

/**
 * SIP 响应事件
 * <p>
 * 当收到 SIP 响应时发布此事件
 * </p>
 * 
 * <pre>
 * 使用示例:
 * {@code
 * @EventListener
 * public void handleSipResponse(SipResponseEvent event) {
 *     SIPResponse response = event.getResponse();
 *     int statusCode = response.getStatusCode();
 *     // 处理响应...
 * }
 * 
 * // 或者使用条件监听特定状态码
 * @EventListener(condition = "#event.response.statusCode == 200")
 * public void handleOkResponse(SipResponseEvent event) {
 *     // 处理 200 OK 响应...
 * }
 * }
 * </pre>
 */
public class SipResponseEvent extends SipEvent {
    
    public SipResponseEvent(Object source, SIPResponse response, InetSocketAddress remoteAddress, String transport) {
        super(source, response, remoteAddress, transport);
    }
    
    public SIPResponse getResponse() {
        return (SIPResponse) getMessage();
    }
    
    /**
     * 获取响应状态码
     */
    public int getStatusCode() {
        return getResponse().getStatusCode();
    }
    
    /**
     * 判断是否为临时响应 (1xx)
     */
    public boolean isProvisional() {
        return getResponse().isProvisional();
    }
    
    /**
     * 判断是否为成功响应 (2xx)
     */
    public boolean isSuccess() {
        return getResponse().isSuccess();
    }
    
    /**
     * 判断是否为错误响应 (3xx-6xx)
     */
    public boolean isError() {
        return getResponse().isError();
    }
    
    /**
     * 判断是否为重定向响应 (3xx)
     */
    public boolean isRedirect() {
        int code = getStatusCode();
        return code >= 300 && code < 400;
    }
    
    /**
     * 判断是否为客户端错误响应 (4xx)
     */
    public boolean isClientError() {
        int code = getStatusCode();
        return code >= 400 && code < 500;
    }
    
    /**
     * 判断是否为服务器错误响应 (5xx)
     */
    public boolean isServerError() {
        int code = getStatusCode();
        return code >= 500 && code < 600;
    }
    
    /**
     * 判断是否为全局错误响应 (6xx)
     */
    public boolean isGlobalError() {
        int code = getStatusCode();
        return code >= 600 && code < 700;
    }
    
    /**
     * 判断是否为 100 Trying
     */
    public boolean isTrying() {
        return getStatusCode() == 100;
    }
    
    /**
     * 判断是否为 180 Ringing
     */
    public boolean isRinging() {
        return getStatusCode() == 180;
    }
    
    /**
     * 判断是否为 183 Session Progress
     */
    public boolean isSessionProgress() {
        return getStatusCode() == 183;
    }
    
    /**
     * 判断是否为 200 OK
     */
    public boolean isOk() {
        return getStatusCode() == 200;
    }
    
    /**
     * 判断是否为 401 Unauthorized
     */
    public boolean isUnauthorized() {
        return getStatusCode() == 401;
    }
    
    /**
     * 判断是否为 407 Proxy Authentication Required
     */
    public boolean isProxyAuthRequired() {
        return getStatusCode() == 407;
    }
    
    /**
     * 判断是否为 486 Busy Here
     */
    public boolean isBusyHere() {
        return getStatusCode() == 486;
    }
    
    /**
     * 判断是否为 487 Request Terminated
     */
    public boolean isRequestTerminated() {
        return getStatusCode() == 487;
    }
    
    /**
     * 判断是否为 603 Decline
     */
    public boolean isDecline() {
        return getStatusCode() == 603;
    }
}
