package com.sip.codec;

import com.sip.core.SIPMessage;
import com.sip.parser.SIPParser;
import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.ByteToMessageDecoder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * SIP 消息解码器
 * <p>
 * 将字节流解码为 SIPMessage 对象，支持消息分帧和粘包处理
 * </p>
 */
public class SipMessageDecoder extends ByteToMessageDecoder {
    
    private static final Logger logger = LoggerFactory.getLogger(SipMessageDecoder.class);
    private static final int MAX_MESSAGE_SIZE = 65536;
    private static final byte[] DOUBLE_CRLF = "\r\n\r\n".getBytes(StandardCharsets.UTF_8);
    
    @Override
    protected void decode(ChannelHandlerContext ctx, ByteBuf in, List<Object> out) throws Exception {
        if (in.readableBytes() < 4) {
            // 至少需要 \r\n\r\n
            return;
        }
        
        // 标记当前读位置
        in.markReaderIndex();
        
        // 查找消息头结束位置
        int headerEndIndex = findHeaderEnd(in);
        if (headerEndIndex == -1) {
            // 未找到完整的头部，等待更多数据
            in.resetReaderIndex();
            return;
        }
        
        // 读取头部
        int headerLength = headerEndIndex - in.readerIndex();
        byte[] headerBytes = new byte[headerLength];
        in.readBytes(headerBytes);
        in.skipBytes(4); // 跳过 \r\n\r\n
        
        String headers = new String(headerBytes, StandardCharsets.UTF_8);
        
        // 解析 Content-Length
        int contentLength = parseContentLength(headers);
        
        // 检查是否有足够的消息体数据
        if (in.readableBytes() < contentLength) {
            // 消息体未完整接收，等待更多数据
            in.resetReaderIndex();
            return;
        }
        
        // 读取消息体
        byte[] bodyBytes = null;
        if (contentLength > 0) {
            bodyBytes = new byte[contentLength];
            in.readBytes(bodyBytes);
        }
        
        // 构建完整消息
        StringBuilder messageBuilder = new StringBuilder();
        messageBuilder.append(headers);
        messageBuilder.append("\r\n\r\n");
        if (bodyBytes != null) {
            messageBuilder.append(new String(bodyBytes, StandardCharsets.UTF_8));
        }
        
        String messageStr = messageBuilder.toString();
        
        if (logger.isDebugEnabled()) {
            logger.debug("Decoded SIP message:\n{}", messageStr);
        }
        
        try {
            SIPMessage message = SIPParser.parse(messageStr);
            out.add(message);
        } catch (SIPParser.SIPParseException e) {
            logger.error("Failed to parse SIP message: {}", e.getMessage());
            // 不向上抛出异常，避免连接断开
        }
    }
    
    /**
     * 查找消息头结束位置（\r\n\r\n）
     */
    private int findHeaderEnd(ByteBuf buf) {
        int searchStart = buf.readerIndex();
        int searchEnd = Math.min(buf.writerIndex() - 4, searchStart + MAX_MESSAGE_SIZE);
        
        for (int i = searchStart; i <= searchEnd; i++) {
            if (buf.getByte(i) == '\r' && 
                buf.getByte(i + 1) == '\n' && 
                buf.getByte(i + 2) == '\r' && 
                buf.getByte(i + 3) == '\n') {
                return i;
            }
        }
        
        return -1;
    }
    
    /**
     * 从头部解析 Content-Length
     */
    private int parseContentLength(String headers) {
        String[] lines = headers.split("\r\n");
        for (String line : lines) {
            String lowerLine = line.toLowerCase();
            if (lowerLine.startsWith("content-length:") || lowerLine.startsWith("l:")) {
                try {
                    String value = line.substring(line.indexOf(':') + 1).trim();
                    return Integer.parseInt(value);
                } catch (NumberFormatException e) {
                    return 0;
                }
            }
        }
        return 0;
    }
}
