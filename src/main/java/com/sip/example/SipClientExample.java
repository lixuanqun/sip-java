package com.sip.example;

import com.sip.client.SipClient;
import com.sip.config.SipProperties;
import com.sip.core.SIPResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.concurrent.CompletableFuture;

/**
 * SIP 客户端示例
 * <p>
 * 展示了如何使用 SipClient 发送 SIP 请求
 * </p>
 * 
 * <p>
 * 使用方式：使用 profile "client" 启动应用程序
 * </p>
 * <pre>
 * java -jar sip-netty-spring-boot.jar --spring.profiles.active=client
 * </pre>
 */
@Component
@Profile("client")
public class SipClientExample implements CommandLineRunner {
    
    private static final Logger logger = LoggerFactory.getLogger(SipClientExample.class);
    
    @Autowired
    private SipClient sipClient;
    
    @Autowired
    private SipProperties properties;
    
    @Override
    public void run(String... args) throws Exception {
        // 启动客户端
        sipClient.start("0.0.0.0", 0).join();
        
        String serverHost = "127.0.0.1";
        int serverPort = properties.getServer().getUdpPort();
        
        logger.info("SIP 客户端示例启动，本地端口: {}", sipClient.getLocalPort());
        
        // 示例 1: 发送 OPTIONS 请求
        testOptions(serverHost, serverPort);
        
        // 示例 2: 发送 REGISTER 请求
        testRegister(serverHost, serverPort);
        
        // 示例 3: 发送 MESSAGE 请求
        testMessage(serverHost, serverPort);
    }
    
    /**
     * 测试 OPTIONS 请求
     */
    private void testOptions(String host, int port) {
        logger.info("=== 测试 OPTIONS ===");
        
        try {
            CompletableFuture<SIPResponse> future = sipClient.sendOptions("sip:" + host + ":" + port);
            SIPResponse response = future.get();
            
            logger.info("OPTIONS 响应: {} {}", response.getStatusCode(), response.getReasonPhrase());
            logger.info("Allow: {}", response.getHeader("Allow"));
        } catch (Exception e) {
            logger.error("OPTIONS 请求失败", e);
        }
    }
    
    /**
     * 测试 REGISTER 请求
     */
    private void testRegister(String host, int port) {
        logger.info("=== 测试 REGISTER ===");
        
        try {
            CompletableFuture<SIPResponse> future = sipClient.sendRegister(
                "sip:" + host + ":" + port,
                "sip:user@example.com",
                3600
            );
            SIPResponse response = future.get();
            
            logger.info("REGISTER 响应: {} {}", response.getStatusCode(), response.getReasonPhrase());
        } catch (Exception e) {
            logger.error("REGISTER 请求失败", e);
        }
    }
    
    /**
     * 测试 MESSAGE 请求
     */
    private void testMessage(String host, int port) {
        logger.info("=== 测试 MESSAGE ===");
        
        try {
            CompletableFuture<SIPResponse> future = sipClient.sendMessage(
                "sip:user@" + host + ":" + port,
                "sip:sender@example.com",
                "text/plain",
                "Hello, SIP World!".getBytes()
            );
            SIPResponse response = future.get();
            
            logger.info("MESSAGE 响应: {} {}", response.getStatusCode(), response.getReasonPhrase());
        } catch (Exception e) {
            logger.error("MESSAGE 请求失败", e);
        }
    }
}
