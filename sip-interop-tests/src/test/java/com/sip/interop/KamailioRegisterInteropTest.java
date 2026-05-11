package com.sip.interop;

import com.sip.message.SipResponse;
import com.sip.message.uri.SipUri;
import com.sip.transaction.TimerScheduler;
import com.sip.transport.Endpoint;
import com.sip.transport.TransportType;
import com.sip.transport.nio.NioUdpTransport;
import com.sip.ua.OptionsProbe;
import com.sip.ua.RegistrationClient;
import com.sip.ua.auth.DigestCredentials;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end interop checks against a real Kamailio container.
 *
 * <p>Each test is gated on Docker availability so the suite degrades to
 * "skipped" on machines without a Docker daemon — local laptops without
 * Docker Desktop, hardened CI runners, etc. Run with:</p>
 *
 * <pre>
 *   mvn verify -Pinterop
 * </pre>
 *
 * <p>The container image is {@code kamailio/kamailio-ci:5.7-alpine}.
 * Bootstrap latency on first run is several seconds while Docker fetches
 * the image; subsequent runs reuse the local cache.</p>
 */
class KamailioRegisterInteropTest {

    private static KamailioContainer kamailio;

    @BeforeAll
    static void launchKamailio() {
        Assumptions.assumeTrue(KamailioContainer.isDockerAvailable(),
                "Docker is not available — skipping Kamailio interop tests");
        kamailio = new KamailioContainer();
        kamailio.start();
    }

    @Test
    @Timeout(value = 30, unit = TimeUnit.SECONDS)
    void registersWithDigestAuth() throws Exception {
        try (NioUdpTransport transport = new NioUdpTransport(
                new InetSocketAddress(InetAddress.getLoopbackAddress(), 0));
             TimerScheduler timers = TimerScheduler.create()) {

            transport.start().get(5, TimeUnit.SECONDS);

            RegistrationClient client = new RegistrationClient(transport::send, timers);

            SipUri registrar = SipUri.builder().host(KamailioContainer.DOMAIN).build();
            SipUri aor = SipUri.builder()
                    .user(KamailioContainer.USERNAME)
                    .host(KamailioContainer.DOMAIN)
                    .build();
            SipUri contact = SipUri.builder()
                    .user(KamailioContainer.USERNAME)
                    .host(transport.local().address().getHostString())
                    .port(transport.local().port())
                    .build();
            Endpoint kamailioEndpoint = new Endpoint(TransportType.UDP,
                    new InetSocketAddress(
                            kamailio.getHost(),
                            kamailio.sipPort()));

            SipResponse response = client.register(
                    registrar, aor, contact, 3600,
                    new DigestCredentials(
                            KamailioContainer.USERNAME, KamailioContainer.PASSWORD),
                    kamailioEndpoint
            ).get(15, TimeUnit.SECONDS);

            assertThat(response.status())
                    .as("Kamailio must accept REGISTER after Digest exchange")
                    .isEqualTo(200);
        }
    }

    @Test
    @Timeout(value = 30, unit = TimeUnit.SECONDS)
    void optionsProbeReturns200() throws Exception {
        try (NioUdpTransport transport = new NioUdpTransport(
                new InetSocketAddress(InetAddress.getLoopbackAddress(), 0));
             TimerScheduler timers = TimerScheduler.create()) {

            transport.start().get(5, TimeUnit.SECONDS);

            OptionsProbe probe = new OptionsProbe(transport::send, timers);
            SipUri target = SipUri.builder().host(KamailioContainer.DOMAIN).build();
            SipUri local = SipUri.builder().user("probe").host("test").build();
            Endpoint kamailioEndpoint = new Endpoint(TransportType.UDP,
                    new InetSocketAddress(kamailio.getHost(), kamailio.sipPort()));

            SipResponse rsp = probe.probe(target, local, kamailioEndpoint)
                    .get(15, TimeUnit.SECONDS);
            assertThat(rsp.status()).isEqualTo(200);
        }
    }
}
