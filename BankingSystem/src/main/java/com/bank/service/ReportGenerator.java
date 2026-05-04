package com.bank.service;

import com.bank.model.BankAccount;
import com.bank.transaction.Transaction;
import com.bank.transaction.TransactionLedger;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

/**
 * ReportGenerator — Async bank reports using CompletableFuture.
 *
 * Concurrency concept:
 *  - CompletableFuture : non-blocking async computation with chaining
 *    thenApply  → transform result
 *    thenCombine → merge two async results
 *    join        → wait for completion
 */
public class ReportGenerator {

    private final BankingService bankingService;
    private final TransactionLedger ledger;

    public ReportGenerator(BankingService svc) {
        this.bankingService = svc;
        this.ledger = svc.getLedger();
    }

    /**
     * Generates a full bank report asynchronously.
     * Two sub-reports (account summary + transaction summary) run in parallel,
     * then their results are combined into one final report.
     */
    public String generateFullReport() throws Exception {
        System.out.println("\n  [Report] Generating report asynchronously...");

        // Two tasks run concurrently using CompletableFuture
        CompletableFuture<String> accountReport     = CompletableFuture.supplyAsync(this::buildAccountReport);
        CompletableFuture<String> transactionReport = CompletableFuture.supplyAsync(this::buildTransactionReport);

        // thenCombine: waits for BOTH to complete, then merges results
        CompletableFuture<String> fullReport = accountReport.thenCombine(transactionReport,
                (acc, tx) -> "\n" + acc + "\n" + tx);

        return fullReport.join(); // blocking wait at the end
    }

    private String buildAccountReport() {
        Collection<BankAccount> accounts = bankingService.getAllAccounts();
        double totalAssets = accounts.stream().mapToDouble(BankAccount::getBalance).sum();

        StringBuilder sb = new StringBuilder();
        sb.append("  +══════════════════ ACCOUNT SUMMARY ══════════════════+\n");
        accounts.forEach(a -> sb.append(String.format(
                "  |  Acc %-4d | %-12s | %-15s | Rs.%,10.2f %s|\n",
                a.getAccountId(),
                a.getOwnerName(),
                a.getAccountType().getDisplayName(),
                a.getBalance(),
                a.isFrozen() ? "[FROZEN] " : "         "
        )));
        sb.append("  +══════════════════════════════════════════════════════+\n");
        sb.append(String.format("  |  TOTAL BANK ASSETS: Rs.%,30.2f         |\n", totalAssets));
        sb.append("  +══════════════════════════════════════════════════════+");
        return sb.toString();
    }

    private String buildTransactionReport() {
        List<Transaction> txList = ledger.getAll();
        Map<Transaction.Type, Long> typeCounts = txList.stream()
                .collect(Collectors.groupingBy(Transaction::getType, Collectors.counting()));

        double totalVolume = txList.stream()
                .filter(t -> t.getType() == Transaction.Type.TRANSFER || t.getType() == Transaction.Type.DEPOSIT)
                .mapToDouble(Transaction::getAmount)
                .sum();

        StringBuilder sb = new StringBuilder();
        sb.append("  +═════════════════ TRANSACTION SUMMARY ═══════════════+\n");
        sb.append(String.format("  |  Total Transactions  : %-28d |\n", txList.size()));
        typeCounts.forEach((type, count) ->
                sb.append(String.format("  |    %-18s : %-28d |\n", type, count)));
        sb.append(String.format("  |  Total Volume        : Rs.%,26.2f |\n", totalVolume));
        sb.append("  +══════════════════════════════════════════════════════+");
        return sb.toString();
    }
}
