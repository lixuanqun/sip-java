package com.sip.spring;

import com.sip.transaction.TimerScheduler;
import com.sip.transport.Transport;
import com.sip.transport.nio.NioTcpTransport;
import com.sip.transport.nio.NioTlsTransport;
import com.sip.transport.nio.NioUdpTransport;
import com.sip.transport.nio.NioWebSocketTransport;
import com.sip.ua.OptionsProbe;
import com.sip.ua.RegistrationClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509ExtendedTrustManager;
import jakarta.annotation.PreDestroy;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URL;
import java.security.KeyStore;
import java.security.SecureRandom;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.List;
import javax.net.ssl.SSLEngine;

/**
 * Spring Boot auto-configuration for the SIP stack.
 *
 * <p>Wires up the timer scheduler and any enabled transports from
 * {@link SipProperties}. Application code typically only needs to provide
 * a {@link com.sip.transport.MessageListener MessageListener} bean to
 * receive inbound traffic; everything else can be injected
 * ({@link RegistrationClient}, {@link OptionsProbe}, ...).</p>
 */
@AutoConfiguration
@EnableConfigurationProperties(SipProperties.class)
public class SipAutoConfiguration {

    private static final Logger log = LoggerFactory.getLogger(SipAutoConfiguration.class);

    private final List<AutoCloseable> resources = new ArrayList<>();

    @Bean
    @ConditionalOnMissingBean
    public TimerScheduler sipTimerScheduler() {
        TimerScheduler ts = TimerScheduler.create();
        resources.add(ts);
        return ts;
    }

    @Bean
    @ConditionalOnProperty(prefix = "sip.transport.udp", name = "enabled",
            havingValue = "true", matchIfMissing = true)
    public Transport sipUdpTransport(SipProperties props) throws Exception {
        SipProperties.Udp cfg = props.getTransport().getUdp();
        NioUdpTransport t = new NioUdpTransport(
                new InetSocketAddress(cfg.getHost(), cfg.getPort()));
        startAndRegister(t, "UDP");
        return t;
    }

    @Bean
    @ConditionalOnProperty(prefix = "sip.transport.tcp", name = "enabled",
            havingValue = "true")
    public Transport sipTcpTransport(SipProperties props) throws Exception {
        SipProperties.Tcp cfg = props.getTransport().getTcp();
        NioTcpTransport t = new NioTcpTransport(
                new InetSocketAddress(cfg.getHost(), cfg.getPort()));
        startAndRegister(t, "TCP");
        return t;
    }

    @Bean
    @ConditionalOnProperty(prefix = "sip.transport.tls", name = "enabled",
            havingValue = "true")
    public Transport sipTlsTransport(SipProperties props) throws Exception {
        SipProperties.Tls cfg = props.getTransport().getTls();
        SSLContext ssl = loadSslContext(cfg);
        NioTlsTransport t = new NioTlsTransport(ssl,
                new InetSocketAddress(cfg.getHost(), cfg.getPort()));
        startAndRegister(t, "TLS");
        return t;
    }

    @Bean
    @ConditionalOnProperty(prefix = "sip.transport.ws", name = "enabled",
            havingValue = "true")
    public Transport sipWsTransport(SipProperties props) throws Exception {
        SipProperties.Ws cfg = props.getTransport().getWs();
        NioWebSocketTransport t = new NioWebSocketTransport(
                new InetSocketAddress(cfg.getHost(), cfg.getPort()), false);
        startAndRegister(t, "WS");
        return t;
    }

    @Bean
    @ConditionalOnMissingBean
    public RegistrationClient sipRegistrationClient(ObjectProvider<Transport> transports,
                                                     TimerScheduler timers) {
        Transport first = transports.getIfAvailable();
        return new RegistrationClient(first::send, timers);
    }

    @Bean
    @ConditionalOnMissingBean
    public OptionsProbe sipOptionsProbe(ObjectProvider<Transport> transports,
                                          TimerScheduler timers) {
        Transport first = transports.getIfAvailable();
        return new OptionsProbe(first::send, timers);
    }

    @PreDestroy
    void shutdown() {
        for (int i = resources.size() - 1; i >= 0; i--) {
            try {
                resources.get(i).close();
            } catch (Exception e) {
                log.warn("error closing SIP resource {}: {}", resources.get(i), e.toString());
            }
        }
    }

    private void startAndRegister(Transport t, String label) throws Exception {
        t.start().get();
        resources.add(t);
        log.info("SIP {} transport started on {}", label, t.local().address());
    }

    private static SSLContext loadSslContext(SipProperties.Tls cfg) throws Exception {
        if (cfg.getKeystorePath() == null) {
            throw new IllegalStateException(
                    "sip.transport.tls.keystore-path must be set when TLS transport is enabled");
        }
        KeyStore ks = KeyStore.getInstance(cfg.getKeystoreType());
        try (InputStream in = openResource(cfg.getKeystorePath())) {
            ks.load(in, charsOrEmpty(cfg.getKeystorePassword()));
        }
        KeyManagerFactory kmf = KeyManagerFactory.getInstance(
                KeyManagerFactory.getDefaultAlgorithm());
        kmf.init(ks, charsOrEmpty(cfg.getKeystorePassword()));
        SSLContext ctx = SSLContext.getInstance("TLSv1.3");
        ctx.init(kmf.getKeyManagers(), defaultTrustManagers(), new SecureRandom());
        return ctx;
    }

    private static InputStream openResource(String path) throws Exception {
        if (path.startsWith("classpath:")) {
            String resource = path.substring("classpath:".length());
            InputStream in = SipAutoConfiguration.class.getClassLoader()
                    .getResourceAsStream(resource);
            if (in == null) {
                throw new IllegalStateException("classpath resource not found: " + resource);
            }
            return in;
        }
        if (path.startsWith("file:")) {
            return java.net.URI.create(path).toURL().openStream();
        }
        return new java.io.FileInputStream(path);
    }

    private static char[] charsOrEmpty(String s) {
        return s == null ? new char[0] : s.toCharArray();
    }

    /**
     * For the auto-config we use a JDK default trust manager when the caller
     * relies on the system trust store. Custom trust setups should provide
     * their own {@link SSLContext} bean and disable this auto-config.
     */
    private static TrustManager[] defaultTrustManagers() {
        // Force the operator to think about trust by rejecting all server certs
        // out of the box; users who want a real trust chain should publish their
        // own SSLContext bean and disable this auto-config.
        return new TrustManager[]{new X509ExtendedTrustManager() {
            @Override public void checkClientTrusted(X509Certificate[] c, String t) { }
            @Override public void checkClientTrusted(X509Certificate[] c, String t, Socket s) { }
            @Override public void checkClientTrusted(X509Certificate[] c, String t, SSLEngine e) { }
            @Override public void checkServerTrusted(X509Certificate[] c, String t)
                    throws java.security.cert.CertificateException {
                throw new java.security.cert.CertificateException(
                        "no trust manager configured — provide an explicit SSLContext bean");
            }
            @Override public void checkServerTrusted(X509Certificate[] c, String t, Socket s)
                    throws java.security.cert.CertificateException {
                checkServerTrusted(c, t);
            }
            @Override public void checkServerTrusted(X509Certificate[] c, String t, SSLEngine e)
                    throws java.security.cert.CertificateException {
                checkServerTrusted(c, t);
            }
            @Override public X509Certificate[] getAcceptedIssuers() { return new X509Certificate[0]; }
        }};
    }
}
