package com.sip.transaction;

import com.sip.message.SipMethod;
import com.sip.message.SipRequest;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TransactionKeyTest {

    @Test
    void derivesKeyFromTopVia() {
        SipRequest req = TransactionTestSupport.request(SipMethod.INVITE, "z9hG4bK-abc");
        TransactionKey k = TransactionKey.of(req);
        assertThat(k.branch()).isEqualTo("z9hG4bK-abc");
        assertThat(k.method()).isEqualTo(SipMethod.INVITE);
        assertThat(k.sentBy()).isEqualTo("host");
    }

    @Test
    void rejectsViaWithoutBranch() {
        SipRequest req = new SipRequest(
                SipMethod.OPTIONS,
                com.sip.message.uri.SipUri.builder().host("x").build(),
                com.sip.message.SipVersion.SIP_2_0,
                com.sip.message.header.Headers.builder()
                        .add("Via", "SIP/2.0/UDP host")
                        .add("From", "<sip:a@x>;tag=1")
                        .add("To", "<sip:b@x>")
                        .add("Call-ID", "x@x")
                        .add("CSeq", "1 OPTIONS")
                        .build(),
                new byte[0]);
        assertThatThrownBy(() -> TransactionKey.of(req))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsBranchMissingMagicCookie() {
        SipRequest req = TransactionTestSupport.request(SipMethod.OPTIONS, "no-magic-cookie");
        assertThatThrownBy(() -> TransactionKey.of(req))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void overrideMethodForAckMatching() {
        SipRequest ack = TransactionTestSupport.request(SipMethod.ACK, "z9hG4bK-abc");
        TransactionKey k = TransactionKey.of(ack, SipMethod.INVITE);
        assertThat(k.method()).isEqualTo(SipMethod.INVITE);
    }
}
