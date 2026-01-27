package com.sip.server;

import com.sip.core.SIPRequest;
import com.sip.core.SIPResponse;

import java.net.InetSocketAddress;

/**
 * SIP 消息处理器接口
 * <p>
 * 用于处理接收到的 SIP 请求和响应
 * </p>
 * 
 * <pre>
 * 使用示例:
 * {@code
 * @Component
 * public class MySipMessageProcessor implements SipMessageProcessor {
 *     
 *     @Override
 *     public void processRequest(SIPRequest request, InetSocketAddress remoteAddress, String transport) {
 *         switch (request.getMethod()) {
 *             case "INVITE":
 *                 handleInvite(request, remoteAddress, transport);
 *                 break;
 *             case "REGISTER":
 *                 handleRegister(request, remoteAddress, transport);
 *                 break;
 *             // ... 其他方法
 *         }
 *     }
 *     
 *     @Override
 *     public void processResponse(SIPResponse response, InetSocketAddress remoteAddress, String transport) {
 *         // 处理响应
 *     }
 * }
 * }
 * </pre>
 */
public interface SipMessageProcessor {
    
    /**
     * 处理 SIP 请求
     * 
     * @param request       接收到的请求
     * @param remoteAddress 远程地址
     * @param transport     传输协议（UDP/TCP/WS）
     */
    void processRequest(SIPRequest request, InetSocketAddress remoteAddress, String transport);
    
    /**
     * 处理 SIP 响应
     * 
     * @param response      接收到的响应
     * @param remoteAddress 远程地址
     * @param transport     传输协议（UDP/TCP/WS）
     */
    void processResponse(SIPResponse response, InetSocketAddress remoteAddress, String transport);
    
    /**
     * 处理错误
     * 
     * @param error         错误
     * @param remoteAddress 远程地址
     * @param transport     传输协议
     */
    default void processError(Throwable error, InetSocketAddress remoteAddress, String transport) {
        // 默认实现为空
    }
}
