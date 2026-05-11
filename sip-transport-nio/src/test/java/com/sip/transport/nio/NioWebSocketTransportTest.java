package com.sip.transport.nio;

import com.sip.message.SipMethod;
import com.sip.message.SipRequest;
import com.sip.message.SipResponse;
import com.sip.message.SipVersion;
import com.sip.message.header.Headers;
import com.sip.message.uri.SipUri;
import com.sip.transport.InboundMessage;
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

class NioWebSocketTransportTest {

    private final List<AutoCloseable> open = new ArrayList<>();

    @AfterEach
    void closeAll() throws Exception {
        for (int i = open.size() - 1; i >= 0; i--) {
            open.get(i).close();
        }
    }

    private NioWebSocketTransport bindServer() throws Exception {
        InetSocketAddress addr = new InetSocketAddress(InetAddress.getLoopbackAddress(), 0);
        NioWebSocketTransport t = new NioWebSocketTransport(addr, false);
        t.start().get(5, TimeUnit.SECONDS);
        open.add(t);
        return t;
    }

    private NioWebSocketTransport bindClient() throws Exception {
        InetSocketAddress addr = new InetSocketAddress(InetAddress.getLoopbackAddress(), 0);
        NioWebSocketTransport t = new NioWebSocketTransport(addr, true);
        t.start().get(5, TimeUnit.SECONDS);
        open.add(t);
        return t;
    }

    @Test
    @Timeout(value = 10, unit = TimeUnit.SECONDS)
    void clientCanSendSipOverWebSocket() throws Exception {
        NioWebSocketTransport server = bindServer();
        NioWebSocketTransport client = bindClient();

        CountDownLatch latch = new CountDownLatch(1);
        List<InboundMessage> received = new ArrayList<>();
        server.listener(in -> {
            received.add(in);
            latch.countDown();
        });

        SipRequest req = new SipRequest(
                SipMethod.MESSAGE,
                SipUri.builder().host("server").build(),
                SipVersion.SIP_2_0,
                Headers.builder()
                        .add("Via", "SIP/2.0/WS host;branch=z9hG4bK1")
                        .add("From", "<sip:c@e>;tag=1")
                        .add("To", "<sip:s@e>")
                        .add("Call-ID", "ws@e")
                        .add("CSeq", "1 MESSAGE")
                        .add("Content-Type", "text/plain")
                        .add("Max-Forwards", "70")
                        .build(),
                "hello".getBytes());

        client.send(req, server.local()).get(5, TimeUnit.SECONDS);

        assertThat(latch.await(5, TimeUnit.SECONDS)).isTrue();
        InboundMessage in = received.get(0);
        assertThat(in.peer().transport()).isEqualTo(TransportType.WS);
        SipRequest got = (SipRequest) in.message();
        assertThat(got.method()).isEqualTo(SipMethod.MESSAGE);
        assertThat(new String(got.body())).isEqualTo("hello");
    }

    @Test
    @Timeout(value = 10, unit = TimeUnit.SECONDS)
    void multipleMessagesPerConnectionReuseHandshake() throws Exception {
        NioWebSocketTransport server = bindServer();
        NioWebSocketTransport client = bindClient();

        CountDownLatch latch = new CountDownLatch(3);
        server.listener(in -> latch.countDown());

        for (int i = 0; i < 3; i++) {
            SipRequest req = new SipRequest(
                    SipMethod.OPTIONS,
                    SipUri.builder().host("server").build(),
                    SipVersion.SIP_2_0,
                    Headers.builder()
                            .add("Via", "SIP/2.0/WS host;branch=z9hG4bK" + i)
                            .add("From", "<sip:c@e>;tag=1")
                            .add("To", "<sip:s@e>")
                            .add("Call-ID", "ws-reuse@e")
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
    void serverCanReplyOnSameWebSocket() throws Exception {
        NioWebSocketTransport server = bindServer();
        NioWebSocketTransport client = bindClient();

        CountDownLatch replied = new CountDownLatch(1);
        List<InboundMessage> clientInbox = new ArrayList<>();
        client.listener(in -> {
            clientInbox.add(in);
            replied.countDown();
        });

        server.listener(in -> {
            SipResponse rsp = SipResponse.builder()
                    .status(200).reason("OK")
                    .headers(Headers.builder()
                            .add("Via", in.message().headers().first(
                                    com.sip.message.header.HeaderName.VIA)
                                    .orElseThrow().value())
                            .add("From", "<sip:c@e>;tag=1")
                            .add("To", "<sip:s@e>;tag=2")
                            .add("Call-ID", "ws-reply@e")
                            .add("CSeq", "1 OPTIONS")
                            .build())
                    .build();
            try { server.send(rsp, in.peer()).get(); }
            catch (Exception ex) { throw new RuntimeException(ex); }
        });

        SipRequest req = new SipRequest(
                SipMethod.OPTIONS,
                SipUri.builder().host("server").build(),
                SipVersion.SIP_2_0,
                Headers.builder()
                        .add("Via", "SIP/2.0/WS host;branch=z9hG4bK1")
                        .add("From", "<sip:c@e>;tag=1")
                        .add("To", "<sip:s@e>")
                        .add("Call-ID", "ws-reply@e")
                        .add("CSeq", "1 OPTIONS")
                        .add("Max-Forwards", "70")
                        .build(),
                new byte[0]);
        client.send(req, server.local()).get(5, TimeUnit.SECONDS);

        assertThat(replied.await(5, TimeUnit.SECONDS)).isTrue();
        SipResponse rsp = (SipResponse) clientInbox.get(0).message();
        assertThat(rsp.status()).isEqualTo(200);
    }
}
