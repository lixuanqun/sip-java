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

import javax.net.ssl.SSLContext;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

class NioTlsTransportTest {

    private final List<AutoCloseable> open = new ArrayList<>();

    @AfterEach
    void closeAll() throws Exception {
        for (int i = open.size() - 1; i >= 0; i--) {
            open.get(i).close();
        }
    }

    private NioTlsTransport bindServer() throws Exception {
        SSLContext server = TestSslContext.serverContext();
        InetSocketAddress addr = new InetSocketAddress(InetAddress.getLoopbackAddress(), 0);
        NioTlsTransport t = new NioTlsTransport(server, addr);
        t.start().get(5, TimeUnit.SECONDS);
        open.add(t);
        return t;
    }

    private NioTlsTransport bindClient() throws Exception {
        SSLContext client = TestSslContext.clientContext();
        InetSocketAddress addr = new InetSocketAddress(InetAddress.getLoopbackAddress(), 0);
        NioTlsTransport t = new NioTlsTransport(client, addr);
        t.start().get(5, TimeUnit.SECONDS);
        open.add(t);
        return t;
    }

    @Test
    @Timeout(value = 15, unit = TimeUnit.SECONDS)
    void clientCanSendInviteToServerOverTls() throws Exception {
        NioTlsTransport server = bindServer();
        NioTlsTransport client = bindClient();

        CountDownLatch latch = new CountDownLatch(1);
        List<InboundMessage> received = new ArrayList<>();
        server.listener(in -> {
            received.add(in);
            latch.countDown();
        });

        byte[] body = "v=0\r\no=- 0 0 IN IP4 127.0.0.1\r\n".getBytes();
        SipRequest req = new SipRequest(
                SipMethod.INVITE,
                SipUri.builder().secure(true).host("server").build(),
                SipVersion.SIP_2_0,
                Headers.builder()
                        .add("Via", "SIP/2.0/TLS host;branch=z9hG4bK1")
                        .add("From", "<sips:c@e>;tag=1")
                        .add("To", "<sips:s@e>")
                        .add("Call-ID", "tls@e")
                        .add("CSeq", "1 INVITE")
                        .add("Content-Type", "application/sdp")
                        .add("Max-Forwards", "70")
                        .build(),
                body);

        client.send(req, server.local()).get(5, TimeUnit.SECONDS);

        assertThat(latch.await(10, TimeUnit.SECONDS)).isTrue();
        assertThat(received).hasSize(1);
        InboundMessage in = received.get(0);
        assertThat(in.peer().transport()).isEqualTo(TransportType.TLS);
        SipRequest got = (SipRequest) in.message();
        assertThat(got.method()).isEqualTo(SipMethod.INVITE);
        assertThat(got.body()).isEqualTo(body);
    }

    @Test
    @Timeout(value = 15, unit = TimeUnit.SECONDS)
    void serverCanReplyOverSameTlsConnection() throws Exception {
        NioTlsTransport server = bindServer();
        NioTlsTransport client = bindClient();

        CountDownLatch repliedLatch = new CountDownLatch(1);
        List<InboundMessage> clientInbox = new ArrayList<>();
        client.listener(in -> {
            clientInbox.add(in);
            repliedLatch.countDown();
        });

        server.listener(in -> {
            SipResponse rsp = SipResponse.builder()
                    .status(200).reason("OK")
                    .headers(Headers.builder()
                            .add("Via", in.message().headers().first(
                                    com.sip.message.header.HeaderName.VIA)
                                    .orElseThrow().value())
                            .add("From", "<sips:c@e>;tag=1")
                            .add("To", "<sips:s@e>;tag=2")
                            .add("Call-ID", "tls-reply@e")
                            .add("CSeq", "1 OPTIONS")
                            .build())
                    .build();
            try { server.send(rsp, in.peer()).get(); }
            catch (Exception ex) { throw new RuntimeException(ex); }
        });

        SipRequest req = new SipRequest(
                SipMethod.OPTIONS,
                SipUri.builder().secure(true).host("server").build(),
                SipVersion.SIP_2_0,
                Headers.builder()
                        .add("Via", "SIP/2.0/TLS host;branch=z9hG4bK1")
                        .add("From", "<sips:c@e>;tag=1")
                        .add("To", "<sips:s@e>")
                        .add("Call-ID", "tls-reply@e")
                        .add("CSeq", "1 OPTIONS")
                        .add("Max-Forwards", "70")
                        .build(),
                new byte[0]);
        client.send(req, server.local()).get(5, TimeUnit.SECONDS);

        assertThat(repliedLatch.await(10, TimeUnit.SECONDS)).isTrue();
        assertThat(clientInbox).hasSize(1);
        assertThat(((SipResponse) clientInbox.get(0).message()).status()).isEqualTo(200);
    }
}
