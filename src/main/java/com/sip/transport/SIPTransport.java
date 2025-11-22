package com.sip.transport;

import com.sip.core.SIPMessage;
import io.netty.bootstrap.Bootstrap;
import io.netty.bootstrap.ServerBootstrap;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.*;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.DatagramChannel;
import io.netty.channel.socket.DatagramPacket;
import io.netty.channel.socket.nio.NioDatagramChannel;
import io.netty.channel.socket.nio.NioServerSocketChannel;
import io.netty.channel.socket.nio.NioSocketChannel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * SIP 传输层（基于 Netty）
 */
public class SIPTransport {
    private static final Logger logger = LoggerFactory.getLogger(SIPTransport.class);
    
    private EventLoopGroup bossGroup;
    private EventLoopGroup workerGroup;
    private Channel udpChannel;
    private Channel tcpServerChannel;
    private final ConcurrentHashMap<String, Channel> tcpChannels = new ConcurrentHashMap<>();
    
    private SIPMessageHandler messageHandler;
    private int udpPort = 5060;
    private int tcpPort = 5060;
    private String bindAddress = "0.0.0.0";
    
    /**
     * 设置消息处理器
     */
    public void setMessageHandler(SIPMessageHandler messageHandler) {
        this.messageHandler = messageHandler;
    }
    
    /**
     * 启动 UDP 传输
     */
    public CompletableFuture<Void> startUDP(int port) {
        this.udpPort = port;
        CompletableFuture<Void> future = new CompletableFuture<>();
        
        bossGroup = new NioEventLoopGroup(1);
        Bootstrap bootstrap = new Bootstrap();
        bootstrap.group(bossGroup)
                .channel(NioDatagramChannel.class)
                .option(ChannelOption.SO_BROADCAST, true)
                .handler(new ChannelInitializer<DatagramChannel>() {
                    @Override
                    protected void initChannel(DatagramChannel ch) {
                        ch.pipeline().addLast(new SIPUDPHandler(messageHandler));
                    }
                });
        
        try {
            udpChannel = bootstrap.bind(bindAddress, port).sync().channel();
            logger.info("SIP UDP transport started on {}:{}", bindAddress, port);
            future.complete(null);
        } catch (Exception e) {
            logger.error("Failed to start UDP transport", e);
            future.completeExceptionally(e);
        }
        
        return future;
    }
    
    /**
     * 启动 TCP 传输
     */
    public CompletableFuture<Void> startTCP(int port) {
        this.tcpPort = port;
        CompletableFuture<Void> future = new CompletableFuture<>();
        
        bossGroup = new NioEventLoopGroup(1);
        workerGroup = new NioEventLoopGroup();
        
        ServerBootstrap bootstrap = new ServerBootstrap();
        bootstrap.group(bossGroup, workerGroup)
                .channel(NioServerSocketChannel.class)
                .option(ChannelOption.SO_BACKLOG, 128)
                .childOption(ChannelOption.SO_KEEPALIVE, true)
                .childHandler(new ChannelInitializer<NioSocketChannel>() {
                    @Override
                    protected void initChannel(NioSocketChannel ch) {
                        ch.pipeline().addLast(new SIPTCPHandler(messageHandler, tcpChannels));
                    }
                });
        
        try {
            tcpServerChannel = bootstrap.bind(bindAddress, port).sync().channel();
            logger.info("SIP TCP transport started on {}:{}", bindAddress, port);
            future.complete(null);
        } catch (Exception e) {
            logger.error("Failed to start TCP transport", e);
            future.completeExceptionally(e);
        }
        
        return future;
    }
    
    /**
     * 通过 UDP 发送消息
     */
    public void sendUDP(SIPMessage message, InetSocketAddress address) {
        if (udpChannel == null || !udpChannel.isActive()) {
            logger.error("UDP channel is not active");
            return;
        }
        
        String messageStr = message.toByteString();
        ByteBuf buf = Unpooled.copiedBuffer(messageStr, StandardCharsets.UTF_8);
        DatagramPacket packet = new DatagramPacket(buf, address);
        
        udpChannel.writeAndFlush(packet).addListener((ChannelFuture future) -> {
            if (future.isSuccess()) {
                logger.debug("SIP message sent via UDP to {}", address);
            } else {
                logger.error("Failed to send SIP message via UDP", future.cause());
            }
        });
    }
    
    /**
     * 通过 TCP 发送消息
     */
    public void sendTCP(SIPMessage message, InetSocketAddress address) {
        String key = address.toString();
        Channel channel = tcpChannels.get(key);
        
        if (channel == null || !channel.isActive()) {
            // 创建新的 TCP 连接
            connectTCP(address).thenAccept(ch -> {
                sendTCP(message, ch);
            });
        } else {
            sendTCP(message, channel);
        }
    }
    
    private void sendTCP(SIPMessage message, Channel channel) {
        String messageStr = message.toByteString();
        ByteBuf buf = Unpooled.copiedBuffer(messageStr, StandardCharsets.UTF_8);
        
        channel.writeAndFlush(buf).addListener((ChannelFuture future) -> {
            if (future.isSuccess()) {
                logger.debug("SIP message sent via TCP");
            } else {
                logger.error("Failed to send SIP message via TCP", future.cause());
            }
        });
    }
    
    private CompletableFuture<Channel> connectTCP(InetSocketAddress address) {
        CompletableFuture<Channel> future = new CompletableFuture<>();
        
        Bootstrap bootstrap = new Bootstrap();
        bootstrap.group(workerGroup != null ? workerGroup : new NioEventLoopGroup())
                .channel(NioSocketChannel.class)
                .option(ChannelOption.SO_KEEPALIVE, true)
                .handler(new ChannelInitializer<NioSocketChannel>() {
                    @Override
                    protected void initChannel(NioSocketChannel ch) {
                        ch.pipeline().addLast(new SIPTCPHandler(messageHandler, tcpChannels));
                    }
                });
        
        bootstrap.connect(address).addListener((ChannelFuture channelFuture) -> {
            if (channelFuture.isSuccess()) {
                Channel channel = channelFuture.channel();
                tcpChannels.put(address.toString(), channel);
                future.complete(channel);
                logger.info("TCP connection established to {}", address);
            } else {
                future.completeExceptionally(channelFuture.cause());
                logger.error("Failed to connect TCP to {}", address, channelFuture.cause());
            }
        });
        
        return future;
    }
    
    /**
     * 停止传输
     */
    public void stop() {
        if (udpChannel != null) {
            udpChannel.close();
        }
        if (tcpServerChannel != null) {
            tcpServerChannel.close();
        }
        tcpChannels.values().forEach(Channel::close);
        tcpChannels.clear();
        
        if (bossGroup != null) {
            bossGroup.shutdownGracefully();
        }
        if (workerGroup != null) {
            workerGroup.shutdownGracefully();
        }
        
        logger.info("SIP transport stopped");
    }
    
    /**
     * SIP 消息处理器接口
     */
    public interface SIPMessageHandler {
        void handleMessage(SIPMessage message, InetSocketAddress remoteAddress, String transport);
    }
}

