package com.sip.dialog;

import java.util.Objects;

/**
 * Three-tuple that identifies a SIP dialog (RFC 3261 §12.1.1).
 *
 * <p>From the local viewpoint, the From-tag is the local tag and the
 * To-tag is the remote tag (the inverse on the remote side). Equality on
 * this record matches dialogs regardless of which leg constructed the id,
 * provided callers normalise locally before lookup.</p>
 *
 * @param callId  Call-ID header value
 * @param localTag {@code From} tag from the local viewpoint (UAC) or
 *                 {@code To} tag (UAS)
 * @param remoteTag the other side's tag
 */
public record DialogId(String callId, String localTag, String remoteTag) {

    public DialogId {
        Objects.requireNonNull(callId, "callId");
        Objects.requireNonNull(localTag, "localTag");
        Objects.requireNonNull(remoteTag, "remoteTag");
    }
}
