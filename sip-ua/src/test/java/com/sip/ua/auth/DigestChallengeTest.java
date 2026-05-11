package com.sip.ua.auth;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DigestChallengeTest {

    @Test
    void parsesBasicChallenge() {
        DigestChallenge c = DigestChallenge.parse(
                "Digest realm=\"example.com\", nonce=\"abc123\", algorithm=SHA-256, qop=\"auth\"");
        assertThat(c.scheme()).isEqualToIgnoringCase("Digest");
        assertThat(c.realm()).isEqualTo("example.com");
        assertThat(c.nonce()).isEqualTo("abc123");
        assertThat(c.algorithm()).contains("SHA-256");
        assertThat(c.qop()).contains("auth");
    }

    @Test
    void parsesMd5LegacyChallenge() {
        DigestChallenge c = DigestChallenge.parse(
                "Digest realm=\"gb28181-platform\", nonce=\"f5acaba2c8\", algorithm=MD5");
        assertThat(c.algorithm()).contains("MD5");
        assertThat(c.qop()).isEmpty();
    }

    @Test
    void parsesOpaqueAndStale() {
        DigestChallenge c = DigestChallenge.parse(
                "Digest realm=\"r\", nonce=\"n\", opaque=\"o\", stale=true");
        assertThat(c.opaque()).contains("o");
        assertThat(c.stale()).isTrue();
    }

    @Test
    void rejectsNonDigestScheme() {
        assertThatThrownBy(() -> DigestChallenge.parse("Basic realm=\"r\""))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsMissingRealm() {
        assertThatThrownBy(() -> DigestChallenge.parse("Digest nonce=\"n\""))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsMissingNonce() {
        assertThatThrownBy(() -> DigestChallenge.parse("Digest realm=\"r\""))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
