package com.sip.transport.nio;

import com.sip.message.SipMethod;
import com.sip.message.SipRequest;
import com.sip.message.SipResponse;
import com.sip.message.SipVersion;
import com.sip.message.header.Headers;
import com.sip.message.uri.SipUri;
import com.sip.transport.Endpoint;
import com.sip.transport.InboundMessage;
import com.sip.transport.MessageListener;
import com.sip.transport.TransportType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

class NioUdpTransportTest {

    private final List<AutoCloseable> open = new ArrayList<>();

    @AfterEach
    void closeAll() throws Exception {
        for (int i = open.size() - 1; i >= 0; i--) {
            open.get(i).close();
        }
    }

    private NioUdpTransport bind() throws Exception {
        InetSocketAddress addr = new InetSocketAddress(InetAddress.getLoopbackAddress(), 0);
        NioUdpTransport t = new NioUdpTransport(addr);
        t.start().get(5, TimeUnit.SECONDS);
        open.add(t);
        return t;
    }

    @Test
    @Timeout(value = 10, unit = TimeUnit.SECONDS)
    void clientCanSendRequestAndServerReceivesIt() throws Exception {
        NioUdpTransport server = bind();
        NioUdpTransport client = bind();

        CountDownLatch latch = new CountDownLatch(1);
        List<InboundMessage> received = new ArrayList<>();
        server.listener(in -> {
            received.add(in);
            latch.countDown();
        });

        SipRequest req = new SipRequest(
                SipMethod.OPTIONS,
                SipUri.builder().host("server").build(),
                SipVersion.SIP_2_0,
                Headers.builder()
                        .add("Via", "SIP/2.0/UDP " + client.local().address().getHostString()
                                + ":" + client.local().port() + ";branch=z9hG4bK1")
                        .add("From", "<sip:caller@example>;tag=t1")
                        .add("To", "<sip:server@example>")
                        .add("Call-ID", "udp-test@example")
                        .add("CSeq", "1 OPTIONS")
                        .add("Max-Forwards", "70")
                        .build(),
                new byte[0]);

        client.send(req, server.local()).get(5, TimeUnit.SECONDS);

        assertThat(latch.await(5, TimeUnit.SECONDS)).isTrue();
        assertThat(received).hasSize(1);
        InboundMessage in = received.get(0);
        assertThat(in.message()).isInstanceOf(SipRequest.class);
        assertThat(((SipRequest) in.message()).method()).isEqualTo(SipMethod.OPTIONS);
        assertThat(in.peer().transport()).isEqualTo(TransportType.UDP);
        assertThat(in.local()).isEqualTo(server.local());
    }

    @Test
    @Timeout(value = 10, unit = TimeUnit.SECONDS)
    void serverCanReplyToClient() throws Exception {
        NioUdpTransport client = bind();
        NioUdpTransport server = bind();

        CountDownLatch replyReceived = new CountDownLatch(1);
        List<InboundMessage> clientInbox = new ArrayList<>();
        client.listener(in -> {
            clientInbox.add(in);
            replyReceived.countDown();
        });

        server.listener(in -> {
            // Reflect back a 200 OK using the peer endpoint from the inbound message.
            SipResponse rsp = SipResponse.builder()
                    .status(200)
                    .reason("OK")
                    .headers(Headers.builder()
                            .add("Via", in.message().headers().first(
                                    com.sip.message.header.HeaderName.VIA)
                                    .orElseThrow().value())
                            .add("From", "<sip:caller@example>;tag=t1")
                            .add("To", "<sip:server@example>;tag=t2")
                            .add("Call-ID", "udp-test@example")
                            .add("CSeq", "1 OPTIONS")
                            .build())
                    .build();
            try {
                server.send(rsp, in.peer()).get();
            } catch (Exception ex) {
                throw new RuntimeException(ex);
            }
        });

        SipRequest req = new SipRequest(
                SipMethod.OPTIONS,
                SipUri.builder().host("server").build(),
                SipVersion.SIP_2_0,
                Headers.builder()
                        .add("Via", "SIP/2.0/UDP localhost:" + client.local().port()
                                + ";branch=z9hG4bK2")
                        .add("From", "<sip:caller@example>;tag=t1")
                        .add("To", "<sip:server@example>")
                        .add("Call-ID", "udp-test@example")
                        .add("CSeq", "1 OPTIONS")
                        .add("Max-Forwards", "70")
                        .build(),
                new byte[0]);

        client.send(req, server.local()).get(5, TimeUnit.SECONDS);

        assertThat(replyReceived.await(5, TimeUnit.SECONDS)).isTrue();
        assertThat(clientInbox).hasSize(1);
        assertThat(clientInbox.get(0).message()).isInstanceOf(SipResponse.class);
        assertThat(((SipResponse) clientInbox.get(0).message()).status()).isEqualTo(200);
    }

    @Test
    @Timeout(value = 10, unit = TimeUnit.SECONDS)
    void malformedDatagramTriggersOnErrorWithoutKillingTransport() throws Exception {
        NioUdpTransport server = bind();
        NioUdpTransport client = bind();

        CountDownLatch errorSeen = new CountDownLatch(1);
        server.listener(new MessageListener() {
            @Override
            public void onMessage(InboundMessage in) { /* never called */ }
            @Override
            public void onError(Endpoint peer, Throwable error) {
                errorSeen.countDown();
            }
        });

        java.nio.channels.DatagramChannel raw = java.nio.channels.DatagramChannel.open();
        try {
            raw.send(java.nio.ByteBuffer.wrap("garbage".getBytes()),
                    server.local().address());
        } finally {
            raw.close();
        }

        assertThat(errorSeen.await(5, TimeUnit.SECONDS)).isTrue();
        assertThat(server.parseErrors()).isEqualTo(1);

        // Subsequent valid messages still get through.
        CountDownLatch good = new CountDownLatch(1);
        server.listener(in -> good.countDown());
        SipRequest req = new SipRequest(
                SipMethod.OPTIONS,
                SipUri.builder().host("server").build(),
                SipVersion.SIP_2_0,
                Headers.builder()
                        .add("Via", "SIP/2.0/UDP host;branch=z9hG4bK1")
                        .add("From", "<sip:c@e>;tag=1")
                        .add("To", "<sip:s@e>")
                        .add("Call-ID", "x@e")
                        .add("CSeq", "1 OPTIONS")
                        .add("Max-Forwards", "70")
                        .build(),
                new byte[0]);
        client.send(req, server.local()).get(5, TimeUnit.SECONDS);
        assertThat(good.await(5, TimeUnit.SECONDS)).isTrue();
    }
}
