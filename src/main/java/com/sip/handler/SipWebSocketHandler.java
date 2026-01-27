package com.sip.handler;

import com.sip.core.SIPMessage;
import com.sip.core.SIPRequest;
import com.sip.core.SIPResponse;
import com.sip.event.SipConnectionEvent;
import com.sip.server.SipMessageProcessor;
import com.sip.server.SipServer;
import io.netty.channel.Channel;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.SimpleChannelInboundHandler;
import io.netty.handler.codec.http.websocketx.WebSocketServerProtocolHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;

import java.net.InetSocketAddress;
import java.util.Map;

/**
 * SIP WebSocket 处理器
 */
public class SipWebSocketHandler extends SimpleChannelInboundHandler<SIPMessage> {
    
    private static final Logger logger = LoggerFactory.getLogger(SipWebSocketHandler.class);
    private static final String TRANSPORT = "WS";
    
    private final SipServer sipServer;
    private final SipMessageProcessor messageProcessor;
    private final ApplicationEventPublisher eventPublisher;
    private final Map<String, Channel> connections;
    
    public SipWebSocketHandler(SipServer sipServer,
                               SipMessageProcessor messageProcessor,
                               ApplicationEventPublisher eventPublisher,
                               Map<String, Channel> connections) {
        this.sipServer = sipServer;
        this.messageProcessor = messageProcessor;
        this.eventPublisher = eventPublisher;
        this.connections = connections;
    }
    
    @Override
    public void userEventTriggered(ChannelHandlerContext ctx, Object evt) throws Exception {
        if (evt instanceof WebSocketServerProtocolHandler.HandshakeComplete) {
            InetSocketAddress remoteAddress = (InetSocketAddress) ctx.channel().remoteAddress();
            String key = remoteAddress.toString();
            connections.put(key, ctx.channel());
            
            logger.info("WebSocket connection established: {}", remoteAddress);
            
            if (eventPublisher != null) {
                eventPublisher.publishEvent(new SipConnectionEvent(
                    this, SipConnectionEvent.Type.CONNECTED, remoteAddress, TRANSPORT));
            }
        }
        super.userEventTriggered(ctx, evt);
    }
    
    @Override
    public void channelInactive(ChannelHandlerContext ctx) throws Exception {
        InetSocketAddress remoteAddress = (InetSocketAddress) ctx.channel().remoteAddress();
        String key = remoteAddress.toString();
        connections.remove(key);
        
        logger.info("WebSocket connection closed: {}", remoteAddress);
        
        if (eventPublisher != null) {
            eventPublisher.publishEvent(new SipConnectionEvent(
                this, SipConnectionEvent.Type.DISCONNECTED, remoteAddress, TRANSPORT));
        }
        
        super.channelInactive(ctx);
    }
    
    @Override
    protected void channelRead0(ChannelHandlerContext ctx, SIPMessage message) throws Exception {
        InetSocketAddress remoteAddress = (InetSocketAddress) ctx.channel().remoteAddress();
        
        if (message instanceof SIPRequest) {
            messageProcessor.processRequest((SIPRequest) message, remoteAddress, TRANSPORT);
        } else if (message instanceof SIPResponse) {
            messageProcessor.processResponse((SIPResponse) message, remoteAddress, TRANSPORT);
        }
    }
    
    @Override
    public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) {
        InetSocketAddress remoteAddress = (InetSocketAddress) ctx.channel().remoteAddress();
        logger.error("WebSocket handler exception from {}: {}", remoteAddress, cause.getMessage());
        
        if (messageProcessor != null) {
            messageProcessor.processError(cause, remoteAddress, TRANSPORT);
        }
        
        ctx.close();
    }
}
