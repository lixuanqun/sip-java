package com.sip.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * SIP 协议栈配置属性
 * <p>
 * 用于配置 SIP 服务器的各项参数，支持 Spring Boot application.yml/properties 配置
 * </p>
 * 
 * <pre>
 * 示例配置 (application.yml):
 * sip:
 *   server:
 *     enabled: true
 *     host: 0.0.0.0
 *     udp-port: 5060
 *     tcp-port: 5060
 *     ws-port: 5066
 *   transport:
 *     udp-enabled: true
 *     tcp-enabled: true
 *     ws-enabled: false
 *   transaction:
 *     timeout: 32s
 *     cleanup-interval: 30s
 * </pre>
 */
@ConfigurationProperties(prefix = "sip")
public class SipProperties {
    
    /**
     * 服务器配置
     */
    private Server server = new Server();
    
    /**
     * 传输层配置
     */
    private Transport transport = new Transport();
    
    /**
     * 事务层配置
     */
    private Transaction transaction = new Transaction();
    
    /**
     * 用户代理配置
     */
    private UserAgent userAgent = new UserAgent();
    
    /**
     * 安全配置
     */
    private Security security = new Security();
    
    public Server getServer() {
        return server;
    }
    
    public void setServer(Server server) {
        this.server = server;
    }
    
    public Transport getTransport() {
        return transport;
    }
    
    public void setTransport(Transport transport) {
        this.transport = transport;
    }
    
    public Transaction getTransaction() {
        return transaction;
    }
    
    public void setTransaction(Transaction transaction) {
        this.transaction = transaction;
    }
    
    public UserAgent getUserAgent() {
        return userAgent;
    }
    
    public void setUserAgent(UserAgent userAgent) {
        this.userAgent = userAgent;
    }
    
    public Security getSecurity() {
        return security;
    }
    
    public void setSecurity(Security security) {
        this.security = security;
    }
    
    /**
     * 服务器配置
     */
    public static class Server {
        /**
         * 是否启用 SIP 服务器
         */
        private boolean enabled = true;
        
        /**
         * 绑定地址
         */
        private String host = "0.0.0.0";
        
        /**
         * UDP 端口
         */
        private int udpPort = 5060;
        
        /**
         * TCP 端口
         */
        private int tcpPort = 5060;
        
        /**
         * WebSocket 端口
         */
        private int wsPort = 5066;
        
        /**
         * TLS 端口
         */
        private int tlsPort = 5061;
        
        /**
         * 服务器域名
         */
        private String domain = "localhost";
        
        /**
         * Boss 线程数（Netty）
         */
        private int bossThreads = 1;
        
        /**
         * Worker 线程数（Netty）
         */
        private int workerThreads = 0; // 0 = 使用默认值 (CPU核心数 * 2)
        
        public boolean isEnabled() {
            return enabled;
        }
        
        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }
        
        public String getHost() {
            return host;
        }
        
        public void setHost(String host) {
            this.host = host;
        }
        
        public int getUdpPort() {
            return udpPort;
        }
        
        public void setUdpPort(int udpPort) {
            this.udpPort = udpPort;
        }
        
        public int getTcpPort() {
            return tcpPort;
        }
        
        public void setTcpPort(int tcpPort) {
            this.tcpPort = tcpPort;
        }
        
        public int getWsPort() {
            return wsPort;
        }
        
        public void setWsPort(int wsPort) {
            this.wsPort = wsPort;
        }
        
        public int getTlsPort() {
            return tlsPort;
        }
        
        public void setTlsPort(int tlsPort) {
            this.tlsPort = tlsPort;
        }
        
        public String getDomain() {
            return domain;
        }
        
        public void setDomain(String domain) {
            this.domain = domain;
        }
        
        public int getBossThreads() {
            return bossThreads;
        }
        
        public void setBossThreads(int bossThreads) {
            this.bossThreads = bossThreads;
        }
        
        public int getWorkerThreads() {
            return workerThreads;
        }
        
        public void setWorkerThreads(int workerThreads) {
            this.workerThreads = workerThreads;
        }
    }
    
    /**
     * 传输层配置
     */
    public static class Transport {
        /**
         * 是否启用 UDP
         */
        private boolean udpEnabled = true;
        
        /**
         * 是否启用 TCP
         */
        private boolean tcpEnabled = true;
        
        /**
         * 是否启用 WebSocket
         */
        private boolean wsEnabled = false;
        
        /**
         * 是否启用 TLS
         */
        private boolean tlsEnabled = false;
        
        /**
         * TCP 连接保活
         */
        private boolean tcpKeepAlive = true;
        
        /**
         * TCP 超时
         */
        private Duration tcpTimeout = Duration.ofSeconds(30);
        
        /**
         * 接收缓冲区大小
         */
        private int receiveBufferSize = 65536;
        
        /**
         * 发送缓冲区大小
         */
        private int sendBufferSize = 65536;
        
        public boolean isUdpEnabled() {
            return udpEnabled;
        }
        
        public void setUdpEnabled(boolean udpEnabled) {
            this.udpEnabled = udpEnabled;
        }
        
        public boolean isTcpEnabled() {
            return tcpEnabled;
        }
        
        public void setTcpEnabled(boolean tcpEnabled) {
            this.tcpEnabled = tcpEnabled;
        }
        
        public boolean isWsEnabled() {
            return wsEnabled;
        }
        
        public void setWsEnabled(boolean wsEnabled) {
            this.wsEnabled = wsEnabled;
        }
        
        public boolean isTlsEnabled() {
            return tlsEnabled;
        }
        
        public void setTlsEnabled(boolean tlsEnabled) {
            this.tlsEnabled = tlsEnabled;
        }
        
        public boolean isTcpKeepAlive() {
            return tcpKeepAlive;
        }
        
        public void setTcpKeepAlive(boolean tcpKeepAlive) {
            this.tcpKeepAlive = tcpKeepAlive;
        }
        
        public Duration getTcpTimeout() {
            return tcpTimeout;
        }
        
        public void setTcpTimeout(Duration tcpTimeout) {
            this.tcpTimeout = tcpTimeout;
        }
        
        public int getReceiveBufferSize() {
            return receiveBufferSize;
        }
        
        public void setReceiveBufferSize(int receiveBufferSize) {
            this.receiveBufferSize = receiveBufferSize;
        }
        
        public int getSendBufferSize() {
            return sendBufferSize;
        }
        
        public void setSendBufferSize(int sendBufferSize) {
            this.sendBufferSize = sendBufferSize;
        }
    }
    
    /**
     * 事务层配置
     */
    public static class Transaction {
        /**
         * 事务超时时间
         */
        private Duration timeout = Duration.ofSeconds(32);
        
        /**
         * 清理间隔
         */
        private Duration cleanupInterval = Duration.ofSeconds(30);
        
        /**
         * 最大重传次数
         */
        private int maxRetransmits = 7;
        
        /**
         * T1 定时器（RTT 估计）
         */
        private Duration t1 = Duration.ofMillis(500);
        
        /**
         * T2 定时器（最大重传间隔）
         */
        private Duration t2 = Duration.ofSeconds(4);
        
        /**
         * T4 定时器（消息传输最大持续时间）
         */
        private Duration t4 = Duration.ofSeconds(5);
        
        public Duration getTimeout() {
            return timeout;
        }
        
        public void setTimeout(Duration timeout) {
            this.timeout = timeout;
        }
        
        public Duration getCleanupInterval() {
            return cleanupInterval;
        }
        
        public void setCleanupInterval(Duration cleanupInterval) {
            this.cleanupInterval = cleanupInterval;
        }
        
        public int getMaxRetransmits() {
            return maxRetransmits;
        }
        
        public void setMaxRetransmits(int maxRetransmits) {
            this.maxRetransmits = maxRetransmits;
        }
        
        public Duration getT1() {
            return t1;
        }
        
        public void setT1(Duration t1) {
            this.t1 = t1;
        }
        
        public Duration getT2() {
            return t2;
        }
        
        public void setT2(Duration t2) {
            this.t2 = t2;
        }
        
        public Duration getT4() {
            return t4;
        }
        
        public void setT4(Duration t4) {
            this.t4 = t4;
        }
    }
    
    /**
     * 用户代理配置
     */
    public static class UserAgent {
        /**
         * 用户代理名称
         */
        private String name = "SIP-Netty-SpringBoot/1.0";
        
        /**
         * 最大转发次数
         */
        private int maxForwards = 70;
        
        /**
         * 会话过期时间
         */
        private Duration sessionExpires = Duration.ofMinutes(30);
        
        /**
         * 注册过期时间
         */
        private Duration registerExpires = Duration.ofHours(1);
        
        public String getName() {
            return name;
        }
        
        public void setName(String name) {
            this.name = name;
        }
        
        public int getMaxForwards() {
            return maxForwards;
        }
        
        public void setMaxForwards(int maxForwards) {
            this.maxForwards = maxForwards;
        }
        
        public Duration getSessionExpires() {
            return sessionExpires;
        }
        
        public void setSessionExpires(Duration sessionExpires) {
            this.sessionExpires = sessionExpires;
        }
        
        public Duration getRegisterExpires() {
            return registerExpires;
        }
        
        public void setRegisterExpires(Duration registerExpires) {
            this.registerExpires = registerExpires;
        }
    }
    
    /**
     * 安全配置
     */
    public static class Security {
        /**
         * 是否启用认证
         */
        private boolean authEnabled = false;
        
        /**
         * 认证域
         */
        private String realm = "sip.local";
        
        /**
         * TLS 密钥库路径
         */
        private String keyStorePath;
        
        /**
         * TLS 密钥库密码
         */
        private String keyStorePassword;
        
        /**
         * TLS 信任库路径
         */
        private String trustStorePath;
        
        /**
         * TLS 信任库密码
         */
        private String trustStorePassword;
        
        /**
         * 允许的客户端 IP 列表（空表示允许所有）
         */
        private List<String> allowedClients = new ArrayList<>();
        
        public boolean isAuthEnabled() {
            return authEnabled;
        }
        
        public void setAuthEnabled(boolean authEnabled) {
            this.authEnabled = authEnabled;
        }
        
        public String getRealm() {
            return realm;
        }
        
        public void setRealm(String realm) {
            this.realm = realm;
        }
        
        public String getKeyStorePath() {
            return keyStorePath;
        }
        
        public void setKeyStorePath(String keyStorePath) {
            this.keyStorePath = keyStorePath;
        }
        
        public String getKeyStorePassword() {
            return keyStorePassword;
        }
        
        public void setKeyStorePassword(String keyStorePassword) {
            this.keyStorePassword = keyStorePassword;
        }
        
        public String getTrustStorePath() {
            return trustStorePath;
        }
        
        public void setTrustStorePath(String trustStorePath) {
            this.trustStorePath = trustStorePath;
        }
        
        public String getTrustStorePassword() {
            return trustStorePassword;
        }
        
        public void setTrustStorePassword(String trustStorePassword) {
            this.trustStorePassword = trustStorePassword;
        }
        
        public List<String> getAllowedClients() {
            return allowedClients;
        }
        
        public void setAllowedClients(List<String> allowedClients) {
            this.allowedClients = allowedClients;
        }
    }
}
