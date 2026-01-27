package com.sip.transport;

import com.sip.core.SIPMessage;
import com.sip.parser.SIPParser;
import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import io.netty.channel.Channel;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * SIP TCP 处理器
 */
public class SIPTCPHandler extends ChannelInboundHandlerAdapter {
    private static final Logger logger = LoggerFactory.getLogger(SIPTCPHandler.class);
    private final SIPTransport.SIPMessageHandler messageHandler;
    private final Map<String, io.netty.channel.Channel> tcpChannels;
    private final StringBuilder buffer = new StringBuilder();
    
    public SIPTCPHandler(SIPTransport.SIPMessageHandler messageHandler, Map<String, Channel> tcpChannels) {
        this.messageHandler = messageHandler;
        this.tcpChannels = tcpChannels;
    }
    
    @Override
    public void channelActive(ChannelHandlerContext ctx) {
        InetSocketAddress address = (InetSocketAddress) ctx.channel().remoteAddress();
        tcpChannels.put(address.toString(), ctx.channel());
        logger.info("TCP channel active: {}", address);
    }
    
    @Override
    public void channelRead(ChannelHandlerContext ctx, Object msg) {
        ByteBuf buf = (ByteBuf) msg;
        try {
            String data = buf.toString(StandardCharsets.UTF_8);
            buffer.append(data);
            
            // 尝试解析完整的 SIP 消息
            String bufferStr = buffer.toString();
            int emptyLineIndex = bufferStr.indexOf("\r\n\r\n");
            
            if (emptyLineIndex != -1) {
                // 找到消息结束位置
                int messageEnd = emptyLineIndex + 4;
                String messageStr = bufferStr.substring(0, messageEnd);
                
                // 检查是否有消息体
                String[] parts = messageStr.split("\r\n\r\n", 2);
                if (parts.length == 2) {
                    String headers = parts[0];
                    String body = parts[1];
                    
                    // 检查 Content-Length
                    int contentLength = getContentLength(headers);
                    if (contentLength > 0) {
                        int totalLength = messageEnd + contentLength;
                        if (bufferStr.length() >= totalLength) {
                            messageStr = bufferStr.substring(0, totalLength);
                            buffer.delete(0, totalLength);
                        } else {
                            // 消息体未完整接收，等待更多数据
                            return;
                        }
                    } else {
                        buffer.delete(0, messageEnd);
                    }
                } else {
                    buffer.delete(0, messageEnd);
                }
                
                logger.debug("Received TCP message: {}", messageStr);
                
                try {
                    SIPMessage message = SIPParser.parse(messageStr.getBytes(StandardCharsets.UTF_8));
                    InetSocketAddress remoteAddress = (InetSocketAddress) ctx.channel().remoteAddress();
                    
                    if (messageHandler != null) {
                        messageHandler.handleMessage(message, remoteAddress, "TCP");
                    }
                } catch (Exception e) {
                    logger.error("Error parsing SIP message", e);
                }
            }
        } finally {
            buf.release();
        }
    }
    
    private int getContentLength(String headers) {
        String[] lines = headers.split("\r\n");
        for (String line : lines) {
            if (line.toLowerCase().startsWith("content-length:")) {
                try {
                    String value = line.substring("content-length:".length()).trim();
                    return Integer.parseInt(value);
                } catch (NumberFormatException e) {
                    return 0;
                }
            }
        }
        return 0;
    }
    
    @Override
    public void channelInactive(ChannelHandlerContext ctx) {
        InetSocketAddress address = (InetSocketAddress) ctx.channel().remoteAddress();
        tcpChannels.remove(address.toString());
        buffer.setLength(0);
        logger.info("TCP channel inactive: {}", address);
    }
    
    @Override
    public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) {
        logger.error("TCP handler exception", cause);
        ctx.close();
    }
}

