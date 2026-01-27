package com.sip.annotation;

import java.lang.annotation.*;

/**
 * SIP 方法处理器注解
 * <p>
 * 标记方法以处理特定的 SIP 请求方法
 * </p>
 * 
 * <pre>
 * 使用示例:
 * {@code
 * @Component
 * public class MySipHandler {
 *     
 *     @SipMethod("INVITE")
 *     public void handleInvite(SIPRequest request, InetSocketAddress remoteAddress) {
 *         // 处理 INVITE 请求
 *     }
 *     
 *     @SipMethod("REGISTER")
 *     public void handleRegister(SIPRequest request, InetSocketAddress remoteAddress) {
 *         // 处理 REGISTER 请求
 *     }
 * }
 * }
 * </pre>
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface SipMethod {
    
    /**
     * SIP 方法名称（如 INVITE, REGISTER, BYE 等）
     */
    String value();
}
