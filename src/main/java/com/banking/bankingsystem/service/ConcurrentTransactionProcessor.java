package com.banking.bankingsystem.service;

import com.banking.bankingsystem.dto.TransactionCommand;
import com.banking.bankingsystem.dto.TransactionResponse;
import com.banking.bankingsystem.entity.enums.TransactionStatus;
import com.banking.bankingsystem.exception.BankingException;
import com.banking.bankingsystem.exception.InsufficientBalanceException;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Bounded multi-threaded transaction processing engine using ExecutorService, Callable, and Future.
 */
@Service
public class ConcurrentTransactionProcessor {

    private final AccountService accountService;

    public ConcurrentTransactionProcessor(AccountService accountService) {
        this.accountService = accountService;
    }

    public BatchExecutionResult processBatch(List<TransactionCommand> commands, int workerThreads) {
        int threads = Math.max(1, workerThreads);
        AtomicInteger threadCounter = new AtomicInteger(1);
        ThreadFactory namedFactory = runnable -> {
            Thread thread = new Thread(runnable, "txn-worker-" + threads + "t-" + threadCounter.getAndIncrement());
            thread.setDaemon(false);
            return thread;
        };

        ExecutorService executor = new ThreadPoolExecutor(
                threads,
                threads,
                0L,
                TimeUnit.MILLISECONDS,
                new LinkedBlockingQueue<>(),
                namedFactory
        );

        long batchStartNanos = System.nanoTime();
        List<Future<SingleOutcome>> futures = new ArrayList<>(commands.size());

        try {
            for (TransactionCommand command : commands) {
                Callable<SingleOutcome> task = () -> executeSingle(command);
                futures.add(executor.submit(task));
            }

            int successCount = 0;
            int failedCount = 0;
            int rejectedCount = 0;
            List<Long> latenciesMs = new ArrayList<>(commands.size());

            for (Future<SingleOutcome> future : futures) {
                try {
                    SingleOutcome outcome = future.get();
                    latenciesMs.add(outcome.durationMs());
                    switch (outcome.status()) {
                        case SUCCESS -> successCount++;
                        case FAILED -> failedCount++;
                        case REJECTED -> rejectedCount++;
                    }
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    failedCount++;
                } catch (ExecutionException ex) {
                    failedCount++;
                }
            }

            long totalTimeMs = Math.max(1L, (System.nanoTime() - batchStartNanos) / 1_000_000L);
            double totalTimeSec = totalTimeMs / 1000.0;
            double tps = commands.size() / totalTimeSec;
            double avgLatencyMs = latenciesMs.stream().mapToLong(Long::longValue).average().orElse(0.0);
            long p95LatencyMs = computePercentile(latenciesMs, 95);

            return new BatchExecutionResult(
                    threads,
                    commands.size(),
                    successCount,
                    failedCount,
                    rejectedCount,
                    totalTimeMs,
                    totalTimeSec,
                    tps,
                    avgLatencyMs,
                    p95LatencyMs
            );
        } finally {
            executor.shutdown();
            try {
                if (!executor.awaitTermination(60, TimeUnit.SECONDS)) {
                    executor.shutdownNow();
                }
            } catch (InterruptedException ex) {
                executor.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }
    }

    private SingleOutcome executeSingle(TransactionCommand command) {
        long startNanos = System.nanoTime();
        try {
            TransactionResponse response = switch (command.getTransactionType()) {
                case DEPOSIT -> accountService.depositWithReceipt(
                        command.getTransactionId(), command.getAccountNumber(), command.getAmount());
                case WITHDRAWAL -> accountService.withdrawWithReceipt(
                        command.getTransactionId(), command.getAccountNumber(), command.getAmount());
                case TRANSFER -> accountService.transferMoney(
                        new com.banking.bankingsystem.dto.TransferRequest(
                                command.getTransactionId(),
                                command.getAccountNumber(),
                                command.getTargetAccountNumber(),
                                command.getAmount()
                        )
                );
            };
            long durationMs = (System.nanoTime() - startNanos) / 1_000_000L;
            return new SingleOutcome(TransactionStatus.valueOf(response.getStatus()), durationMs);
        } catch (InsufficientBalanceException ex) {
            long durationMs = (System.nanoTime() - startNanos) / 1_000_000L;
            return new SingleOutcome(TransactionStatus.FAILED, durationMs);
        } catch (BankingException ex) {
            long durationMs = (System.nanoTime() - startNanos) / 1_000_000L;
            return new SingleOutcome(TransactionStatus.REJECTED, durationMs);
        } catch (Exception ex) {
            long durationMs = (System.nanoTime() - startNanos) / 1_000_000L;
            return new SingleOutcome(TransactionStatus.FAILED, durationMs);
        }
    }

    private long computePercentile(List<Long> values, int percentile) {
        if (values.isEmpty()) {
            return 0L;
        }
        List<Long> sorted = new ArrayList<>(values);
        Collections.sort(sorted);
        int idx = (int) Math.ceil((percentile / 100.0) * sorted.size()) - 1;
        return sorted.get(Math.max(0, Math.min(idx, sorted.size() - 1)));
    }

    private record SingleOutcome(TransactionStatus status, long durationMs) {
    }

    public record BatchExecutionResult(
            int workerThreads,
            int totalTransactions,
            int successCount,
            int failedCount,
            int rejectedCount,
            long totalTimeMs,
            double totalTimeSeconds,
            double tps,
            double avgLatencyMs,
            long p95LatencyMs
    ) {
    }
}
