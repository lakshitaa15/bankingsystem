package com.banking.bankingsystem.exception;

import com.banking.bankingsystem.entity.enums.ErrorCategory;

public class BankingException extends RuntimeException {

    private final ErrorCategory errorCategory;
    private final String transactionId;

    public BankingException(String message, ErrorCategory errorCategory) {
        this(message, errorCategory, null);
    }

    public BankingException(String message, ErrorCategory errorCategory, String transactionId) {
        super(message);
        this.errorCategory = errorCategory;
        this.transactionId = transactionId;
    }

    public ErrorCategory getErrorCategory() {
        return errorCategory;
    }

    public String getTransactionId() {
        return transactionId;
    }
}
