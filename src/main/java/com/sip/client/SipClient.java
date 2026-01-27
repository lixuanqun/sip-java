package com.sip.client;

import com.sip.codec.SipDatagramDecoder;
import com.sip.codec.SipDatagramEncoder;
import com.sip.codec.SipMessageDecoder;
import com.sip.codec.SipMessageEncoder;
import com.sip.config.SipProperties;
import com.sip.core.SIPMessage;
import com.sip.core.SIPRequest;
import com.sip.core.SIPResponse;
import com.sip.event.SipRequestEvent;
import com.sip.event.SipResponseEvent;
import com.sip.handler.SipUdpHandler;
import com.sip.server.SipMessageProcessor;
import com.sip.transaction.SIPTransaction;
import com.sip.transaction.SIPTransactionManager;
import io.netty.bootstrap.Bootstrap;
import io.netty.channel.*;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.DatagramChannel;
import io.netty.channel.socket.SocketChannel;
import io.netty.channel.socket.nio.NioDatagramChannel;
import io.netty.channel.socket.nio.NioSocketChannel;
import io.netty.handler.timeout.IdleStateHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;

import jakarta.annotation.PreDestroy;
import java.net.InetSocketAddress;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * SIP 客户端
 * <p>
 * 用于发起 SIP 请求的客户端组件
 * </p>
 * 
 * <pre>
 * 使用示例:
 * {@code
 * @Autowired
 * private SipClient sipClient;
 * 
 * public void makeCall() {
 *     CompletableFuture<SIPResponse> future = sipClient.sendInvite(
 *         "sip:callee@example.com",
 *         "sip:caller@example.com",
 *         null // SDP body
 *     );
 *     
 *     future.thenAccept(response -> {
 *         if (response.isSuccess()) {
 *             System.out.println("Call connected!");
 *         }
 *     });
 * }
 * }
 * </pre>
 */
public class SipClient {
    
    private static final Logger logger = LoggerFactory.getLogger(SipClient.class);
    
    private final SipProperties properties;
    private final ApplicationEventPublisher eventPublisher;
    private final SIPTransactionManager transactionManager;
    
    private EventLoopGroup workerGroup;
    private Channel udpChannel;
    private final Map<String, Channel> tcpConnections = new ConcurrentHashMap<>();
    
    private String localHost = "127.0.0.1";
    private int localPort = 5060;
    private volatile boolean running = false;
    
    public SipClient(SipProperties properties, ApplicationEventPublisher eventPublisher) {
        this.properties = properties;
        this.eventPublisher = eventPublisher;
        this.transactionManager = new SIPTransactionManager();
    }
    
    /**
     * 初始化客户端
     */
    public CompletableFuture<Void> start() {
        return start(localHost, 0); // 使用随机端口
    }
    
    /**
     * 初始化客户端
     * 
     * @param host 本地地址
     * @param port 本地端口（0 表示随机端口）
     */
    public CompletableFuture<Void> start(String host, int port) {
        if (running) {
            return CompletableFuture.completedFuture(null);
        }
        
        this.localHost = host;
        this.localPort = port;
        
        CompletableFuture<Void> future = new CompletableFuture<>();
        
        workerGroup = new NioEventLoopGroup();
        
        // 初始化 UDP 通道
        Bootstrap bootstrap = new Bootstrap();
        bootstrap.group(workerGroup)
            .channel(NioDatagramChannel.class)
            .option(ChannelOption.SO_BROADCAST, true)
            .handler(new ChannelInitializer<DatagramChannel>() {
                @Override
                protected void initChannel(DatagramChannel ch) {
                    ch.pipeline()
                        .addLast("decoder", new SipDatagramDecoder())
                        .addLast("encoder", new SipDatagramEncoder())
                        .addLast("handler", new ClientUdpHandler());
                }
            });
        
        bootstrap.bind(host, port).addListener((ChannelFuture f) -> {
            if (f.isSuccess()) {
                udpChannel = f.channel();
                InetSocketAddress addr = (InetSocketAddress) udpChannel.localAddress();
                this.localPort = addr.getPort();
                this.localHost = host.equals("0.0.0.0") ? getLocalIp() : host;
                running = true;
                logger.info("SIP client started on {}:{}", this.localHost, this.localPort);
                future.complete(null);
            } else {
                future.completeExceptionally(f.cause());
            }
        });
        
        return future;
    }
    
    /**
     * 停止客户端
     */
    @PreDestroy
    public void stop() {
        running = false;
        
        if (udpChannel != null) {
            udpChannel.close();
        }
        
        tcpConnections.values().forEach(Channel::close);
        tcpConnections.clear();
        
        if (workerGroup != null) {
            workerGroup.shutdownGracefully(0, 5, TimeUnit.SECONDS);
        }
        
        transactionManager.shutdown();
        
        logger.info("SIP client stopped");
    }
    
    /**
     * 发送 REGISTER 请求
     */
    public CompletableFuture<SIPResponse> sendRegister(String registrarUri, String aor, int expires) {
        SIPRequest request = createRequest("REGISTER", registrarUri);
        request.setHeader("To", "<" + aor + ">");
        request.setHeader("From", "<" + aor + ">;tag=" + generateTag());
        request.setHeader("Expires", String.valueOf(expires));
        return sendRequest(request);
    }
    
    /**
     * 发送 INVITE 请求
     */
    public CompletableFuture<SIPResponse> sendInvite(String toUri, String fromUri, byte[] sdpBody) {
        SIPRequest request = createRequest("INVITE", toUri);
        request.setHeader("To", "<" + toUri + ">");
        request.setHeader("From", "<" + fromUri + ">;tag=" + generateTag());
        
        if (sdpBody != null && sdpBody.length > 0) {
            request.setBody(sdpBody);
            request.setHeader("Content-Type", "application/sdp");
            request.setHeader("Content-Length", String.valueOf(sdpBody.length));
        }
        
        return sendRequest(request);
    }
    
    /**
     * 发送 BYE 请求
     */
    public CompletableFuture<SIPResponse> sendBye(String toUri, String fromUri, String callId, String toTag, String fromTag, int cseq) {
        SIPRequest request = createRequest("BYE", toUri);
        request.setHeader("To", "<" + toUri + ">;tag=" + toTag);
        request.setHeader("From", "<" + fromUri + ">;tag=" + fromTag);
        request.setHeader("Call-ID", callId);
        request.setHeader("CSeq", cseq + " BYE");
        return sendRequest(request);
    }
    
    /**
     * 发送 ACK 请求
     */
    public void sendAck(String toUri, String fromUri, String callId, String toTag, String fromTag, int cseq) {
        SIPRequest request = createRequest("ACK", toUri);
        request.setHeader("To", "<" + toUri + ">;tag=" + toTag);
        request.setHeader("From", "<" + fromUri + ">;tag=" + fromTag);
        request.setHeader("Call-ID", callId);
        request.setHeader("CSeq", cseq + " ACK");
        
        InetSocketAddress address = parseAddress(toUri);
        sendUdp(request, address);
    }
    
    /**
     * 发送 CANCEL 请求
     */
    public CompletableFuture<SIPResponse> sendCancel(String toUri, String fromUri, String callId, String toTag, String fromTag, int cseq) {
        SIPRequest request = createRequest("CANCEL", toUri);
        request.setHeader("To", "<" + toUri + ">" + (toTag != null ? ";tag=" + toTag : ""));
        request.setHeader("From", "<" + fromUri + ">;tag=" + fromTag);
        request.setHeader("Call-ID", callId);
        request.setHeader("CSeq", cseq + " CANCEL");
        return sendRequest(request);
    }
    
    /**
     * 发送 OPTIONS 请求
     */
    public CompletableFuture<SIPResponse> sendOptions(String uri) {
        SIPRequest request = createRequest("OPTIONS", uri);
        request.setHeader("To", "<" + uri + ">");
        request.setHeader("From", "<sip:" + localHost + ":" + localPort + ">;tag=" + generateTag());
        return sendRequest(request);
    }
    
    /**
     * 发送 MESSAGE 请求
     */
    public CompletableFuture<SIPResponse> sendMessage(String toUri, String fromUri, String contentType, byte[] body) {
        SIPRequest request = createRequest("MESSAGE", toUri);
        request.setHeader("To", "<" + toUri + ">");
        request.setHeader("From", "<" + fromUri + ">;tag=" + generateTag());
        
        if (body != null && body.length > 0) {
            request.setBody(body);
            request.setHeader("Content-Type", contentType);
            request.setHeader("Content-Length", String.valueOf(body.length));
        }
        
        return sendRequest(request);
    }
    
    /**
     * 发送 SUBSCRIBE 请求
     */
    public CompletableFuture<SIPResponse> sendSubscribe(String toUri, String fromUri, String event, int expires) {
        SIPRequest request = createRequest("SUBSCRIBE", toUri);
        request.setHeader("To", "<" + toUri + ">");
        request.setHeader("From", "<" + fromUri + ">;tag=" + generateTag());
        request.setHeader("Event", event);
        request.setHeader("Expires", String.valueOf(expires));
        return sendRequest(request);
    }
    
    /**
     * 发送自定义请求
     */
    public CompletableFuture<SIPResponse> sendRequest(SIPRequest request) {
        CompletableFuture<SIPResponse> future = new CompletableFuture<>();
        
        // 解析目标地址
        InetSocketAddress address = parseAddress(request.getRequestUri());
        
        // 创建事务
        SIPTransaction transaction = transactionManager.createClientTransaction(request, address, "UDP");
        
        // 发送请求
        sendUdp(request, address);
        
        // 设置超时
        long timeout = properties.getTransaction().getTimeout().toMillis();
        transaction.getResponseFuture()
            .orTimeout(timeout, TimeUnit.MILLISECONDS)
            .thenAccept(response -> {
                future.complete(response);
                transactionManager.removeTransaction(transaction);
            })
            .exceptionally(e -> {
                future.completeExceptionally(e);
                transactionManager.removeTransaction(transaction);
                return null;
            });
        
        return future;
    }
    
    /**
     * 创建 SIP 请求
     */
    private SIPRequest createRequest(String method, String requestUri) {
        SIPRequest request = new SIPRequest(method, requestUri);
        
        // Call-ID
        request.setHeader("Call-ID", generateCallId());
        
        // CSeq
        request.setHeader("CSeq", new Random().nextInt(1000) + 1 + " " + method);
        
        // Via
        String branch = "z9hG4bK" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        request.setHeader("Via", "SIP/2.0/UDP " + localHost + ":" + localPort + ";branch=" + branch + ";rport");
        
        // Contact
        request.setHeader("Contact", "<sip:" + localHost + ":" + localPort + ">");
        
        // Max-Forwards
        request.setHeader("Max-Forwards", String.valueOf(properties.getUserAgent().getMaxForwards()));
        
        // User-Agent
        request.setHeader("User-Agent", properties.getUserAgent().getName());
        
        // Content-Length
        request.setHeader("Content-Length", "0");
        
        return request;
    }
    
    /**
     * 通过 UDP 发送消息
     */
    private void sendUdp(SIPMessage message, InetSocketAddress address) {
        if (udpChannel == null || !udpChannel.isActive()) {
            logger.error("UDP channel is not active");
            return;
        }
        
        SipDatagramEncoder.SipOutgoingDatagram datagram = 
            new SipDatagramEncoder.SipOutgoingDatagram(message, address);
        udpChannel.writeAndFlush(datagram);
    }
    
    /**
     * 生成 Call-ID
     */
    private String generateCallId() {
        return UUID.randomUUID().toString().replace("-", "") + "@" + localHost;
    }
    
    /**
     * 生成 tag
     */
    private String generateTag() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 8);
    }
    
    /**
     * 解析地址
     */
    private InetSocketAddress parseAddress(String uri) {
        try {
            String addr = uri;
            if (addr.contains("<")) {
                addr = addr.substring(addr.indexOf("<") + 1);
            }
            if (addr.contains(">")) {
                addr = addr.substring(0, addr.indexOf(">"));
            }
            if (addr.startsWith("sip:")) {
                addr = addr.substring(4);
            }
            if (addr.startsWith("sips:")) {
                addr = addr.substring(5);
            }
            
            // 移除用户部分
            if (addr.contains("@")) {
                addr = addr.substring(addr.indexOf("@") + 1);
            }
            
            // 移除参数
            if (addr.contains(";")) {
                addr = addr.substring(0, addr.indexOf(";"));
            }
            
            String host = addr;
            int port = 5060;
            
            if (addr.contains(":")) {
                String[] parts = addr.split(":");
                host = parts[0];
                port = Integer.parseInt(parts[1]);
            }
            
            return new InetSocketAddress(host, port);
        } catch (Exception e) {
            logger.error("Failed to parse address: {}", uri, e);
            return new InetSocketAddress("127.0.0.1", 5060);
        }
    }
    
    /**
     * 获取本地 IP
     */
    private String getLocalIp() {
        try {
            return java.net.InetAddress.getLocalHost().getHostAddress();
        } catch (Exception e) {
            return "127.0.0.1";
        }
    }
    
    /**
     * 检查客户端是否运行中
     */
    public boolean isRunning() {
        return running;
    }
    
    /**
     * 获取本地地址
     */
    public String getLocalHost() {
        return localHost;
    }
    
    /**
     * 获取本地端口
     */
    public int getLocalPort() {
        return localPort;
    }
    
    /**
     * 客户端 UDP 处理器
     */
    private class ClientUdpHandler extends SimpleChannelInboundHandler<SipDatagramDecoder.SipDatagramMessage> {
        
        @Override
        protected void channelRead0(ChannelHandlerContext ctx, SipDatagramDecoder.SipDatagramMessage datagram) {
            InetSocketAddress remoteAddress = datagram.getSender();
            
            if (datagram.getMessage() instanceof SIPResponse) {
                SIPResponse response = (SIPResponse) datagram.getMessage();
                
                // 查找事务
                SIPTransaction transaction = transactionManager.findTransaction(response);
                if (transaction != null) {
                    transaction.setResponse(response);
                }
                
                // 发布事件
                if (eventPublisher != null) {
                    eventPublisher.publishEvent(new SipResponseEvent(this, response, remoteAddress, "UDP"));
                }
            } else if (datagram.getMessage() instanceof SIPRequest) {
                SIPRequest request = (SIPRequest) datagram.getMessage();
                
                // 发布事件
                if (eventPublisher != null) {
                    eventPublisher.publishEvent(new SipRequestEvent(this, request, remoteAddress, "UDP"));
                }
            }
        }
        
        @Override
        public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) {
            logger.error("Client UDP handler exception: {}", cause.getMessage());
        }
    }
}
