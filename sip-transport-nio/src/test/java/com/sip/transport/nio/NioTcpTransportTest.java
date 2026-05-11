package com.sip.transport.nio;

import com.sip.message.SipMethod;
import com.sip.message.SipRequest;
import com.sip.message.SipResponse;
import com.sip.message.SipVersion;
import com.sip.message.header.Headers;
import com.sip.message.uri.SipUri;
import com.sip.transport.Endpoint;
import com.sip.transport.InboundMessage;
import com.sip.transport.TransportType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

class NioTcpTransportTest {

    private final List<AutoCloseable> open = new ArrayList<>();

    @AfterEach
    void closeAll() throws Exception {
        for (int i = open.size() - 1; i >= 0; i--) {
            open.get(i).close();
        }
    }

    private NioTcpTransport bind() throws Exception {
        InetSocketAddress addr = new InetSocketAddress(InetAddress.getLoopbackAddress(), 0);
        NioTcpTransport t = new NioTcpTransport(addr);
        t.start().get(5, TimeUnit.SECONDS);
        open.add(t);
        return t;
    }

    @Test
    @Timeout(value = 10, unit = TimeUnit.SECONDS)
    void framesMessagesByContentLength() throws Exception {
        NioTcpTransport server = bind();
        NioTcpTransport client = bind();

        CountDownLatch latch = new CountDownLatch(1);
        List<InboundMessage> received = new ArrayList<>();
        server.listener(in -> {
            received.add(in);
            latch.countDown();
        });

        byte[] body = "v=0\r\no=- 0 0 IN IP4 127.0.0.1\r\n".getBytes(StandardCharsets.UTF_8);
        SipRequest req = new SipRequest(
                SipMethod.INVITE,
                SipUri.builder().host("server").build(),
                SipVersion.SIP_2_0,
                Headers.builder()
                        .add("Via", "SIP/2.0/TCP host;branch=z9hG4bK1")
                        .add("From", "<sip:c@e>;tag=1")
                        .add("To", "<sip:s@e>")
                        .add("Call-ID", "tcp@e")
                        .add("CSeq", "1 INVITE")
                        .add("Content-Type", "application/sdp")
                        .add("Max-Forwards", "70")
                        .build(),
                body);

        client.send(req, server.local()).get(5, TimeUnit.SECONDS);

        assertThat(latch.await(5, TimeUnit.SECONDS)).isTrue();
        assertThat(received).hasSize(1);
        SipRequest got = (SipRequest) received.get(0).message();
        assertThat(got.method()).isEqualTo(SipMethod.INVITE);
        assertThat(got.body()).isEqualTo(body);
    }

    @Test
    @Timeout(value = 10, unit = TimeUnit.SECONDS)
    void reusesConnectionForMultipleSends() throws Exception {
        NioTcpTransport server = bind();
        NioTcpTransport client = bind();

        CountDownLatch latch = new CountDownLatch(3);
        server.listener(in -> latch.countDown());

        for (int i = 0; i < 3; i++) {
            SipRequest req = new SipRequest(
                    SipMethod.OPTIONS,
                    SipUri.builder().host("server").build(),
                    SipVersion.SIP_2_0,
                    Headers.builder()
                            .add("Via", "SIP/2.0/TCP host;branch=z9hG4bK" + i)
                            .add("From", "<sip:c@e>;tag=1")
                            .add("To", "<sip:s@e>")
                            .add("Call-ID", "tcp-reuse@e")
                            .add("CSeq", (i + 1) + " OPTIONS")
                            .add("Max-Forwards", "70")
                            .build(),
                    new byte[0]);
            client.send(req, server.local()).get(5, TimeUnit.SECONDS);
        }

        assertThat(latch.await(5, TimeUnit.SECONDS)).isTrue();
        assertThat(server.receivedMessages()).isEqualTo(3);
    }

    @Test
    @Timeout(value = 10, unit = TimeUnit.SECONDS)
    void serverCanReplyOnSameConnection() throws Exception {
        NioTcpTransport server = bind();
        NioTcpTransport client = bind();

        CountDownLatch replied = new CountDownLatch(1);
        List<InboundMessage> clientInbox = new ArrayList<>();
        client.listener(in -> {
            clientInbox.add(in);
            replied.countDown();
        });

        server.listener(in -> {
            try {
                SipResponse rsp = SipResponse.builder()
                        .status(200).reason("OK")
                        .headers(Headers.builder()
                                .add("Via", in.message().headers().first(
                                        com.sip.message.header.HeaderName.VIA)
                                        .orElseThrow().value())
                                .add("From", "<sip:c@e>;tag=1")
                                .add("To", "<sip:s@e>;tag=2")
                                .add("Call-ID", "tcp-reply@e")
                                .add("CSeq", "1 OPTIONS")
                                .build())
                        .build();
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
                        .add("Via", "SIP/2.0/TCP host;branch=z9hG4bK1")
                        .add("From", "<sip:c@e>;tag=1")
                        .add("To", "<sip:s@e>")
                        .add("Call-ID", "tcp-reply@e")
                        .add("CSeq", "1 OPTIONS")
                        .add("Max-Forwards", "70")
                        .build(),
                new byte[0]);
        client.send(req, server.local()).get(5, TimeUnit.SECONDS);

        assertThat(replied.await(5, TimeUnit.SECONDS)).isTrue();
        assertThat(clientInbox).hasSize(1);
        SipResponse rsp = (SipResponse) clientInbox.get(0).message();
        assertThat(rsp.status()).isEqualTo(200);
    }

    @Test
    @Timeout(value = 10, unit = TimeUnit.SECONDS)
    void udpEndpointIsRejectedFromTcpTransport() throws Exception {
        NioTcpTransport tcp = bind();
        Endpoint udpEndpoint = new Endpoint(TransportType.UDP,
                new InetSocketAddress("127.0.0.1", 12345));

        SipRequest req = new SipRequest(
                SipMethod.OPTIONS,
                SipUri.builder().host("x").build(),
                SipVersion.SIP_2_0,
                Headers.empty(),
                new byte[0]);

        var future = tcp.send(req, udpEndpoint);
        assertThat(future).isCompletedExceptionally();
    }
}
