package com.bank.transaction;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.stream.Collectors;

/**
 * TransactionLedger — Thread-safe transaction log.
 *
 * Concurrency concept:
 *  - LinkedBlockingQueue : producer-consumer pattern.
 *    Multiple bank threads (producers) write transactions;
 *    the ledger consumer thread drains and stores them safely.
 */
public class TransactionLedger {

    // BlockingQueue: thread-safe, no explicit synchronization needed
    private final BlockingQueue<Transaction> queue = new LinkedBlockingQueue<>();
    private final List<Transaction> committed = new ArrayList<>();
    private final Object commitLock = new Object();

    /**
     * Called by banking threads to log a transaction (non-blocking).
     */
    public void record(Transaction tx) {
        queue.offer(tx); // non-blocking offer
        commitImmediately(tx);
    }

    // Immediately store (in real systems this would be async via separate consumer thread)
    private void commitImmediately(Transaction tx) {
        synchronized (commitLock) {
            committed.add(tx);
        }
    }

    public List<Transaction> getAll() {
        synchronized (commitLock) {
            return new ArrayList<>(committed);
        }
    }

    public List<Transaction> getByAccount(long accountId) {
        synchronized (commitLock) {
            return committed.stream()
                    .filter(t -> t.getFromAccountId() == accountId
                              || t.getToAccountId()   == accountId)
                    .collect(Collectors.toList());
        }
    }

    public int size() {
        synchronized (commitLock) { return committed.size(); }
    }
}
