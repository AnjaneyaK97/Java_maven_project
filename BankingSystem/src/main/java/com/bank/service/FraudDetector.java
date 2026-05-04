package com.bank.service;

import com.bank.transaction.Transaction;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * FraudDetector — Parallel fraud scan on transaction history.
 *
 * Concurrency concepts:
 *  - parallelStream()         : uses ForkJoinPool for parallel processing
 *  - CopyOnWriteArrayList     : thread-safe list optimized for frequent reads,
 *                               rare writes (alert log). No synchronization needed
 *                               for iteration, copy-on-write on mutation.
 */
public class FraudDetector {

    private static final double LARGE_TX_THRESHOLD    = 100_000.0;
    private static final int    RAPID_TX_WINDOW_MS    = 5000;
    private static final int    RAPID_TX_COUNT_LIMIT  = 5;

    // CopyOnWriteArrayList: read-heavy, write-rare use case
    private final CopyOnWriteArrayList<FraudAlert> alertLog = new CopyOnWriteArrayList<>();

    /**
     * Scans all transactions using parallel streams.
     * Demonstrates: parallelStream(), filter, forEach on concurrent collections.
     */
    public void scan(List<Transaction> transactions) {
        System.out.println("\n  [FraudDetector] Running parallel fraud scan...");

        // parallelStream: ForkJoinPool splits work across available CPU cores
        transactions.parallelStream()
                .filter(tx -> tx.getStatus() == Transaction.Status.SUCCESS)
                .forEach(tx -> {
                    if (tx.getAmount() >= LARGE_TX_THRESHOLD) {
                        FraudAlert alert = new FraudAlert(
                                tx.getTxId(),
                                FraudAlert.AlertType.LARGE_TRANSACTION,
                                String.format("Transaction Rs.%.2f exceeds threshold Rs.%.2f",
                                        tx.getAmount(), LARGE_TX_THRESHOLD)
                        );
                        alertLog.add(alert); // CopyOnWriteArrayList handles concurrency
                        System.out.println("  [⚠] FRAUD ALERT: " + alert);
                    }
                });

        System.out.printf("  [FraudDetector] Scan complete. %d alert(s) raised.%n", alertLog.size());
    }

    public List<FraudAlert> getAlerts() {
        return List.copyOf(alertLog); // immutable snapshot
    }

    // ── FraudAlert record ──────────────────────────────────────────────────
    public record FraudAlert(String txId, AlertType type, String message) {
        public enum AlertType { LARGE_TRANSACTION, RAPID_TRANSACTIONS, UNUSUAL_PATTERN }

        @Override
        public String toString() {
            return String.format("[%s] TX=%s — %s", type, txId, message);
        }
    }
}
