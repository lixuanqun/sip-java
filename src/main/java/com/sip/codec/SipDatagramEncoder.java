package com.sip.codec;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.socket.DatagramPacket;
import io.netty.handler.codec.MessageToMessageEncoder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * SIP UDP 数据报编码器
 * <p>
 * 将 SipDatagramMessage 编码为 UDP 数据报
 * </p>
 */
public class SipDatagramEncoder extends MessageToMessageEncoder<SipDatagramEncoder.SipOutgoingDatagram> {
    
    private static final Logger logger = LoggerFactory.getLogger(SipDatagramEncoder.class);
    
    @Override
    protected void encode(ChannelHandlerContext ctx, SipOutgoingDatagram msg, List<Object> out) throws Exception {
        String messageStr = msg.getMessage().toByteString();
        ByteBuf buf = Unpooled.copiedBuffer(messageStr, StandardCharsets.UTF_8);
        DatagramPacket packet = new DatagramPacket(buf, msg.getRecipient());
        out.add(packet);
        
        if (logger.isDebugEnabled()) {
            logger.debug("Sending UDP datagram to {}:\n{}", msg.getRecipient(), messageStr);
        }
    }
    
    /**
     * 待发送的 UDP 消息
     */
    public static class SipOutgoingDatagram {
        private final com.sip.core.SIPMessage message;
        private final InetSocketAddress recipient;
        
        public SipOutgoingDatagram(com.sip.core.SIPMessage message, InetSocketAddress recipient) {
            this.message = message;
            this.recipient = recipient;
        }
        
        public com.sip.core.SIPMessage getMessage() {
            return message;
        }
        
        public InetSocketAddress getRecipient() {
            return recipient;
        }
    }
}
