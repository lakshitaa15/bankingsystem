package com.banking.bankingsystem.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class TransactionResponse {

    private Long id;
    private String transactionId;
    private String accountNumber;
    private String targetAccountNumber;
    private String transactionType;
    private BigDecimal amount;
    private String status;
    private String failureReason;
    private BigDecimal balanceBefore;
    private BigDecimal balanceAfter;
    private String threadName;
    private Long durationMs;
    private LocalDateTime transactionDate;

    public TransactionResponse(Long id, String accountNumber,
                               String transactionType,
                               BigDecimal amount,
                               LocalDateTime transactionDate) {
        this(id, null, accountNumber, null, transactionType, amount,
                "SUCCESS", null, null, null, null, null, transactionDate);
    }

    public TransactionResponse(Long id, String transactionId, String accountNumber, String targetAccountNumber,
                               String transactionType, BigDecimal amount, String status, String failureReason,
                               BigDecimal balanceBefore, BigDecimal balanceAfter,
                               String threadName, Long durationMs, LocalDateTime transactionDate) {
        this.id = id;
        this.transactionId = transactionId;
        this.accountNumber = accountNumber;
        this.targetAccountNumber = targetAccountNumber;
        this.transactionType = transactionType;
        this.amount = amount;
        this.status = status;
        this.failureReason = failureReason;
        this.balanceBefore = balanceBefore;
        this.balanceAfter = balanceAfter;
        this.threadName = threadName;
        this.durationMs = durationMs;
        this.transactionDate = transactionDate;
    }

    public Long getId() {
        return id;
    }

    public String getTransactionId() {
        return transactionId;
    }

    public String getAccountNumber() {
        return accountNumber;
    }

    public String getTargetAccountNumber() {
        return targetAccountNumber;
    }

    public String getTransactionType() {
        return transactionType;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public String getStatus() {
        return status;
    }

    public String getFailureReason() {
        return failureReason;
    }

    public BigDecimal getBalanceBefore() {
        return balanceBefore;
    }

    public BigDecimal getBalanceAfter() {
        return balanceAfter;
    }

    public String getThreadName() {
        return threadName;
    }

    public Long getDurationMs() {
        return durationMs;
    }

    public LocalDateTime getTransactionDate() {
        return transactionDate;
    }
}
