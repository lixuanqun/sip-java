package com.sip.codec;

import com.sip.core.SIPMessage;
import com.sip.parser.SIPParser;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.socket.DatagramPacket;
import io.netty.handler.codec.MessageToMessageDecoder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * SIP UDP 数据报解码器
 * <p>
 * 将 UDP 数据报解码为 SIPMessage 对象
 * </p>
 */
public class SipDatagramDecoder extends MessageToMessageDecoder<DatagramPacket> {
    
    private static final Logger logger = LoggerFactory.getLogger(SipDatagramDecoder.class);
    
    @Override
    protected void decode(ChannelHandlerContext ctx, DatagramPacket packet, List<Object> out) throws Exception {
        byte[] data = new byte[packet.content().readableBytes()];
        packet.content().readBytes(data);
        
        String messageStr = new String(data, StandardCharsets.UTF_8);
        InetSocketAddress sender = packet.sender();
        
        if (logger.isDebugEnabled()) {
            logger.debug("Received UDP datagram from {}: \n{}", sender, messageStr);
        }
        
        try {
            SIPMessage message = SIPParser.parse(data);
            // 将发送者地址和消息一起传递
            out.add(new SipDatagramMessage(message, sender));
        } catch (SIPParser.SIPParseException e) {
            logger.error("Failed to parse SIP message from {}: {}", sender, e.getMessage());
        }
    }
    
    /**
     * 包含消息和发送者地址的包装类
     */
    public static class SipDatagramMessage {
        private final SIPMessage message;
        private final InetSocketAddress sender;
        
        public SipDatagramMessage(SIPMessage message, InetSocketAddress sender) {
            this.message = message;
            this.sender = sender;
        }
        
        public SIPMessage getMessage() {
            return message;
        }
        
        public InetSocketAddress getSender() {
            return sender;
        }
    }
}
