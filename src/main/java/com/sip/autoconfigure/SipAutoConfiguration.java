package com.sip.autoconfigure;

import com.sip.client.SipClient;
import com.sip.config.SipProperties;
import com.sip.server.DefaultSipMessageProcessor;
import com.sip.server.SipMessageProcessor;
import com.sip.server.SipServer;
import com.sip.transaction.SIPTransactionManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * SIP 自动配置
 * <p>
 * Spring Boot 自动配置类，用于自动装配 SIP 相关组件
 * </p>
 * 
 * <pre>
 * 配置示例 (application.yml):
 * sip:
 *   server:
 *     enabled: true
 *     host: 0.0.0.0
 *     udp-port: 5060
 *     tcp-port: 5060
 *   transport:
 *     udp-enabled: true
 *     tcp-enabled: true
 *     ws-enabled: false
 * </pre>
 */
@AutoConfiguration
@EnableConfigurationProperties(SipProperties.class)
@ConditionalOnProperty(prefix = "sip.server", name = "enabled", havingValue = "true", matchIfMissing = true)
public class SipAutoConfiguration {
    
    private static final Logger logger = LoggerFactory.getLogger(SipAutoConfiguration.class);
    
    /**
     * SIP 事务管理器
     */
    @Bean
    @ConditionalOnMissingBean
    public SIPTransactionManager sipTransactionManager() {
        logger.info("Creating SIP transaction manager");
        return new SIPTransactionManager();
    }
    
    /**
     * 默认 SIP 消息处理器
     * <p>
     * 如果用户没有自定义处理器，则使用默认处理器（发布事件）
     * </p>
     */
    @Bean
    @ConditionalOnMissingBean
    public SipMessageProcessor sipMessageProcessor(ApplicationEventPublisher eventPublisher) {
        logger.info("Creating default SIP message processor");
        return new DefaultSipMessageProcessor(eventPublisher);
    }
    
    /**
     * SIP 服务器
     */
    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnProperty(prefix = "sip.server", name = "enabled", havingValue = "true", matchIfMissing = true)
    public SipServer sipServer(SipProperties properties,
                               ApplicationEventPublisher eventPublisher,
                               SipMessageProcessor messageProcessor) {
        logger.info("Creating SIP server");
        return new SipServer(properties, eventPublisher, messageProcessor);
    }
    
    /**
     * SIP 客户端
     */
    @Bean
    @ConditionalOnMissingBean
    public SipClient sipClient(SipProperties properties, ApplicationEventPublisher eventPublisher) {
        logger.info("Creating SIP client");
        return new SipClient(properties, eventPublisher);
    }
    
    /**
     * SIP 服务器生命周期管理
     */
    @Configuration
    @ConditionalOnProperty(prefix = "sip.server", name = "enabled", havingValue = "true", matchIfMissing = true)
    static class SipServerLifecycle {
        
        @Bean
        public SipServerRunner sipServerRunner(SipServer sipServer) {
            return new SipServerRunner(sipServer);
        }
    }
}
