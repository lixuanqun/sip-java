package com.sip.handler;

import com.sip.codec.SipDatagramDecoder.SipDatagramMessage;
import com.sip.core.SIPRequest;
import com.sip.core.SIPResponse;
import com.sip.server.SipMessageProcessor;
import com.sip.server.SipServer;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.SimpleChannelInboundHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;

import java.net.InetSocketAddress;

/**
 * SIP UDP 处理器
 */
public class SipUdpHandler extends SimpleChannelInboundHandler<SipDatagramMessage> {
    
    private static final Logger logger = LoggerFactory.getLogger(SipUdpHandler.class);
    private static final String TRANSPORT = "UDP";
    
    private final SipServer sipServer;
    private final SipMessageProcessor messageProcessor;
    private final ApplicationEventPublisher eventPublisher;
    
    public SipUdpHandler(SipServer sipServer,
                        SipMessageProcessor messageProcessor,
                        ApplicationEventPublisher eventPublisher) {
        this.sipServer = sipServer;
        this.messageProcessor = messageProcessor;
        this.eventPublisher = eventPublisher;
    }
    
    @Override
    protected void channelRead0(ChannelHandlerContext ctx, SipDatagramMessage datagram) throws Exception {
        InetSocketAddress remoteAddress = datagram.getSender();
        
        if (datagram.getMessage() instanceof SIPRequest) {
            messageProcessor.processRequest((SIPRequest) datagram.getMessage(), remoteAddress, TRANSPORT);
        } else if (datagram.getMessage() instanceof SIPResponse) {
            messageProcessor.processResponse((SIPResponse) datagram.getMessage(), remoteAddress, TRANSPORT);
        }
    }
    
    @Override
    public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) {
        logger.error("UDP handler exception: {}", cause.getMessage());
        
        if (messageProcessor != null) {
            messageProcessor.processError(cause, null, TRANSPORT);
        }
    }
}
