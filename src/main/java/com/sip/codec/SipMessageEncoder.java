package com.sip.codec;

import com.sip.core.SIPMessage;
import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.MessageToByteEncoder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;

/**
 * SIP 消息编码器
 * <p>
 * 将 SIPMessage 对象编码为字节流
 * </p>
 */
public class SipMessageEncoder extends MessageToByteEncoder<SIPMessage> {
    
    private static final Logger logger = LoggerFactory.getLogger(SipMessageEncoder.class);
    
    @Override
    protected void encode(ChannelHandlerContext ctx, SIPMessage msg, ByteBuf out) throws Exception {
        String messageStr = msg.toByteString();
        byte[] bytes = messageStr.getBytes(StandardCharsets.UTF_8);
        out.writeBytes(bytes);
        
        if (logger.isDebugEnabled()) {
            logger.debug("Encoded SIP message ({} bytes):\n{}", bytes.length, messageStr);
        }
    }
}
