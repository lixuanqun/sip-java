package com.sip.transport;

import com.sip.core.SIPMessage;
import com.sip.parser.SIPParser;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.SimpleChannelInboundHandler;
import io.netty.channel.socket.DatagramPacket;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

/**
 * SIP UDP 处理器
 */
public class SIPUDPHandler extends SimpleChannelInboundHandler<DatagramPacket> {
    private static final Logger logger = LoggerFactory.getLogger(SIPUDPHandler.class);
    private final SIPTransport.SIPMessageHandler messageHandler;
    
    public SIPUDPHandler(SIPTransport.SIPMessageHandler messageHandler) {
        this.messageHandler = messageHandler;
    }
    
    @Override
    protected void channelRead0(ChannelHandlerContext ctx, DatagramPacket packet) {
        try {
            byte[] data = new byte[packet.content().readableBytes()];
            packet.content().readBytes(data);
            
            String messageStr = new String(data, StandardCharsets.UTF_8);
            logger.debug("Received UDP message from {}: {}", packet.sender(), messageStr);
            
            SIPMessage message = SIPParser.parse(data);
            InetSocketAddress remoteAddress = packet.sender();
            
            if (messageHandler != null) {
                messageHandler.handleMessage(message, remoteAddress, "UDP");
            }
        } catch (Exception e) {
            logger.error("Error processing UDP message", e);
        }
    }
    
    @Override
    public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) {
        logger.error("UDP handler exception", cause);
        ctx.close();
    }
}

