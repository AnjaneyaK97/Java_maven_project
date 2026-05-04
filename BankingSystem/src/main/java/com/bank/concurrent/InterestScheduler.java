package com.bank.concurrent;

import com.bank.model.BankAccount;
import com.bank.service.BankingService;

import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * InterestScheduler — Periodic background interest crediting.
 *
 * Concurrency concepts:
 *  - ScheduledExecutorService : runs tasks on a fixed schedule (cron-like)
 *  - ThreadFactory            : custom named daemon threads
 *  - AtomicInteger            : lock-free run counter
 */
public class InterestScheduler {

    private final BankingService bankingService;
    private final ScheduledExecutorService scheduler;
    private final AtomicInteger runCount = new AtomicInteger(0);

    public InterestScheduler(BankingService bankingService) {
        this.bankingService = bankingService;

        // Custom ThreadFactory: names threads for easier debugging
        ThreadFactory namedFactory = new ThreadFactory() {
            private final AtomicInteger threadNum = new AtomicInteger(1);
            @Override
            public Thread newThread(Runnable r) {
                Thread t = new Thread(r, "InterestScheduler-" + threadNum.getAndIncrement());
                t.setDaemon(true); // won't block JVM shutdown
                return t;
            }
        };

        this.scheduler = Executors.newScheduledThreadPool(2, namedFactory);
    }

    /**
     * Start scheduling interest every `intervalSeconds` seconds.
     */
    public void start(long intervalSeconds) {
        System.out.println("\n  [Scheduler] Interest scheduler started (every "
                + intervalSeconds + "s)");
        scheduler.scheduleAtFixedRate(this::creditAllAccounts,
                intervalSeconds, intervalSeconds, TimeUnit.SECONDS);
    }

    private void creditAllAccounts() {
        int run = runCount.incrementAndGet();
        System.out.printf("%n  [Scheduler] Run #%d — Crediting interest to all accounts...%n", run);
        for (BankAccount acc : bankingService.getAllAccounts()) {
            try {
                bankingService.creditInterest(acc.getAccountId());
            } catch (Exception e) {
                System.err.println("  [Scheduler] Error crediting account "
                        + acc.getAccountId() + ": " + e.getMessage());
            }
        }
    }

    public void shutdown() {
        scheduler.shutdown();
        System.out.println("  [Scheduler] Shutdown complete. Ran " + runCount.get() + " cycle(s).");
    }

    public int getRunCount() { return runCount.get(); }
}
