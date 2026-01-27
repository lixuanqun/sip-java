package com.sip.codec;

import com.sip.core.SIPMessage;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.MessageToMessageEncoder;
import io.netty.handler.codec.http.websocketx.TextWebSocketFrame;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

/**
 * SIP WebSocket 编码器
 * <p>
 * 将 SIPMessage 对象编码为 WebSocket 文本帧
 * </p>
 */
public class SipWebSocketEncoder extends MessageToMessageEncoder<SIPMessage> {
    
    private static final Logger logger = LoggerFactory.getLogger(SipWebSocketEncoder.class);
    
    @Override
    protected void encode(ChannelHandlerContext ctx, SIPMessage msg, List<Object> out) throws Exception {
        String messageStr = msg.toByteString();
        out.add(new TextWebSocketFrame(messageStr));
        
        if (logger.isDebugEnabled()) {
            logger.debug("Encoding SIP message to WebSocket frame:\n{}", messageStr);
        }
    }
}
