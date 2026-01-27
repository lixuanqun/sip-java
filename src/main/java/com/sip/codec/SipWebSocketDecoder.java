package com.sip.codec;

import com.sip.core.SIPMessage;
import com.sip.parser.SIPParser;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.MessageToMessageDecoder;
import io.netty.handler.codec.http.websocketx.TextWebSocketFrame;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * SIP WebSocket 解码器
 * <p>
 * 将 WebSocket 文本帧解码为 SIPMessage 对象
 * </p>
 */
public class SipWebSocketDecoder extends MessageToMessageDecoder<TextWebSocketFrame> {
    
    private static final Logger logger = LoggerFactory.getLogger(SipWebSocketDecoder.class);
    
    @Override
    protected void decode(ChannelHandlerContext ctx, TextWebSocketFrame frame, List<Object> out) throws Exception {
        String messageStr = frame.text();
        
        if (logger.isDebugEnabled()) {
            logger.debug("Received WebSocket frame:\n{}", messageStr);
        }
        
        try {
            SIPMessage message = SIPParser.parse(messageStr);
            out.add(message);
        } catch (SIPParser.SIPParseException e) {
            logger.error("Failed to parse SIP message from WebSocket: {}", e.getMessage());
        }
    }
}
