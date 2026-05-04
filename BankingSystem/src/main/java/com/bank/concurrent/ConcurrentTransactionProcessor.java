package com.bank.concurrent;

import com.bank.service.BankingService;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * ConcurrentTransactionProcessor — Simulates parallel transaction processing.
 *
 * Concurrency concepts:
 *  - ExecutorService / ThreadPoolExecutor : managed thread pool
 *  - Callable + Future                    : async tasks with return values
 *  - CountDownLatch                       : wait for all transactions to complete
 *  - AtomicInteger                        : lock-free success/failure counters
 */
public class ConcurrentTransactionProcessor {

    private final BankingService bankingService;
    private final ExecutorService executor;

    // Lock-free counters for statistics
    private final AtomicInteger successCount = new AtomicInteger(0);
    private final AtomicInteger failureCount = new AtomicInteger(0);

    public ConcurrentTransactionProcessor(BankingService svc, int threadPoolSize) {
        this.bankingService = svc;
        // Fixed thread pool — bounded concurrency
        this.executor = Executors.newFixedThreadPool(threadPoolSize, r -> {
            Thread t = new Thread(r);
            t.setName("TxProcessor-" + t.getId());
            return t;
        });
    }

    /**
     * Submits a batch of transfer tasks and waits for all to complete.
     * Demonstrates: ExecutorService, Callable, Future, CountDownLatch.
     */
    public BatchResult processBatch(List<TransferTask> tasks) throws InterruptedException {
        System.out.printf("%n  [Executor] Processing batch of %d concurrent transfers...%n",
                tasks.size());

        // CountDownLatch: main thread waits until all worker threads finish
        CountDownLatch latch = new CountDownLatch(tasks.size());
        List<Future<String>> futures = new ArrayList<>();

        for (TransferTask task : tasks) {
            // Each Callable returns a result string (success/failure message)
            Callable<String> callable = () -> {
                try {
                    bankingService.transfer(task.fromId(), task.toId(), task.amount());
                    successCount.incrementAndGet();
                    return String.format("OK   | Rs.%.2f: Acc%d → Acc%d [Thread: %s]",
                            task.amount(), task.fromId(), task.toId(),
                            Thread.currentThread().getName());
                } catch (Exception e) {
                    failureCount.incrementAndGet();
                    return String.format("FAIL | Rs.%.2f: Acc%d → Acc%d | Reason: %s",
                            task.amount(), task.fromId(), task.toId(), e.getMessage());
                } finally {
                    latch.countDown(); // signal completion regardless of outcome
                }
            };
            futures.add(executor.submit(callable));
        }

        // Block main thread until all workers are done
        boolean completed = latch.await(30, TimeUnit.SECONDS);

        // Collect results
        List<String> results = new ArrayList<>();
        for (Future<String> f : futures) {
            try {
                results.add(f.get(1, TimeUnit.SECONDS));
            } catch (ExecutionException | TimeoutException e) {
                results.add("ERROR: " + e.getMessage());
            }
        }

        return new BatchResult(results, successCount.get(), failureCount.get(), completed);
    }

    public void shutdown() {
        executor.shutdown();
    }

    // ── Nested types ───────────────────────────────────────────────────────

    public record TransferTask(long fromId, long toId, double amount) {}

    public record BatchResult(List<String> results, int successes, int failures, boolean completed) {
        public void print() {
            System.out.println("\n  ┌─ Batch Result ──────────────────────────────────");
            results.forEach(r -> System.out.println("  │ " + r));
            System.out.printf("  └─ Total: %d success, %d failed, completed=%b%n",
                    successes, failures, completed);
        }
    }
}
