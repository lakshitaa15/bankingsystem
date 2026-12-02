package com.banking.bankingsystem.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class FailedTransactionResponse {

    private Long id;
    private String transactionId;
    private String accountNumber;
    private String targetAccountNumber;
    private String transactionType;
    private BigDecimal amount;
    private String status;
    private String errorCategory;
    private String failureReason;
    private String threadName;
    private LocalDateTime failedAt;

    public FailedTransactionResponse(Long id, String transactionId, String accountNumber,
                                     String targetAccountNumber, String transactionType,
                                     BigDecimal amount, String status, String errorCategory,
                                     String failureReason, String threadName, LocalDateTime failedAt) {
        this.id = id;
        this.transactionId = transactionId;
        this.accountNumber = accountNumber;
        this.targetAccountNumber = targetAccountNumber;
        this.transactionType = transactionType;
        this.amount = amount;
        this.status = status;
        this.errorCategory = errorCategory;
        this.failureReason = failureReason;
        this.threadName = threadName;
        this.failedAt = failedAt;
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

    public String getErrorCategory() {
        return errorCategory;
    }

    public String getFailureReason() {
        return failureReason;
    }

    public String getThreadName() {
        return threadName;
    }

    public LocalDateTime getFailedAt() {
        return failedAt;
    }
}
