package com.sip.codec.typed;

import com.sip.codec.SipCodecException;
import com.sip.message.header.Headers;
import com.sip.message.header.typed.ContactValue;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ContactParserTest {

    @Test
    void parsesSingleContact() {
        Headers h = Headers.builder()
                .add("Contact", "<sip:alice@pc33.atlanta>;expires=3600")
                .build();
        List<ContactValue> list = ContactParser.parseAll(h);
        assertThat(list).hasSize(1);
        ContactValue c = list.get(0);
        assertThat(c.isWildcard()).isFalse();
        assertThat(c.expires()).contains(3600);
    }

    @Test
    void parsesWildcard() {
        Headers h = Headers.builder()
                .add("Contact", "*")
                .build();
        List<ContactValue> list = ContactParser.parseAll(h);
        assertThat(list).hasSize(1);
        assertThat(list.get(0).isWildcard()).isTrue();
    }

    @Test
    void parsesMultipleContactsInOneHeader() {
        Headers h = Headers.builder()
                .add("Contact",
                        "<sip:a@h>;q=0.5, <sip:b@h>;q=1.0")
                .build();
        List<ContactValue> list = ContactParser.parseAll(h);
        assertThat(list).hasSize(2);
        assertThat(list.get(0).qValue()).contains(0.5);
        assertThat(list.get(1).qValue()).contains(1.0);
    }

    @Test
    void rejectsWildcardWithOtherContact() {
        Headers h = Headers.builder()
                .add("Contact", "<sip:a@h>")
                .add("Contact", "*")
                .build();
        assertThatThrownBy(() -> ContactParser.parseAll(h))
                .isInstanceOf(SipCodecException.class)
                .satisfies(t -> assertThat(((SipCodecException) t).category())
                        .isEqualTo(SipCodecException.Category.MALFORMED_HEADER));
    }
}
