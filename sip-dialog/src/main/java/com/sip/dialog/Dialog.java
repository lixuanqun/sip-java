package com.sip.dialog;

import com.sip.codec.typed.CSeqParser;
import com.sip.codec.typed.NameAddrParser;
import com.sip.codec.typed.RouteSetParser;
import com.sip.message.SipMethod;
import com.sip.message.SipRequest;
import com.sip.message.SipResponse;
import com.sip.message.header.HeaderName;
import com.sip.message.header.typed.CSeqHeader;
import com.sip.message.header.typed.NameAddr;
import com.sip.message.uri.Uri;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

/**
 * RFC 3261 §12 dialog with route set, CSeq management and target refresh.
 *
 * <p>A dialog is established either:</p>
 * <ul>
 *   <li>As a UAC (we sent the request) — see {@link #fromUacResponse}</li>
 *   <li>As a UAS (we received the request) — see {@link #fromUasRequest}</li>
 * </ul>
 *
 * <p>This class is intentionally lean: it owns the state required to build
 * in-dialog requests (Route Set / CSeq / remote target). It does NOT drive
 * transactions — the UA layer does that and calls back into the dialog to
 * update CSeq / route set / state as needed.</p>
 */
public final class Dialog {

    private final DialogId id;
    private final boolean uac;
    private final Uri localUri;
    private final Uri remoteUri;
    private final AtomicReference<Uri> remoteTarget;
    private final AtomicReference<DialogState> state;
    private final AtomicReference<List<NameAddr>> routeSet;
    private final AtomicLong localCSeq;
    private final long remoteInitialCSeq;
    private final boolean secure;

    private Dialog(DialogId id, boolean uac, Uri localUri, Uri remoteUri,
                   Uri remoteTarget, List<NameAddr> routeSet, DialogState initialState,
                   long localCSeq, long remoteCSeq, boolean secure) {
        this.id = id;
        this.uac = uac;
        this.localUri = localUri;
        this.remoteUri = remoteUri;
        this.remoteTarget = new AtomicReference<>(remoteTarget);
        this.state = new AtomicReference<>(initialState);
        this.routeSet = new AtomicReference<>(List.copyOf(routeSet));
        this.localCSeq = new AtomicLong(localCSeq);
        this.remoteInitialCSeq = remoteCSeq;
        this.secure = secure;
    }

    /* -------- factories -------- */

    /** UAC viewpoint: we sent {@code request} and received {@code response}. */
    public static Dialog fromUacResponse(SipRequest request, SipResponse response) {
        Objects.requireNonNull(request, "request");
        Objects.requireNonNull(response, "response");

        NameAddr fromAddr = parseNameAddr(request, HeaderName.FROM);
        NameAddr toAddr = parseNameAddr(response, HeaderName.TO);
        String callId = request.headers().first(HeaderName.CALL_ID)
                .orElseThrow(() -> new IllegalArgumentException("request missing Call-ID"))
                .value();
        String localTag = fromAddr.tag()
                .orElseThrow(() -> new IllegalArgumentException("From tag missing on UAC"));
        String remoteTag = toAddr.tag()
                .orElseThrow(() -> new IllegalArgumentException("To tag missing on response"));

        DialogState st = response.isSuccess() ? DialogState.CONFIRMED : DialogState.EARLY;

        // RFC 3261 §12.1.2 — UAC route set = reverse(Record-Route) from response.
        List<NameAddr> rr = RouteSetParser.recordRoute(response.headers());
        List<NameAddr> rs = new ArrayList<>(rr);
        Collections.reverse(rs);

        // RFC 3261 §12.1.2 — remote target = Contact from response.
        Uri remoteTarget = response.headers().first(HeaderName.CONTACT)
                .map(c -> NameAddrParser.parseSingle(c.value()).uri())
                .orElse(toAddr.uri());

        CSeqHeader cseq = CSeqParser.parse(request.headers())
                .orElseThrow(() -> new IllegalArgumentException("request missing CSeq"));

        boolean secure = "sips".equalsIgnoreCase(request.requestUri().scheme());

        return new Dialog(new DialogId(callId, localTag, remoteTag), true,
                fromAddr.uri(), toAddr.uri(), remoteTarget, rs, st,
                cseq.sequence(), 0, secure);
    }

    /** UAS viewpoint: we received {@code request} and replied with {@code response}. */
    public static Dialog fromUasRequest(SipRequest request, SipResponse response) {
        Objects.requireNonNull(request, "request");
        Objects.requireNonNull(response, "response");

        NameAddr fromAddr = parseNameAddr(request, HeaderName.FROM);
        NameAddr toAddr = parseNameAddr(response, HeaderName.TO);
        String callId = request.headers().first(HeaderName.CALL_ID)
                .orElseThrow(() -> new IllegalArgumentException("request missing Call-ID"))
                .value();
        String remoteTag = fromAddr.tag()
                .orElseThrow(() -> new IllegalArgumentException("From tag missing"));
        String localTag = toAddr.tag()
                .orElseThrow(() -> new IllegalArgumentException("To tag missing on response"));

        DialogState st = response.isSuccess() ? DialogState.CONFIRMED : DialogState.EARLY;

        // UAS route set = Record-Route from request (in order).
        List<NameAddr> rs = RouteSetParser.recordRoute(request.headers());

        // Remote target = Contact from request.
        Uri remoteTarget = request.headers().first(HeaderName.CONTACT)
                .map(c -> NameAddrParser.parseSingle(c.value()).uri())
                .orElse(fromAddr.uri());

        CSeqHeader cseq = CSeqParser.parse(request.headers())
                .orElseThrow(() -> new IllegalArgumentException("request missing CSeq"));

        boolean secure = "sips".equalsIgnoreCase(request.requestUri().scheme());

        return new Dialog(new DialogId(callId, localTag, remoteTag), false,
                toAddr.uri(), fromAddr.uri(), remoteTarget, rs, st,
                /* UAS starts local CSeq at 0 — only used if it sends in-dialog requests */ 0,
                cseq.sequence(), secure);
    }

    private static NameAddr parseNameAddr(com.sip.message.SipMessage m, HeaderName name) {
        return NameAddrParser.parseSingle(
                m.headers().first(name)
                        .orElseThrow(() -> new IllegalArgumentException(
                                m.getClass().getSimpleName() + " missing " + name.canonical()))
                        .value());
    }

    /* -------- accessors -------- */

    public DialogId id() { return id; }
    public boolean isUac() { return uac; }
    public Uri localUri() { return localUri; }
    public Uri remoteUri() { return remoteUri; }
    public Uri remoteTarget() { return remoteTarget.get(); }
    public DialogState state() { return state.get(); }
    public List<NameAddr> routeSet() { return routeSet.get(); }
    public boolean secure() { return secure; }
    public long remoteInitialCSeq() { return remoteInitialCSeq; }

    /** Returns the next CSeq for an in-dialog request originated by this side. */
    public long nextLocalCSeq() {
        return localCSeq.incrementAndGet();
    }

    /** Update the dialog when a new in-dialog response arrives. */
    public void onResponse(SipResponse response) {
        if (response.isSuccess() && state.get() == DialogState.EARLY) {
            state.compareAndSet(DialogState.EARLY, DialogState.CONFIRMED);
        }
        // RFC 3261 §12.2.1.2 — Target refresh on responses to "target-refreshing"
        // methods (re-INVITE, UPDATE). The dialog doesn't know the method here;
        // the UA-layer caller may invoke {@link #refreshRemoteTarget} explicitly.
    }

    /** Mark the dialog terminated (BYE sent/received, timeout, etc.). */
    public void terminate() {
        state.set(DialogState.TERMINATED);
    }

    /** Replace the remote target after a target-refreshing exchange. */
    public Optional<Uri> refreshRemoteTarget(SipResponse response) {
        Optional<Uri> newTarget = response.headers().first(HeaderName.CONTACT)
                .map(c -> NameAddrParser.parseSingle(c.value()).uri());
        newTarget.ifPresent(remoteTarget::set);
        return newTarget;
    }
}
