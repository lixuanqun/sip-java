package com.sip.message;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SipMethodTest {

    @Test
    void wellKnownMethodsAreInterned() {
        assertThat(SipMethod.of("INVITE")).isSameAs(SipMethod.INVITE);
        assertThat(SipMethod.of("REGISTER")).isSameAs(SipMethod.REGISTER);
        assertThat(SipMethod.of("ACK")).isSameAs(SipMethod.ACK);
    }

    @Test
    void methodTokensAreCaseSensitive() {
        // RFC 3261 §7.1 — method names are case-sensitive
        SipMethod custom = SipMethod.of("invite");
        assertThat(custom).isNotSameAs(SipMethod.INVITE);
        assertThat(custom.name()).isEqualTo("invite");
    }

    @Test
    void customExtensionMethodIsAccepted() {
        SipMethod custom = SipMethod.of("PING");
        assertThat(custom.name()).isEqualTo("PING");
    }

    @Test
    void rejectsEmptyToken() {
        assertThatThrownBy(() -> SipMethod.of(""))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsIllegalCharacters() {
        assertThatThrownBy(() -> SipMethod.of("BAD METHOD"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> SipMethod.of("BAD/METHOD"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
