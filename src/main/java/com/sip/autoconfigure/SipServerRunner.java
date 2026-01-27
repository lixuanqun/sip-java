package com.sip.autoconfigure;

import com.sip.server.SipServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;

/**
 * SIP 服务器启动器
 * <p>
 * 在 Spring Boot 应用启动后自动启动 SIP 服务器
 * </p>
 */
@Order(100)
public class SipServerRunner implements CommandLineRunner {
    
    private static final Logger logger = LoggerFactory.getLogger(SipServerRunner.class);
    
    private final SipServer sipServer;
    
    public SipServerRunner(SipServer sipServer) {
        this.sipServer = sipServer;
    }
    
    @Override
    public void run(String... args) throws Exception {
        logger.info("Starting SIP server...");
        
        sipServer.start().exceptionally(e -> {
            logger.error("Failed to start SIP server", e);
            return null;
        });
    }
}
