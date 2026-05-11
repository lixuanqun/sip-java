package com.sip.transaction;

import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Lock-free map from {@link TransactionKey} to {@link Transaction}.
 *
 * <p>Both client and server transactions share the same table; matching by
 * key plus method discriminates the two when looking up the right side of
 * a request/response pair (RFC 3261 §17.1.3 / §17.2.3).</p>
 */
public final class TransactionTable {

    private final ConcurrentHashMap<TransactionKey, Transaction> table =
            new ConcurrentHashMap<>();

    public TransactionTable() { }

    public void put(Transaction tx) {
        table.put(tx.key(), tx);
    }

    public Optional<Transaction> find(TransactionKey key) {
        return Optional.ofNullable(table.get(key));
    }

    public void remove(TransactionKey key) {
        table.remove(key);
    }

    public int size() {
        return table.size();
    }
}
