package com.sip.dialog;

import com.sip.message.SipMethod;
import com.sip.message.SipRequest;
import com.sip.message.SipResponse;
import com.sip.message.SipVersion;
import com.sip.message.header.Headers;
import com.sip.message.uri.SipUri;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class DialogTest {

    private static SipRequest invite(String callId) {
        return new SipRequest(
                SipMethod.INVITE,
                SipUri.builder().host("biloxi.example").build(),
                SipVersion.SIP_2_0,
                Headers.builder()
                        .add("Via", "SIP/2.0/UDP host;branch=z9hG4bK1")
                        .add("From", "Alice <sip:alice@atlanta>;tag=l-tag")
                        .add("To", "Bob <sip:bob@biloxi>")
                        .add("Call-ID", callId)
                        .add("CSeq", "314159 INVITE")
                        .add("Contact", "<sip:alice@pc.atlanta>")
                        .add("Max-Forwards", "70")
                        .build(),
                new byte[0]);
    }

    private static SipResponse twoXxWith(String toTag, String contact, String... recordRoutes) {
        Headers.Builder b = Headers.builder()
                .add("Via", "SIP/2.0/UDP host;branch=z9hG4bK1")
                .add("From", "Alice <sip:alice@atlanta>;tag=l-tag")
                .add("To", "Bob <sip:bob@biloxi>;tag=" + toTag)
                .add("Call-ID", "dialog@example")
                .add("CSeq", "314159 INVITE")
                .add("Contact", contact);
        for (String rr : recordRoutes) {
            b.add("Record-Route", rr);
        }
        return SipResponse.builder()
                .status(200).reason("OK").headers(b.build()).build();
    }

    @Test
    void uacDialogFromTwoXx() {
        SipRequest req = invite("dialog@example");
        SipResponse rsp = twoXxWith("r-tag", "<sip:bob@pc.biloxi>");

        Dialog d = Dialog.fromUacResponse(req, rsp);

        assertThat(d.id().callId()).isEqualTo("dialog@example");
        assertThat(d.id().localTag()).isEqualTo("l-tag");
        assertThat(d.id().remoteTag()).isEqualTo("r-tag");
        assertThat(d.isUac()).isTrue();
        assertThat(d.state()).isEqualTo(DialogState.CONFIRMED);
        assertThat(d.remoteTarget().asWire()).isEqualTo("sip:bob@pc.biloxi");
        assertThat(d.routeSet()).isEmpty();
    }

    @Test
    void uacRouteSetIsReversedRecordRoute() {
        SipResponse rsp = twoXxWith(
                "r-tag", "<sip:bob@pc.biloxi>",
                "<sip:p1.example.com;lr>",
                "<sip:p2.example.com;lr>");

        Dialog d = Dialog.fromUacResponse(invite("dialog@example"), rsp);

        assertThat(d.routeSet()).hasSize(2);
        // Reversed: p2 then p1
        assertThat(d.routeSet().get(0).uri().asWire()).contains("p2.example.com");
        assertThat(d.routeSet().get(1).uri().asWire()).contains("p1.example.com");
    }

    @Test
    void uasDialogFromInviteAndOurOwn2xx() {
        SipRequest req = invite("uas@example");
        SipResponse rsp = SipResponse.builder()
                .status(200).reason("OK")
                .headers(Headers.builder()
                        .add("Via", "SIP/2.0/UDP host;branch=z9hG4bK1")
                        .add("From", "Alice <sip:alice@atlanta>;tag=l-tag")
                        .add("To", "Bob <sip:bob@biloxi>;tag=local-uas-tag")
                        .add("Call-ID", "uas@example")
                        .add("CSeq", "314159 INVITE")
                        .add("Contact", "<sip:bob@pc.biloxi>")
                        .build())
                .build();

        Dialog d = Dialog.fromUasRequest(req, rsp);
        assertThat(d.isUac()).isFalse();
        assertThat(d.id().localTag()).isEqualTo("local-uas-tag");
        assertThat(d.id().remoteTag()).isEqualTo("l-tag");
    }

    @Test
    void earlyDialogConfirmsOn2xx() {
        SipResponse oneEighty = SipResponse.builder()
                .status(180).reason("Ringing")
                .headers(Headers.builder()
                        .add("Via", "SIP/2.0/UDP host;branch=z9hG4bK1")
                        .add("From", "Alice <sip:alice@atlanta>;tag=l-tag")
                        .add("To", "Bob <sip:bob@biloxi>;tag=r-tag")
                        .add("Call-ID", "early@example")
                        .add("CSeq", "1 INVITE")
                        .add("Contact", "<sip:bob@pc.biloxi>")
                        .build())
                .build();
        Dialog d = Dialog.fromUacResponse(invite("early@example"), oneEighty);
        assertThat(d.state()).isEqualTo(DialogState.EARLY);

        d.onResponse(SipResponse.builder().status(200).reason("OK")
                .headers(oneEighty.headers()).build());
        assertThat(d.state()).isEqualTo(DialogState.CONFIRMED);
    }

    @Test
    void cseqIncrementsMonotonically() {
        Dialog d = Dialog.fromUacResponse(
                invite("seq@example"),
                twoXxWith("r", "<sip:bob@h>"));
        long a = d.nextLocalCSeq();
        long b = d.nextLocalCSeq();
        long c = d.nextLocalCSeq();
        assertThat(a).isLessThan(b).isLessThan(c);
    }
}
