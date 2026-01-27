package com.sip.annotation;

import com.sip.autoconfigure.SipAutoConfiguration;
import org.springframework.context.annotation.Import;

import java.lang.annotation.*;

/**
 * 启用 SIP 服务器
 * <p>
 * 在 Spring Boot 主类上使用此注解以启用 SIP 服务器功能
 * </p>
 * 
 * <pre>
 * 使用示例:
 * {@code
 * @SpringBootApplication
 * @EnableSipServer
 * public class MyApplication {
 *     public static void main(String[] args) {
 *         SpringApplication.run(MyApplication.class, args);
 *     }
 * }
 * }
 * </pre>
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@Import(SipAutoConfiguration.class)
public @interface EnableSipServer {
}
