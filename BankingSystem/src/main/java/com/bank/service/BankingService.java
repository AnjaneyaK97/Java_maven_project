package com.bank.service;

import com.bank.model.AccountType;
import com.bank.model.BankAccount;
import com.bank.transaction.Transaction;
import com.bank.transaction.TransactionLedger;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Semaphore;
import java.util.concurrent.locks.ReentrantLock;

/**
 * BankingService — Central bank operations hub.
 *
 * Advanced Concurrency concepts demonstrated:
 *
 *  1. ConcurrentHashMap   : thread-safe account storage without full locking
 *  2. Deadlock prevention : transfer() always locks accounts in ascending ID order
 *                           (classic "ordered-lock" algorithm — eliminates circular waits)
 *  3. Semaphore           : limits concurrent high-value transfer approvals
 *  4. ReentrantLock       : per-service critical section lock
 */
public class BankingService {

    // ── Storage ────────────────────────────────────────────────────────────
    // ConcurrentHashMap: segments internally, far better throughput than Hashtable/synchronizedMap
    private final Map<Long, BankAccount> accounts = new ConcurrentHashMap<>();

    private final TransactionLedger ledger = new TransactionLedger();

    // Semaphore: only 3 high-value transfers (>50,000) can be processed simultaneously.
    // This simulates a "compliance officer approval" gate.
    private final Semaphore highValueSemaphore = new Semaphore(3, true); // fair semaphore

    // Service-level lock for account creation
    private final ReentrantLock creationLock = new ReentrantLock();

    // ── Account Management ─────────────────────────────────────────────────

    public BankAccount createAccount(String ownerName, AccountType type, double initialDeposit) {
        creationLock.lock();
        try {
            BankAccount acc = new BankAccount(ownerName, type, initialDeposit);
            accounts.put(acc.getAccountId(), acc);
            ledger.record(new Transaction.Builder()
                    .type(Transaction.Type.DEPOSIT)
                    .to(acc.getAccountId())
                    .amount(initialDeposit)
                    .description("Account opening deposit")
                    .build());
            System.out.printf("  [+] Account created: %s%n", acc);
            return acc;
        } finally {
            creationLock.unlock();
        }
    }

    public Optional<BankAccount> getAccount(long id) {
        return Optional.ofNullable(accounts.get(id));
    }

    public Collection<BankAccount> getAllAccounts() {
        return accounts.values();
    }

    // ── Deposit ────────────────────────────────────────────────────────────

    public void deposit(long accountId, double amount) {
        BankAccount acc = getOrThrow(accountId);
        acc.deposit(amount);
        ledger.record(new Transaction.Builder()
                .type(Transaction.Type.DEPOSIT)
                .to(accountId).amount(amount)
                .description("Deposit")
                .build());
        System.out.printf("  [D] Deposited Rs.%.2f → Account %d | New Balance: Rs.%.2f%n",
                amount, accountId, acc.getBalance());
    }

    // ── Withdrawal ─────────────────────────────────────────────────────────

    public void withdraw(long accountId, double amount) {
        BankAccount acc = getOrThrow(accountId);
        acc.withdraw(amount);
        ledger.record(new Transaction.Builder()
                .type(Transaction.Type.WITHDRAWAL)
                .from(accountId).amount(amount)
                .description("Withdrawal")
                .build());
        System.out.printf("  [W] Withdrew Rs.%.2f ← Account %d | New Balance: Rs.%.2f%n",
                amount, accountId, acc.getBalance());
    }

    // ── Transfer (DEADLOCK-SAFE) ───────────────────────────────────────────

    /**
     * Transfers money between two accounts safely.
     *
     * DEADLOCK PREVENTION STRATEGY — Ordered Locking:
     *   Thread A: transfer(1001 → 1002)  →  locks 1001 then 1002
     *   Thread B: transfer(1002 → 1001)  →  locks 1001 then 1002 (same order!)
     *
     *   Without ordering: Thread A holds 1001 & waits for 1002,
     *                     Thread B holds 1002 & waits for 1001 → DEADLOCK!
     *   With ordering:    Both always acquire the lower-ID lock first → no circular wait.
     */
    public void transfer(long fromId, long toId, double amount) throws InterruptedException {
        if (fromId == toId) throw new IllegalArgumentException("Cannot transfer to same account");

        boolean isHighValue = amount > 50_000;

        // Semaphore: throttle high-value transfers
        if (isHighValue) {
            System.out.printf("  [~] High-value transfer Rs.%.2f queued for compliance check...%n", amount);
            highValueSemaphore.acquire(); // blocks if 3 already in progress
        }

        try {
            // Determine lock order by account ID (always lock smaller ID first)
            BankAccount first  = getOrThrow(Math.min(fromId, toId));
            BankAccount second = getOrThrow(Math.max(fromId, toId));

            BankAccount from = getOrThrow(fromId);
            BankAccount to   = getOrThrow(toId);

            // Acquire both locks in consistent order
            synchronized (first) {
                synchronized (second) {
                    from.withdraw(amount);
                    to.deposit(amount);

                    ledger.record(new Transaction.Builder()
                            .type(Transaction.Type.TRANSFER)
                            .from(fromId).to(toId).amount(amount)
                            .description(isHighValue ? "High-value transfer (compliance approved)" : "Transfer")
                            .build());

                    System.out.printf("  [T] Transferred Rs.%.2f: Account %d → Account %d | "
                                    + "Balances: Rs.%.2f / Rs.%.2f%n",
                            amount, fromId, toId, from.getBalance(), to.getBalance());
                }
            }
        } finally {
            if (isHighValue) highValueSemaphore.release();
        }
    }

    // ── Interest Crediting ─────────────────────────────────────────────────

    public void creditInterest(long accountId) {
        BankAccount acc = getOrThrow(accountId);
        double rate = acc.getAccountType().getAnnualInterestRate();
        double interest = acc.getBalance() * rate;
        acc.deposit(interest);
        ledger.record(new Transaction.Builder()
                .type(Transaction.Type.INTEREST_CREDIT)
                .to(accountId).amount(interest)
                .description(String.format("Annual interest @ %.0f%%", rate * 100))
                .build());
        System.out.printf("  [I] Interest Rs.%.2f credited → Account %d | New Balance: Rs.%.2f%n",
                interest, accountId, acc.getBalance());
    }

    // ── Ledger ─────────────────────────────────────────────────────────────

    public TransactionLedger getLedger() { return ledger; }

    // ── Helpers ────────────────────────────────────────────────────────────

    private BankAccount getOrThrow(long id) {
        return Optional.ofNullable(accounts.get(id))
                .orElseThrow(() -> new IllegalArgumentException("Account not found: " + id));
    }
}
