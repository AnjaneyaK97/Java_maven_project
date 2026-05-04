package com.bank.app;

import com.bank.concurrent.ConcurrentTransactionProcessor;
import com.bank.concurrent.InterestScheduler;
import com.bank.model.AccountType;
import com.bank.model.BankAccount;
import com.bank.service.BankingService;
import com.bank.service.FraudDetector;
import com.bank.service.ReportGenerator;

import java.util.List;

/**
 * +══════════════════════════════════════════════════════════════════+
 * |           CONCURRENT BANKING SYSTEM — DEMO                      |
 * |                                                                  |
 * |  Advanced Java Concepts Demonstrated:                            |
 * |  1. ReentrantReadWriteLock  — BankAccount (read/write balance)   |
 * |  2. AtomicLong              — ID generation, counters            |
 * |  3. ConcurrentHashMap       — Thread-safe account store          |
 * |  4. Deadlock-safe locking   — Ordered lock transfer()            |
 * |  5. Semaphore               — High-value transfer throttling      |
 * |  6. ExecutorService         — Thread pool for batch processing   |
 * |  7. Callable + Future       — Async tasks with results           |
 * |  8. CountDownLatch          — Batch completion synchronization   |
 * |  9. ScheduledExecutorService— Periodic interest crediting        |
 * |  10. CompletableFuture      — Async report generation            |
 * |  11. parallelStream()       — Parallel fraud detection           |
 * |  12. CopyOnWriteArrayList   — Thread-safe alert log              |
 * |  13. BlockingQueue          — Transaction ledger queue           |
 * |  14. volatile               — Visibility guarantee on balance    |
 * +══════════════════════════════════════════════════════════════════+
 */
public class BankingApp {

    public static void main(String[] args) throws Exception {

        printBanner();

        // ── 1. Setup ───────────────────────────────────────────────────────
        BankingService bank = new BankingService();

        System.out.println("\n--- [1] Creating Bank Accounts --------------------------------");
        BankAccount anjaneya = bank.createAccount("Anjaneya",   AccountType.SAVINGS,       75_000);
        BankAccount priya    = bank.createAccount("Priya",      AccountType.CURRENT,       50_000);
        BankAccount ravi     = bank.createAccount("Ravi",       AccountType.FIXED_DEPOSIT, 2_00_000);
        BankAccount meena    = bank.createAccount("Meena",      AccountType.SAVINGS,       30_000);

        // ── 2. Basic transactions ──────────────────────────────────────────
        System.out.println("\n--- [2] Basic Transactions (ReadWriteLock) --------------------");
        bank.deposit(anjaneya.getAccountId(), 25_000);
        bank.withdraw(priya.getAccountId(),   10_000);
        bank.transfer(ravi.getAccountId(), anjaneya.getAccountId(), 15_000);

        // ── 3. High-value transfer (Semaphore gate) ────────────────────────
        System.out.println("\n--- [3] High-Value Transfer (Semaphore Gate) -----------------");
        bank.transfer(ravi.getAccountId(), priya.getAccountId(), 75_000);

        // ── 4. Batch concurrent transfers (ExecutorService + CountDownLatch) ─
        System.out.println("\n--- [4] Concurrent Batch Transfers (ExecutorService + Latch) --");
        ConcurrentTransactionProcessor processor = new ConcurrentTransactionProcessor(bank, 4);

        List<ConcurrentTransactionProcessor.TransferTask> batch = List.of(
            new ConcurrentTransactionProcessor.TransferTask(anjaneya.getAccountId(), priya.getAccountId(), 5_000),
            new ConcurrentTransactionProcessor.TransferTask(priya.getAccountId(), meena.getAccountId(), 3_000),
            new ConcurrentTransactionProcessor.TransferTask(meena.getAccountId(), ravi.getAccountId(),   2_000),
            new ConcurrentTransactionProcessor.TransferTask(ravi.getAccountId(), anjaneya.getAccountId(), 8_000),
            // This should fail — Meena doesn't have enough after prior transfers:
            new ConcurrentTransactionProcessor.TransferTask(meena.getAccountId(), priya.getAccountId(), 99_999)
        );

        ConcurrentTransactionProcessor.BatchResult result = processor.processBatch(batch);
        result.print();

        // ── 5. Interest scheduler (ScheduledExecutorService) ───────────────
        System.out.println("\n--- [5] Interest Scheduler (ScheduledExecutorService) ---------");
        InterestScheduler scheduler = new InterestScheduler(bank);
        scheduler.start(2); // every 2 seconds
        Thread.sleep(2500); // let one cycle run
        scheduler.shutdown();

        // ── 6. Freeze account + attempt transaction ────────────────────────
        System.out.println("\n--- [6] Account Freeze (volatile + write lock) ---------------");
        priya.freeze();
        System.out.println("  [*] Priya's account frozen");
        try {
            bank.deposit(priya.getAccountId(), 1000);
        } catch (BankAccount.AccountFrozenException e) {
            System.out.println("  [✓] Correctly blocked: " + e.getMessage());
        }
        priya.unfreeze();
        System.out.println("  [*] Priya's account unfrozen");

        // ── 7. Fraud Detection (parallelStream + CopyOnWriteArrayList) ─────
        System.out.println("\n--- [7] Fraud Detection (parallelStream) ---------------------");
        FraudDetector detector = new FraudDetector();
        detector.scan(bank.getLedger().getAll());

        // ── 8. Async Report (CompletableFuture) ────────────────────────────
        System.out.println("\n--- [8] Async Report Generation (CompletableFuture) ----------");
        ReportGenerator reporter = new ReportGenerator(bank);
        String report = reporter.generateFullReport();
        System.out.println(report);

        // ── 9. Transaction ledger summary ─────────────────────────────────
        System.out.println("\n--- [9] Full Transaction Ledger (BlockingQueue-backed) --------");
        System.out.printf("  Total transactions recorded: %d%n", bank.getLedger().size());
        System.out.println("  Anjaneya's transactions:");
        bank.getLedger().getByAccount(anjaneya.getAccountId())
                .forEach(tx -> System.out.println("    " + tx));

        // ── Cleanup ────────────────────────────────────────────────────────
        processor.shutdown();
        System.out.println("\n  ✅ All demos complete. JVM exiting.\n");
    }

    private static void printBanner() {
        System.out.println("""
                
                +══════════════════════════════════════════════════════════════+
                |      CONCURRENT BANKING SYSTEM  —  Java Multithreading      |
                |         Submitted by: Anjaneya | Subject: Java / OOP        |
                +══════════════════════════════════════════════════════════════+
                """);
    }
}
