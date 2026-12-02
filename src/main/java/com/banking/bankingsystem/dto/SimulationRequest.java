package com.banking.bankingsystem.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

public class SimulationRequest {

    @Min(1)
    @Max(500000)
    private int transactionCount = 50000;

    @Min(1)
    @Max(64)
    private int workerThreads = 10;

    @Min(2)
    @Max(1000)
    private int accountCount = 50;

    private boolean includeFailureScenarios = true;

    public int getTransactionCount() {
        return transactionCount;
    }

    public void setTransactionCount(int transactionCount) {
        this.transactionCount = transactionCount;
    }

    public int getWorkerThreads() {
        return workerThreads;
    }

    public void setWorkerThreads(int workerThreads) {
        this.workerThreads = workerThreads;
    }

    public int getAccountCount() {
        return accountCount;
    }

    public void setAccountCount(int accountCount) {
        this.accountCount = accountCount;
    }

    public boolean isIncludeFailureScenarios() {
        return includeFailureScenarios;
    }

    public void setIncludeFailureScenarios(boolean includeFailureScenarios) {
        this.includeFailureScenarios = includeFailureScenarios;
    }
}
