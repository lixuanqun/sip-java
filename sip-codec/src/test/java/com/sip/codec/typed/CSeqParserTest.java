package com.sip.codec.typed;

import com.sip.codec.SipCodecException;
import com.sip.message.SipMethod;
import com.sip.message.header.typed.CSeqHeader;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CSeqParserTest {

    @Test
    void parsesBasicCSeq() {
        CSeqHeader c = CSeqParser.parse("314159 INVITE");
        assertThat(c.sequence()).isEqualTo(314159L);
        assertThat(c.method()).isEqualTo(SipMethod.INVITE);
    }

    @Test
    void parsesLeadingZeros() {
        // RFC 4475 §3.1.1.1 wsinv exercises "cseq: 0009 INVITE"
        CSeqHeader c = CSeqParser.parse("0009 INVITE");
        assertThat(c.sequence()).isEqualTo(9L);
    }

    @Test
    void rejectsOutOfRangeSequence() {
        assertThatThrownBy(() -> CSeqParser.parse("9999999999 INVITE"))
                .isInstanceOf(SipCodecException.class);
    }

    @Test
    void rejectsNegativeSequence() {
        assertThatThrownBy(() -> CSeqParser.parse("-1 INVITE"))
                .isInstanceOf(SipCodecException.class);
    }

    @Test
    void rejectsMissingMethod() {
        assertThatThrownBy(() -> CSeqParser.parse("42"))
                .isInstanceOf(SipCodecException.class);
    }

    @Test
    void rejectsInvalidMethodToken() {
        assertThatThrownBy(() -> CSeqParser.parse("42 BAD METHOD"))
                .isInstanceOf(SipCodecException.class);
    }

    @Test
    void asWireRoundtrips() {
        CSeqHeader c = CSeqParser.parse("123 REGISTER");
        assertThat(c.asWire()).isEqualTo("123 REGISTER");
        assertThat(CSeqParser.parse(c.asWire())).isEqualTo(c);
    }
}
