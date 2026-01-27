package com.sip.server;

import com.sip.codec.*;
import com.sip.config.SipProperties;
import com.sip.core.SIPMessage;
import com.sip.core.SIPRequest;
import com.sip.core.SIPResponse;
import com.sip.event.*;
import com.sip.handler.SipChannelHandler;
import com.sip.handler.SipUdpHandler;
import com.sip.handler.SipWebSocketHandler;
import io.netty.bootstrap.Bootstrap;
import io.netty.bootstrap.ServerBootstrap;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.*;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.DatagramPacket;
import io.netty.channel.socket.SocketChannel;
import io.netty.channel.socket.nio.NioDatagramChannel;
import io.netty.channel.socket.nio.NioServerSocketChannel;
import io.netty.handler.codec.http.HttpObjectAggregator;
import io.netty.handler.codec.http.HttpServerCodec;
import io.netty.handler.codec.http.websocketx.WebSocketServerProtocolHandler;
import io.netty.handler.timeout.IdleStateHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;

import jakarta.annotation.PreDestroy;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * SIP 服务器
 * <p>
 * 基于 Netty 的高性能 SIP 服务器，支持 UDP、TCP 和 WebSocket 传输
 * </p>
 */
public class SipServer {
    
    private static final Logger logger = LoggerFactory.getLogger(SipServer.class);
    
    private final SipProperties properties;
    private final ApplicationEventPublisher eventPublisher;
    private final SipMessageProcessor messageProcessor;
    
    private EventLoopGroup bossGroup;
    private EventLoopGroup workerGroup;
    private Channel udpChannel;
    private Channel tcpChannel;
    private Channel wsChannel;
    
    private final Map<String, Channel> tcpConnections = new ConcurrentHashMap<>();
    private final Map<String, Channel> wsConnections = new ConcurrentHashMap<>();
    
    private volatile boolean running = false;
    
    public SipServer(SipProperties properties, 
                     ApplicationEventPublisher eventPublisher,
                     SipMessageProcessor messageProcessor) {
        this.properties = properties;
        this.eventPublisher = eventPublisher;
        this.messageProcessor = messageProcessor;
    }
    
    /**
     * 启动 SIP 服务器
     */
    public CompletableFuture<Void> start() {
        if (running) {
            return CompletableFuture.completedFuture(null);
        }
        
        CompletableFuture<Void> future = new CompletableFuture<>();
        
        publishEvent(SipServerEvent.Type.STARTING, "SIP server is starting...");
        
        int bossThreads = properties.getServer().getBossThreads();
        int workerThreads = properties.getServer().getWorkerThreads();
        
        bossGroup = new NioEventLoopGroup(bossThreads);
        workerGroup = workerThreads > 0 ? 
            new NioEventLoopGroup(workerThreads) : 
            new NioEventLoopGroup();
        
        try {
            CompletableFuture<Void> allFutures = CompletableFuture.allOf(
                startUdpServer(),
                startTcpServer(),
                startWsServer()
            );
            
            allFutures.thenRun(() -> {
                running = true;
                publishEvent(SipServerEvent.Type.STARTED, "SIP server started successfully");
                future.complete(null);
            }).exceptionally(e -> {
                publishEvent(SipServerEvent.Type.ERROR, "Failed to start SIP server", (Throwable) e);
                stop();
                future.completeExceptionally(e);
                return null;
            });
            
        } catch (Exception e) {
            logger.error("Failed to start SIP server", e);
            publishEvent(SipServerEvent.Type.ERROR, "Failed to start SIP server", e);
            stop();
            future.completeExceptionally(e);
        }
        
        return future;
    }
    
    /**
     * 启动 UDP 服务器
     */
    private CompletableFuture<Void> startUdpServer() {
        CompletableFuture<Void> future = new CompletableFuture<>();
        
        if (!properties.getTransport().isUdpEnabled()) {
            logger.info("UDP transport is disabled");
            future.complete(null);
            return future;
        }
        
        Bootstrap bootstrap = new Bootstrap();
        bootstrap.group(workerGroup)
            .channel(NioDatagramChannel.class)
            .option(ChannelOption.SO_BROADCAST, true)
            .option(ChannelOption.SO_RCVBUF, properties.getTransport().getReceiveBufferSize())
            .option(ChannelOption.SO_SNDBUF, properties.getTransport().getSendBufferSize())
            .handler(new ChannelInitializer<NioDatagramChannel>() {
                @Override
                protected void initChannel(NioDatagramChannel ch) {
                    ch.pipeline()
                        .addLast("decoder", new SipDatagramDecoder())
                        .addLast("encoder", new SipDatagramEncoder())
                        .addLast("handler", new SipUdpHandler(SipServer.this, messageProcessor, eventPublisher));
                }
            });
        
        String host = properties.getServer().getHost();
        int port = properties.getServer().getUdpPort();
        
        bootstrap.bind(host, port).addListener((ChannelFuture f) -> {
            if (f.isSuccess()) {
                udpChannel = f.channel();
                logger.info("SIP UDP server started on {}:{}", host, port);
                future.complete(null);
            } else {
                logger.error("Failed to start SIP UDP server on {}:{}", host, port, f.cause());
                future.completeExceptionally(f.cause());
            }
        });
        
        return future;
    }
    
    /**
     * 启动 TCP 服务器
     */
    private CompletableFuture<Void> startTcpServer() {
        CompletableFuture<Void> future = new CompletableFuture<>();
        
        if (!properties.getTransport().isTcpEnabled()) {
            logger.info("TCP transport is disabled");
            future.complete(null);
            return future;
        }
        
        ServerBootstrap bootstrap = new ServerBootstrap();
        bootstrap.group(bossGroup, workerGroup)
            .channel(NioServerSocketChannel.class)
            .option(ChannelOption.SO_BACKLOG, 128)
            .option(ChannelOption.SO_REUSEADDR, true)
            .childOption(ChannelOption.SO_KEEPALIVE, properties.getTransport().isTcpKeepAlive())
            .childOption(ChannelOption.TCP_NODELAY, true)
            .childOption(ChannelOption.SO_RCVBUF, properties.getTransport().getReceiveBufferSize())
            .childOption(ChannelOption.SO_SNDBUF, properties.getTransport().getSendBufferSize())
            .childHandler(new ChannelInitializer<SocketChannel>() {
                @Override
                protected void initChannel(SocketChannel ch) {
                    long timeout = properties.getTransport().getTcpTimeout().toSeconds();
                    ch.pipeline()
                        .addLast("idle", new IdleStateHandler(timeout, timeout, timeout, TimeUnit.SECONDS))
                        .addLast("decoder", new SipMessageDecoder())
                        .addLast("encoder", new SipMessageEncoder())
                        .addLast("handler", new SipChannelHandler(SipServer.this, messageProcessor, eventPublisher, tcpConnections, "TCP"));
                }
            });
        
        String host = properties.getServer().getHost();
        int port = properties.getServer().getTcpPort();
        
        bootstrap.bind(host, port).addListener((ChannelFuture f) -> {
            if (f.isSuccess()) {
                tcpChannel = f.channel();
                logger.info("SIP TCP server started on {}:{}", host, port);
                future.complete(null);
            } else {
                logger.error("Failed to start SIP TCP server on {}:{}", host, port, f.cause());
                future.completeExceptionally(f.cause());
            }
        });
        
        return future;
    }
    
    /**
     * 启动 WebSocket 服务器
     */
    private CompletableFuture<Void> startWsServer() {
        CompletableFuture<Void> future = new CompletableFuture<>();
        
        if (!properties.getTransport().isWsEnabled()) {
            logger.info("WebSocket transport is disabled");
            future.complete(null);
            return future;
        }
        
        ServerBootstrap bootstrap = new ServerBootstrap();
        bootstrap.group(bossGroup, workerGroup)
            .channel(NioServerSocketChannel.class)
            .option(ChannelOption.SO_BACKLOG, 128)
            .childOption(ChannelOption.SO_KEEPALIVE, true)
            .childHandler(new ChannelInitializer<SocketChannel>() {
                @Override
                protected void initChannel(SocketChannel ch) {
                    ch.pipeline()
                        .addLast("http-codec", new HttpServerCodec())
                        .addLast("aggregator", new HttpObjectAggregator(65536))
                        .addLast("ws-protocol", new WebSocketServerProtocolHandler("/sip", "sip", true))
                        .addLast("sip-decoder", new SipWebSocketDecoder())
                        .addLast("sip-encoder", new SipWebSocketEncoder())
                        .addLast("handler", new SipWebSocketHandler(SipServer.this, messageProcessor, eventPublisher, wsConnections));
                }
            });
        
        String host = properties.getServer().getHost();
        int port = properties.getServer().getWsPort();
        
        bootstrap.bind(host, port).addListener((ChannelFuture f) -> {
            if (f.isSuccess()) {
                wsChannel = f.channel();
                logger.info("SIP WebSocket server started on {}:{}", host, port);
                future.complete(null);
            } else {
                logger.error("Failed to start SIP WebSocket server on {}:{}", host, port, f.cause());
                future.completeExceptionally(f.cause());
            }
        });
        
        return future;
    }
    
    /**
     * 停止 SIP 服务器
     */
    @PreDestroy
    public void stop() {
        if (!running && bossGroup == null) {
            return;
        }
        
        running = false;
        publishEvent(SipServerEvent.Type.STOPPING, "SIP server is stopping...");
        
        // 关闭所有通道
        if (udpChannel != null) {
            udpChannel.close().syncUninterruptibly();
        }
        if (tcpChannel != null) {
            tcpChannel.close().syncUninterruptibly();
        }
        if (wsChannel != null) {
            wsChannel.close().syncUninterruptibly();
        }
        
        // 关闭所有连接
        tcpConnections.values().forEach(Channel::close);
        tcpConnections.clear();
        wsConnections.values().forEach(Channel::close);
        wsConnections.clear();
        
        // 关闭事件循环组
        if (bossGroup != null) {
            bossGroup.shutdownGracefully(0, 5, TimeUnit.SECONDS).syncUninterruptibly();
        }
        if (workerGroup != null) {
            workerGroup.shutdownGracefully(0, 5, TimeUnit.SECONDS).syncUninterruptibly();
        }
        
        publishEvent(SipServerEvent.Type.STOPPED, "SIP server stopped");
        logger.info("SIP server stopped");
    }
    
    /**
     * 通过 UDP 发送消息
     */
    public void sendUdp(SIPMessage message, InetSocketAddress recipient) {
        if (udpChannel == null || !udpChannel.isActive()) {
            logger.error("UDP channel is not active");
            return;
        }
        
        SipDatagramEncoder.SipOutgoingDatagram datagram = 
            new SipDatagramEncoder.SipOutgoingDatagram(message, recipient);
        udpChannel.writeAndFlush(datagram).addListener((ChannelFuture f) -> {
            if (!f.isSuccess()) {
                logger.error("Failed to send UDP message to {}", recipient, f.cause());
            }
        });
    }
    
    /**
     * 通过 TCP 发送消息
     */
    public void sendTcp(SIPMessage message, InetSocketAddress recipient) {
        String key = recipient.toString();
        Channel channel = tcpConnections.get(key);
        
        if (channel != null && channel.isActive()) {
            channel.writeAndFlush(message).addListener((ChannelFuture f) -> {
                if (!f.isSuccess()) {
                    logger.error("Failed to send TCP message to {}", recipient, f.cause());
                }
            });
        } else {
            // 建立新连接
            connectTcp(recipient).thenAccept(ch -> {
                ch.writeAndFlush(message).addListener((ChannelFuture f) -> {
                    if (!f.isSuccess()) {
                        logger.error("Failed to send TCP message to {}", recipient, f.cause());
                    }
                });
            }).exceptionally(e -> {
                logger.error("Failed to connect TCP to {}", recipient, e);
                return null;
            });
        }
    }
    
    /**
     * 建立 TCP 连接
     */
    private CompletableFuture<Channel> connectTcp(InetSocketAddress address) {
        CompletableFuture<Channel> future = new CompletableFuture<>();
        
        Bootstrap bootstrap = new Bootstrap();
        bootstrap.group(workerGroup)
            .channel(io.netty.channel.socket.nio.NioSocketChannel.class)
            .option(ChannelOption.SO_KEEPALIVE, properties.getTransport().isTcpKeepAlive())
            .option(ChannelOption.TCP_NODELAY, true)
            .handler(new ChannelInitializer<SocketChannel>() {
                @Override
                protected void initChannel(SocketChannel ch) {
                    long timeout = properties.getTransport().getTcpTimeout().toSeconds();
                    ch.pipeline()
                        .addLast("idle", new IdleStateHandler(timeout, timeout, timeout, TimeUnit.SECONDS))
                        .addLast("decoder", new SipMessageDecoder())
                        .addLast("encoder", new SipMessageEncoder())
                        .addLast("handler", new SipChannelHandler(SipServer.this, messageProcessor, eventPublisher, tcpConnections, "TCP"));
                }
            });
        
        bootstrap.connect(address).addListener((ChannelFuture f) -> {
            if (f.isSuccess()) {
                Channel channel = f.channel();
                tcpConnections.put(address.toString(), channel);
                future.complete(channel);
                logger.info("TCP connection established to {}", address);
            } else {
                future.completeExceptionally(f.cause());
                logger.error("Failed to connect TCP to {}", address, f.cause());
            }
        });
        
        return future;
    }
    
    /**
     * 通过 WebSocket 发送消息
     */
    public void sendWs(SIPMessage message, String connectionId) {
        Channel channel = wsConnections.get(connectionId);
        
        if (channel != null && channel.isActive()) {
            channel.writeAndFlush(message).addListener((ChannelFuture f) -> {
                if (!f.isSuccess()) {
                    logger.error("Failed to send WebSocket message to {}", connectionId, f.cause());
                }
            });
        } else {
            logger.warn("WebSocket connection {} not found or inactive", connectionId);
        }
    }
    
    /**
     * 根据传输类型发送消息
     */
    public void send(SIPMessage message, InetSocketAddress recipient, String transport) {
        switch (transport.toUpperCase()) {
            case "UDP":
                sendUdp(message, recipient);
                break;
            case "TCP":
            case "TLS":
                sendTcp(message, recipient);
                break;
            case "WS":
            case "WSS":
                sendWs(message, recipient.toString());
                break;
            default:
                sendUdp(message, recipient);
        }
    }
    
    /**
     * 发布服务器事件
     */
    private void publishEvent(SipServerEvent.Type type, String message) {
        publishEvent(type, message, null);
    }
    
    private void publishEvent(SipServerEvent.Type type, String message, Throwable error) {
        if (eventPublisher != null) {
            eventPublisher.publishEvent(new SipServerEvent(this, type, message, error));
        }
    }
    
    /**
     * 检查服务器是否运行中
     */
    public boolean isRunning() {
        return running;
    }
    
    /**
     * 获取配置
     */
    public SipProperties getProperties() {
        return properties;
    }
    
    /**
     * 获取活跃的 TCP 连接数
     */
    public int getTcpConnectionCount() {
        return tcpConnections.size();
    }
    
    /**
     * 获取活跃的 WebSocket 连接数
     */
    public int getWsConnectionCount() {
        return wsConnections.size();
    }
}
