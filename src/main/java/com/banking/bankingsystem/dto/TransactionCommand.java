package com.banking.bankingsystem.dto;

import com.banking.bankingsystem.entity.enums.TransactionType;

import java.math.BigDecimal;

public class TransactionCommand {

    private String transactionId;
    private TransactionType transactionType;
    private String accountNumber;
    private String targetAccountNumber;
    private BigDecimal amount;

    public TransactionCommand() {
    }

    public TransactionCommand(String transactionId, TransactionType transactionType,
                              String accountNumber, String targetAccountNumber, BigDecimal amount) {
        this.transactionId = transactionId;
        this.transactionType = transactionType;
        this.accountNumber = accountNumber;
        this.targetAccountNumber = targetAccountNumber;
        this.amount = amount;
    }

    public String getTransactionId() {
        return transactionId;
    }

    public void setTransactionId(String transactionId) {
        this.transactionId = transactionId;
    }

    public TransactionType getTransactionType() {
        return transactionType;
    }

    public void setTransactionType(TransactionType transactionType) {
        this.transactionType = transactionType;
    }

    public String getAccountNumber() {
        return accountNumber;
    }

    public void setAccountNumber(String accountNumber) {
        this.accountNumber = accountNumber;
    }

    public String getTargetAccountNumber() {
        return targetAccountNumber;
    }

    public void setTargetAccountNumber(String targetAccountNumber) {
        this.targetAccountNumber = targetAccountNumber;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }
}
