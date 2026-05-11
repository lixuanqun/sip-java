package com.sip.ua.auth;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;

import static org.assertj.core.api.Assertions.assertThat;

class DigestResponseTest {

    @Test
    void md5ResponseMatchesRfc7616AppendixExample() {
        // RFC 7616 §3.9.1 example (MD5, qop=auth)
        // We can't reproduce cnonce from RFC since it's a fresh random; instead
        // we check that the header contains the expected hash inputs.
        DigestChallenge challenge = DigestChallenge.parse(
                "Digest realm=\"http-auth@example.org\", "
                        + "qop=\"auth\", "
                        + "algorithm=MD5, "
                        + "nonce=\"7ypf/xlj9XXwfDPEoM4URrv/xwf94BcCAzFZH4GiTo0v\"");
        String header = DigestResponse.authorizationHeader(
                "REGISTER", "sip:example.com", 1,
                challenge,
                new DigestCredentials("Mufasa", "Circle of Life"));

        assertThat(header).startsWith("Digest ");
        assertThat(header).contains("username=\"Mufasa\"");
        assertThat(header).contains("realm=\"http-auth@example.org\"");
        assertThat(header).contains("algorithm=MD5");
        assertThat(header).contains("qop=auth");
        assertThat(header).contains("nc=00000001");
        assertThat(header).matches(".*response=\"[0-9a-f]{32}\".*");
    }

    @Test
    void sha256ResponseUsesSha256Hash() {
        DigestChallenge challenge = DigestChallenge.parse(
                "Digest realm=\"r\", nonce=\"n\", algorithm=SHA-256, qop=\"auth\"");
        String header = DigestResponse.authorizationHeader(
                "REGISTER", "sip:r", 1, challenge,
                new DigestCredentials("alice", "pw"));
        // SHA-256 hash is 64 hex chars.
        assertThat(header).matches(".*response=\"[0-9a-f]{64}\".*");
        assertThat(header).contains("algorithm=SHA-256");
    }

    @Test
    void noQopOmitsCnonceAndNc() {
        DigestChallenge challenge = DigestChallenge.parse(
                "Digest realm=\"r\", nonce=\"n\", algorithm=MD5");
        String header = DigestResponse.authorizationHeader(
                "OPTIONS", "sip:r", 0, challenge,
                new DigestCredentials("u", "p"));
        assertThat(header).doesNotContain("qop=");
        assertThat(header).doesNotContain("nc=");
        assertThat(header).doesNotContain("cnonce=");
    }

    @Test
    void md5ResponseHashIsCorrect() throws Exception {
        // Verify a known-good MD5 calculation manually.
        String username = "alice";
        String password = "secret";
        String realm = "example.com";
        String nonce = "abc123";
        String method = "REGISTER";
        String uri = "sip:example.com";

        String ha1 = md5(username + ":" + realm + ":" + password);
        String ha2 = md5(method + ":" + uri);
        String expected = md5(ha1 + ":" + nonce + ":" + ha2);

        DigestChallenge challenge = DigestChallenge.parse(
                "Digest realm=\"" + realm + "\", nonce=\"" + nonce + "\", algorithm=MD5");
        String header = DigestResponse.authorizationHeader(
                method, uri, 0, challenge,
                new DigestCredentials(username, password));
        assertThat(header).contains("response=\"" + expected + "\"");
    }

    private static String md5(String input) throws Exception {
        MessageDigest md = MessageDigest.getInstance("MD5");
        return HexFormat.of().formatHex(md.digest(input.getBytes(StandardCharsets.UTF_8)));
    }
}
