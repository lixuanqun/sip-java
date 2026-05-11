package com.sip.spring;

import com.sip.transaction.TimerScheduler;
import com.sip.transport.Transport;
import com.sip.transport.TransportType;
import com.sip.ua.OptionsProbe;
import com.sip.ua.RegistrationClient;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

class SipAutoConfigurationTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(SipAutoConfiguration.class));

    @Test
    void defaultsBindUdpTransportAndTimerScheduler() {
        runner.withPropertyValues(
                        "sip.transport.udp.host=127.0.0.1",
                        "sip.transport.udp.port=0")
                .run(ctx -> {
                    assertThat(ctx).hasSingleBean(TimerScheduler.class);
                    assertThat(ctx).hasBean("sipUdpTransport");
                    Transport udp = (Transport) ctx.getBean("sipUdpTransport");
                    assertThat(udp.type()).isEqualTo(TransportType.UDP);
                });
    }

    @Test
    void canDisableUdpAndEnableTcp() {
        runner.withPropertyValues(
                        "sip.transport.udp.enabled=false",
                        "sip.transport.tcp.enabled=true",
                        "sip.transport.tcp.host=127.0.0.1",
                        "sip.transport.tcp.port=0")
                .run(ctx -> {
                    assertThat(ctx.containsBean("sipUdpTransport")).isFalse();
                    assertThat(ctx).hasBean("sipTcpTransport");
                });
    }

    @Test
    void exposesRegistrationClientAndOptionsProbeWhenATransportExists() {
        runner.withPropertyValues(
                        "sip.transport.udp.host=127.0.0.1",
                        "sip.transport.udp.port=0")
                .run(ctx -> {
                    assertThat(ctx).hasSingleBean(RegistrationClient.class);
                    assertThat(ctx).hasSingleBean(OptionsProbe.class);
                });
    }

    @Test
    void tlsTransportRequiresKeystorePath() {
        runner.withPropertyValues(
                        "sip.transport.udp.enabled=false",
                        "sip.transport.tls.enabled=true",
                        "sip.transport.tls.host=127.0.0.1",
                        "sip.transport.tls.port=0")
                .run(ctx -> {
                    assertThat(ctx).hasFailed();
                    assertThat(ctx.getStartupFailure())
                            .rootCause()
                            .hasMessageContaining("keystore-path");
                });
    }
}
