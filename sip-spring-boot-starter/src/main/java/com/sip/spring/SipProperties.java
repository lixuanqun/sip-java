package com.sip.spring;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Spring Boot configuration for the SIP stack.
 *
 * <pre>
 * sip:
 *   transport:
 *     udp:
 *       enabled: true
 *       host: 0.0.0.0
 *       port: 5060
 *     tcp:
 *       enabled: false
 *       host: 0.0.0.0
 *       port: 5060
 *     tls:
 *       enabled: false
 *       host: 0.0.0.0
 *       port: 5061
 *       keystore-path: file:/etc/sip/keystore.p12
 *       keystore-password: changeit
 *     ws:
 *       enabled: false
 *       host: 0.0.0.0
 *       port: 80
 * </pre>
 */
@ConfigurationProperties(prefix = "sip")
public class SipProperties {

    private final Transport transport = new Transport();

    public Transport getTransport() {
        return transport;
    }

    public static class Transport {
        private final Udp udp = new Udp();
        private final Tcp tcp = new Tcp();
        private final Tls tls = new Tls();
        private final Ws ws = new Ws();

        public Udp getUdp() { return udp; }
        public Tcp getTcp() { return tcp; }
        public Tls getTls() { return tls; }
        public Ws getWs() { return ws; }
    }

    public static class Endpoint {
        /** Bind interface; defaults to all interfaces. */
        private String host = "0.0.0.0";
        /** Listen port; 0 means ephemeral. */
        private int port;
        /** Whether this transport is enabled. */
        private boolean enabled;

        public final String getHost() { return host; }
        public final void setHost(String host) { this.host = host; }
        public final int getPort() { return port; }
        public final void setPort(int port) { this.port = port; }
        public final boolean isEnabled() { return enabled; }
        public final void setEnabled(boolean enabled) { this.enabled = enabled; }
    }

    public static class Udp extends Endpoint {
        public Udp() {
            setEnabled(true);
            setPort(5060);
        }
    }

    public static class Tcp extends Endpoint {
        public Tcp() {
            setPort(5060);
        }
    }

    public static class Tls extends Endpoint {
        private String keystorePath;
        private String keystorePassword;
        private String keystoreType = "PKCS12";

        public Tls() { setPort(5061); }

        public String getKeystorePath() { return keystorePath; }
        public void setKeystorePath(String v) { this.keystorePath = v; }
        public String getKeystorePassword() { return keystorePassword; }
        public void setKeystorePassword(String v) { this.keystorePassword = v; }
        public String getKeystoreType() { return keystoreType; }
        public void setKeystoreType(String v) { this.keystoreType = v; }
    }

    public static class Ws extends Endpoint {
        public Ws() { setPort(80); }
    }
}
