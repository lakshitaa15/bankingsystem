package com.banking.bankingsystem.dto;

import java.math.BigDecimal;

public class AmountRequest {

    private String transactionId;
    private BigDecimal amount;

    public AmountRequest() {
    }

    public AmountRequest(String transactionId, BigDecimal amount) {
        this.transactionId = transactionId;
        this.amount = amount;
    }

    public String getTransactionId() {
        return transactionId;
    }

    public void setTransactionId(String transactionId) {
        this.transactionId = transactionId;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }
}
