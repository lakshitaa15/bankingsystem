package com.banking.bankingsystem.dto;

import java.math.BigDecimal;

public class SimulationReport {

    private int workerThreads;
    private int totalTransactions;
    private int successCount;
    private int failedCount;
    private int rejectedCount;
    private long totalTimeMs;
    private double totalTimeSeconds;
    private double tps;
    private double avgLatencyMs;
    private long p95LatencyMs;
    private BigDecimal expectedTotalBalance;
    private BigDecimal actualTotalBalance;
    private boolean balanceInvariantPreserved;

    public SimulationReport() {
    }

    public SimulationReport(int workerThreads, int totalTransactions, int successCount,
                            int failedCount, int rejectedCount, long totalTimeMs,
                            double totalTimeSeconds, double tps, double avgLatencyMs,
                            long p95LatencyMs, BigDecimal expectedTotalBalance,
                            BigDecimal actualTotalBalance, boolean balanceInvariantPreserved) {
        this.workerThreads = workerThreads;
        this.totalTransactions = totalTransactions;
        this.successCount = successCount;
        this.failedCount = failedCount;
        this.rejectedCount = rejectedCount;
        this.totalTimeMs = totalTimeMs;
        this.totalTimeSeconds = totalTimeSeconds;
        this.tps = tps;
        this.avgLatencyMs = avgLatencyMs;
        this.p95LatencyMs = p95LatencyMs;
        this.expectedTotalBalance = expectedTotalBalance;
        this.actualTotalBalance = actualTotalBalance;
        this.balanceInvariantPreserved = balanceInvariantPreserved;
    }

    public int getWorkerThreads() {
        return workerThreads;
    }

    public int getTotalTransactions() {
        return totalTransactions;
    }

    public int getSuccessCount() {
        return successCount;
    }

    public int getFailedCount() {
        return failedCount;
    }

    public int getRejectedCount() {
        return rejectedCount;
    }

    public long getTotalTimeMs() {
        return totalTimeMs;
    }

    public double getTotalTimeSeconds() {
        return totalTimeSeconds;
    }

    public double getTps() {
        return tps;
    }

    public double getAvgLatencyMs() {
        return avgLatencyMs;
    }

    public long getP95LatencyMs() {
        return p95LatencyMs;
    }

    public BigDecimal getExpectedTotalBalance() {
        return expectedTotalBalance;
    }

    public BigDecimal getActualTotalBalance() {
        return actualTotalBalance;
    }

    public boolean isBalanceInvariantPreserved() {
        return balanceInvariantPreserved;
    }
}
