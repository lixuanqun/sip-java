package com.sip.annotation;

import org.springframework.stereotype.Component;

import java.lang.annotation.*;

/**
 * SIP 处理器注解
 * <p>
 * 标记类为 SIP 处理器组件
 * </p>
 * 
 * <pre>
 * 使用示例:
 * {@code
 * @SipHandler
 * public class MySipHandler {
 *     
 *     @SipMethod("INVITE")
 *     public void handleInvite(SIPRequest request, InetSocketAddress remoteAddress) {
 *         // 处理 INVITE 请求
 *     }
 * }
 * }
 * </pre>
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@Component
public @interface SipHandler {
    
    /**
     * Bean 名称
     */
    String value() default "";
}
