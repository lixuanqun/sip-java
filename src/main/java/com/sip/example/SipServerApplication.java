package com.sip.example;

import com.sip.annotation.EnableSipServer;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * SIP 服务器示例应用程序
 * <p>
 * 这是一个简单的 Spring Boot 应用程序，展示了如何启用和配置 SIP 服务器
 * </p>
 */
@SpringBootApplication
@EnableSipServer
public class SipServerApplication {
    
    public static void main(String[] args) {
        SpringApplication.run(SipServerApplication.class, args);
    }
}
