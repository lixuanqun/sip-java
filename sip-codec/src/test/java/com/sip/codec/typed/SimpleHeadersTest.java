package com.sip.codec.typed;

import com.sip.codec.SipCodecException;
import com.sip.message.header.Headers;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SimpleHeadersTest {

    @Test
    void parsesMaxForwards() {
        Headers h = Headers.builder().add("Max-Forwards", "70").build();
        assertThat(IntegerHeaderParser.maxForwards(h)).contains(70);
    }

    @Test
    void rejectsMaxForwardsAboveRange() {
        Headers h = Headers.builder().add("Max-Forwards", "300").build();
        assertThatThrownBy(() -> IntegerHeaderParser.maxForwards(h))
                .isInstanceOf(SipCodecException.class);
    }

    @Test
    void rejectsMaxForwardsNegative() {
        Headers h = Headers.builder().add("Max-Forwards", "-1").build();
        assertThatThrownBy(() -> IntegerHeaderParser.maxForwards(h))
                .isInstanceOf(SipCodecException.class);
    }

    @Test
    void parsesExpires() {
        Headers h = Headers.builder().add("Expires", "3600").build();
        assertThat(IntegerHeaderParser.expires(h)).contains(3600);
    }

    @Test
    void parsesContentLength() {
        Headers h = Headers.builder().add("Content-Length", "162").build();
        assertThat(IntegerHeaderParser.contentLength(h)).contains(162);
    }

    @Test
    void validatesCallId() {
        Headers h = Headers.builder()
                .add("Call-ID", "a84b4c76e66710@pc33.atlanta")
                .build();
        assertThat(CallIdValidator.get(h)).contains("a84b4c76e66710@pc33.atlanta");
    }

    @Test
    void rejectsCallIdWithSpace() {
        Headers h = Headers.builder()
                .add("Call-ID", "bad call id")
                .build();
        assertThatThrownBy(() -> CallIdValidator.get(h))
                .isInstanceOf(SipCodecException.class);
    }
}
