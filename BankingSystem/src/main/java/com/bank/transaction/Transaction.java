package com.bank.transaction;

import java.time.LocalDateTime;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Immutable transaction record.
 * AtomicLong used for lock-free sequential transaction numbering.
 */
public final class Transaction {

    private static final AtomicLong TX_COUNTER = new AtomicLong(1);

    public enum Type { DEPOSIT, WITHDRAWAL, TRANSFER, INTEREST_CREDIT }
    public enum Status { SUCCESS, FAILED, PENDING }

    private final String txId;
    private final long   txNumber;
    private final Type   type;
    private final long   fromAccountId;
    private final long   toAccountId;
    private final double amount;
    private final Status status;
    private final String description;
    private final LocalDateTime timestamp;

    private Transaction(Builder b) {
        this.txId          = UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        this.txNumber      = TX_COUNTER.getAndIncrement();
        this.type          = b.type;
        this.fromAccountId = b.fromAccountId;
        this.toAccountId   = b.toAccountId;
        this.amount        = b.amount;
        this.status        = b.status;
        this.description   = b.description;
        this.timestamp     = LocalDateTime.now();
    }

    // ── Builder ────────────────────────────────────────────────────────────
    public static class Builder {
        private Type type;
        private long fromAccountId = -1;
        private long toAccountId   = -1;
        private double amount;
        private Status status = Status.SUCCESS;
        private String description = "";

        public Builder type(Type t)             { this.type = t; return this; }
        public Builder from(long id)            { this.fromAccountId = id; return this; }
        public Builder to(long id)              { this.toAccountId = id; return this; }
        public Builder amount(double a)         { this.amount = a; return this; }
        public Builder status(Status s)         { this.status = s; return this; }
        public Builder description(String d)    { this.description = d; return this; }
        public Transaction build()              { return new Transaction(this); }
    }

    // ── Getters ────────────────────────────────────────────────────────────
    public String       getTxId()          { return txId; }
    public long         getTxNumber()      { return txNumber; }
    public Type         getType()          { return type; }
    public long         getFromAccountId() { return fromAccountId; }
    public long         getToAccountId()   { return toAccountId; }
    public double       getAmount()        { return amount; }
    public Status       getStatus()        { return status; }
    public String       getDescription()   { return description; }
    public LocalDateTime getTimestamp()    { return timestamp; }

    @Override
    public String toString() {
        return String.format("[TX#%04d | %s | %s | Rs.%.2f | %s | %s]",
                txNumber, txId, type, amount, status, timestamp.toLocalTime());
    }
}
