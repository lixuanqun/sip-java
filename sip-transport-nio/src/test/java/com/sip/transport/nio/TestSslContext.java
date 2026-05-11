package com.sip.transport.nio;

import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509ExtendedTrustManager;
import java.io.InputStream;
import java.net.Socket;
import java.security.KeyStore;
import java.security.SecureRandom;
import java.security.cert.X509Certificate;
import javax.net.ssl.SSLEngine;

/**
 * Helper that builds SSLContexts for integration tests from a pre-generated
 * PKCS12 keystore shipped in {@code src/test/resources/test-keystore.p12}.
 *
 * <p>The keystore is created once via {@code keytool}; the test setup is
 * therefore dependency-free at runtime. The certificate subject is
 * {@code CN=localhost} with SANs for {@code localhost} and {@code 127.0.0.1}
 * so SIPS hostname verification (RFC 5922) passes when peers dial the
 * loopback interface.</p>
 */
final class TestSslContext {

    private static final char[] PASSWORD = "changeit".toCharArray();
    private static final String KEYSTORE_RESOURCE = "/test-keystore.p12";

    private TestSslContext() { }

    static SSLContext serverContext() throws Exception {
        KeyStore keyStore = loadKeystore();
        KeyManagerFactory kmf = KeyManagerFactory.getInstance(
                KeyManagerFactory.getDefaultAlgorithm());
        kmf.init(keyStore, PASSWORD);
        SSLContext ctx = SSLContext.getInstance("TLSv1.3");
        ctx.init(kmf.getKeyManagers(), trustAll(), new SecureRandom());
        return ctx;
    }

    static SSLContext clientContext() throws Exception {
        SSLContext ctx = SSLContext.getInstance("TLSv1.3");
        ctx.init(null, trustAll(), new SecureRandom());
        return ctx;
    }

    private static KeyStore loadKeystore() throws Exception {
        try (InputStream in = TestSslContext.class.getResourceAsStream(KEYSTORE_RESOURCE)) {
            if (in == null) {
                throw new IllegalStateException(
                        "test keystore not found on classpath: " + KEYSTORE_RESOURCE);
            }
            KeyStore ks = KeyStore.getInstance("PKCS12");
            ks.load(in, PASSWORD);
            return ks;
        }
    }

    /** Trust-everything manager. Strictly test-only — NEVER ship to production. */
    private static TrustManager[] trustAll() {
        return new TrustManager[]{new X509ExtendedTrustManager() {
            @Override public void checkClientTrusted(X509Certificate[] c, String t) { }
            @Override public void checkClientTrusted(X509Certificate[] c, String t, Socket s) { }
            @Override public void checkClientTrusted(X509Certificate[] c, String t, SSLEngine e) { }
            @Override public void checkServerTrusted(X509Certificate[] c, String t) { }
            @Override public void checkServerTrusted(X509Certificate[] c, String t, Socket s) { }
            @Override public void checkServerTrusted(X509Certificate[] c, String t, SSLEngine e) { }
            @Override public X509Certificate[] getAcceptedIssuers() { return new X509Certificate[0]; }
        }};
    }
}
