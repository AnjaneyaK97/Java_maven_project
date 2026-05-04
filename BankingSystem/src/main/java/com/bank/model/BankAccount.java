package com.bank.model;

import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.locks.ReentrantReadWriteLock;

/**
 * BankAccount — Thread-safe account model.
 *
 * Concurrency concepts used:
 *  - AtomicLong  : lock-free, thread-safe ID generation
 *  - ReentrantReadWriteLock : allows multiple simultaneous balance reads,
 *    but exclusive write for deposits/withdrawals
 */
public class BankAccount {

    // ── Static ID generator (lock-free via CAS) ────────────────────────────
    private static final AtomicLong ID_GENERATOR = new AtomicLong(1000);

    // ── Instance fields ────────────────────────────────────────────────────
    private final long accountId;
    private final String ownerName;
    private final AccountType accountType;
    private volatile double balance;          // volatile ensures visibility
    private volatile boolean frozen = false;

    // ReadWriteLock: many threads can read balance simultaneously,
    // but only one thread can write at a time.
    private final ReentrantReadWriteLock rwLock = new ReentrantReadWriteLock(true); // fair
    private final ReentrantReadWriteLock.ReadLock  readLock  = rwLock.readLock();
    private final ReentrantReadWriteLock.WriteLock writeLock = rwLock.writeLock();

    public BankAccount(String ownerName, AccountType accountType, double initialBalance) {
        this.accountId   = ID_GENERATOR.getAndIncrement();
        this.ownerName   = ownerName;
        this.accountType = accountType;
        this.balance     = initialBalance;
    }

    // ── Balance operations (write-locked) ─────────────────────────────────

    public void deposit(double amount) {
        writeLock.lock();
        try {
            checkFrozen();
            if (amount <= 0) throw new IllegalArgumentException("Deposit amount must be positive");
            balance += amount;
        } finally {
            writeLock.unlock();
        }
    }

    public void withdraw(double amount) {
        writeLock.lock();
        try {
            checkFrozen();
            if (amount <= 0) throw new IllegalArgumentException("Withdrawal amount must be positive");
            if (balance < amount) throw new InsufficientFundsException(accountId, balance, amount);
            balance -= amount;
        } finally {
            writeLock.unlock();
        }
    }

    // ── Balance read (read-locked) ─────────────────────────────────────────

    public double getBalance() {
        readLock.lock();
        try {
            return balance;
        } finally {
            readLock.unlock();
        }
    }

    // ── Admin operations ───────────────────────────────────────────────────

    public void freeze() {
        writeLock.lock();
        try { frozen = true; } finally { writeLock.unlock(); }
    }

    public void unfreeze() {
        writeLock.lock();
        try { frozen = false; } finally { writeLock.unlock(); }
    }

    private void checkFrozen() {
        if (frozen) throw new AccountFrozenException(accountId);
    }

    // ── Getters ────────────────────────────────────────────────────────────

    public long getAccountId()       { return accountId; }
    public String getOwnerName()     { return ownerName; }
    public AccountType getAccountType() { return accountType; }
    public boolean isFrozen()        { return frozen; }

    @Override
    public String toString() {
        return String.format("Account[id=%d, owner=%s, type=%s, balance=%.2f, frozen=%b]",
                accountId, ownerName, accountType, getBalance(), frozen);
    }

    // ── Inner exceptions (account-scoped) ─────────────────────────────────

    public static class InsufficientFundsException extends RuntimeException {
        public InsufficientFundsException(long id, double bal, double req) {
            super(String.format("Account %d: insufficient funds. Balance=%.2f, Requested=%.2f", id, bal, req));
        }
    }

    public static class AccountFrozenException extends RuntimeException {
        public AccountFrozenException(long id) {
            super("Account " + id + " is frozen. Operation not permitted.");
        }
    }
}
