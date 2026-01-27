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
import io.netty.handler.timeout.IdleState;
import io.netty.handler.timeout.IdleStateEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;

import java.net.InetSocketAddress;
import java.util.Map;

/**
 * SIP TCP/TLS 通道处理器
 */
public class SipChannelHandler extends SimpleChannelInboundHandler<SIPMessage> {
    
    private static final Logger logger = LoggerFactory.getLogger(SipChannelHandler.class);
    
    private final SipServer sipServer;
    private final SipMessageProcessor messageProcessor;
    private final ApplicationEventPublisher eventPublisher;
    private final Map<String, Channel> connections;
    private final String transport;
    
    public SipChannelHandler(SipServer sipServer,
                            SipMessageProcessor messageProcessor,
                            ApplicationEventPublisher eventPublisher,
                            Map<String, Channel> connections,
                            String transport) {
        this.sipServer = sipServer;
        this.messageProcessor = messageProcessor;
        this.eventPublisher = eventPublisher;
        this.connections = connections;
        this.transport = transport;
    }
    
    @Override
    public void channelActive(ChannelHandlerContext ctx) throws Exception {
        InetSocketAddress remoteAddress = (InetSocketAddress) ctx.channel().remoteAddress();
        String key = remoteAddress.toString();
        connections.put(key, ctx.channel());
        
        logger.info("{} connection established: {}", transport, remoteAddress);
        
        if (eventPublisher != null) {
            eventPublisher.publishEvent(new SipConnectionEvent(
                this, SipConnectionEvent.Type.CONNECTED, remoteAddress, transport));
        }
        
        super.channelActive(ctx);
    }
    
    @Override
    public void channelInactive(ChannelHandlerContext ctx) throws Exception {
        InetSocketAddress remoteAddress = (InetSocketAddress) ctx.channel().remoteAddress();
        String key = remoteAddress.toString();
        connections.remove(key);
        
        logger.info("{} connection closed: {}", transport, remoteAddress);
        
        if (eventPublisher != null) {
            eventPublisher.publishEvent(new SipConnectionEvent(
                this, SipConnectionEvent.Type.DISCONNECTED, remoteAddress, transport));
        }
        
        super.channelInactive(ctx);
    }
    
    @Override
    protected void channelRead0(ChannelHandlerContext ctx, SIPMessage message) throws Exception {
        InetSocketAddress remoteAddress = (InetSocketAddress) ctx.channel().remoteAddress();
        
        if (message instanceof SIPRequest) {
            messageProcessor.processRequest((SIPRequest) message, remoteAddress, transport);
        } else if (message instanceof SIPResponse) {
            messageProcessor.processResponse((SIPResponse) message, remoteAddress, transport);
        }
    }
    
    @Override
    public void userEventTriggered(ChannelHandlerContext ctx, Object evt) throws Exception {
        if (evt instanceof IdleStateEvent) {
            IdleStateEvent event = (IdleStateEvent) evt;
            if (event.state() == IdleState.ALL_IDLE) {
                InetSocketAddress remoteAddress = (InetSocketAddress) ctx.channel().remoteAddress();
                logger.info("{} connection idle timeout: {}", transport, remoteAddress);
                ctx.close();
            }
        }
        super.userEventTriggered(ctx, evt);
    }
    
    @Override
    public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) {
        InetSocketAddress remoteAddress = (InetSocketAddress) ctx.channel().remoteAddress();
        logger.error("{} handler exception from {}: {}", transport, remoteAddress, cause.getMessage());
        
        if (messageProcessor != null) {
            messageProcessor.processError(cause, remoteAddress, transport);
        }
        
        ctx.close();
    }
}
