package com.sip.dialog;

/** RFC 3261 §12 dialog lifecycle. */
public enum DialogState {
    /** Dialog established via a provisional response with a to-tag. */
    EARLY,
    /** Dialog confirmed by a 2xx response. */
    CONFIRMED,
    /** Dialog torn down (BYE, transaction failure, or session expiry). */
    TERMINATED
}
