package com.sip.message.header;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class HeaderNameTest {

    @Test
    void equalityIsCaseInsensitive() {
        assertThat(HeaderName.of("call-id")).isEqualTo(HeaderName.of("CALL-ID"));
        assertThat(HeaderName.of("Content-Type"))
                .isEqualTo(HeaderName.of("CONTENT-TYPE"));
    }

    @Test
    void compactFormsExpand() {
        assertThat(HeaderName.of("v")).isEqualTo(HeaderName.VIA);
        assertThat(HeaderName.of("f")).isEqualTo(HeaderName.FROM);
        assertThat(HeaderName.of("t")).isEqualTo(HeaderName.TO);
        assertThat(HeaderName.of("i")).isEqualTo(HeaderName.CALL_ID);
        assertThat(HeaderName.of("m")).isEqualTo(HeaderName.CONTACT);
        assertThat(HeaderName.of("l")).isEqualTo(HeaderName.CONTENT_LENGTH);
        assertThat(HeaderName.of("c")).isEqualTo(HeaderName.CONTENT_TYPE);
    }

    @Test
    void canonicalFormPreservesOriginalCasing() {
        // The first registration wins on display casing — but equality is
        // case-insensitive, so the stack will always match correctly.
        HeaderName h = HeaderName.of("X-My-Header");
        assertThat(h.canonical()).isEqualTo("X-My-Header");
        assertThat(h.lowercase()).isEqualTo("x-my-header");
    }

    @Test
    void rejectsIllegalCharacters() {
        assertThatThrownBy(() -> HeaderName.of("Bad Header"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> HeaderName.of(""))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
