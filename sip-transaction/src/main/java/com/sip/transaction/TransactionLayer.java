package com.sip.transaction;

/**
 * Scaffold marker for the transaction-layer module.
 *
 * <p>This type exists so the {@code com.sip.transaction} JPMS package is
 * non-empty before the concrete FSM lands. It is intentionally not part
 * of any stable contract and may be removed once the layer is real.</p>
 */
public final class TransactionLayer {

    /** Indicates whether the layer is wired up. Always {@code false} for now. */
    public static final boolean IMPLEMENTED = false;

    private TransactionLayer() { }
}
