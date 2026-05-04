package com.bank;

import com.bank.concurrent.ConcurrentTransactionProcessor;
import com.bank.model.AccountType;
import com.bank.model.BankAccount;
import com.bank.service.BankingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Test suite for BankingSystem concurrency correctness.
 */
class BankingServiceTest {

    private BankingService bank;
    private BankAccount acc1, acc2;

    @BeforeEach
    void setup() {
        bank = new BankingService();
        acc1 = bank.createAccount("Alice", AccountType.SAVINGS,  1_00_000);
        acc2 = bank.createAccount("Bob",   AccountType.CURRENT,  50_000);
    }

    @Test
    @DisplayName("Deposit increases balance correctly")
    void testDeposit() {
        bank.deposit(acc1.getAccountId(), 10_000);
        assertEquals(1_10_000.0, acc1.getBalance(), 0.01);
    }

    @Test
    @DisplayName("Withdrawal decreases balance correctly")
    void testWithdraw() {
        bank.withdraw(acc1.getAccountId(), 20_000);
        assertEquals(80_000.0, acc1.getBalance(), 0.01);
    }

    @Test
    @DisplayName("Insufficient funds throws exception")
    void testInsufficientFunds() {
        assertThrows(BankAccount.InsufficientFundsException.class,
                () -> bank.withdraw(acc2.getAccountId(), 99_999));
    }

    @Test
    @DisplayName("Transfer moves money correctly")
    void testTransfer() throws InterruptedException {
        bank.transfer(acc1.getAccountId(), acc2.getAccountId(), 25_000);
        assertEquals(75_000.0, acc1.getBalance(), 0.01);
        assertEquals(75_000.0, acc2.getBalance(), 0.01);
    }

    @Test
    @DisplayName("Frozen account blocks operations")
    void testFrozenAccount() {
        acc1.freeze();
        assertThrows(BankAccount.AccountFrozenException.class,
                () -> bank.deposit(acc1.getAccountId(), 1000));
        acc1.unfreeze();
        assertDoesNotThrow(() -> bank.deposit(acc1.getAccountId(), 1000));
    }

    @Test
    @DisplayName("Concurrent deposits maintain balance integrity (thread safety test)")
    void testConcurrentDeposits() throws InterruptedException {
        int threadCount = 100;
        double depositAmount = 1_000;
        CountDownLatch latch = new CountDownLatch(threadCount);
        ExecutorService exec = Executors.newFixedThreadPool(10);

        for (int i = 0; i < threadCount; i++) {
            exec.submit(() -> {
                try {
                    bank.deposit(acc1.getAccountId(), depositAmount);
                } finally {
                    latch.countDown();
                }
            });
        }

        latch.await(10, TimeUnit.SECONDS);
        exec.shutdown();

        // Expected: 1,00,000 + (100 * 1,000) = 2,00,000
        assertEquals(2_00_000.0, acc1.getBalance(), 0.01,
                "Balance should be exactly 2,00,000 after 100 concurrent deposits");
    }

    @Test
    @DisplayName("Batch processor handles mixed success and failure")
    void testBatchProcessor() throws InterruptedException {
        ConcurrentTransactionProcessor processor = new ConcurrentTransactionProcessor(bank, 4);

        List<ConcurrentTransactionProcessor.TransferTask> tasks = List.of(
            new ConcurrentTransactionProcessor.TransferTask(acc1.getAccountId(), acc2.getAccountId(), 10_000),
            new ConcurrentTransactionProcessor.TransferTask(acc2.getAccountId(), acc1.getAccountId(), 5_000),
            new ConcurrentTransactionProcessor.TransferTask(acc2.getAccountId(), acc1.getAccountId(), 99_999) // should fail
        );

        ConcurrentTransactionProcessor.BatchResult result = processor.processBatch(tasks);
        assertEquals(2, result.successes());
        assertEquals(1, result.failures());

        processor.shutdown();
    }
}
