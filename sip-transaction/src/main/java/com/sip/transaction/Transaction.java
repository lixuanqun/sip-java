package com.sip.transaction;

/**
 * Common API for all four transaction FSMs.
 *
 * <p>Each transaction is uniquely keyed by {@link TransactionKey} and lives
 * inside a {@link TransactionTable}. The FSMs are intentionally minimal —
 * higher layers receive notifications via TU callbacks supplied at
 * construction time.</p>
 */
public interface Transaction {

    TransactionKey key();

    TransactionState state();

    default boolean isTerminated() {
        return state() == TransactionState.TERMINATED;
    }
}
