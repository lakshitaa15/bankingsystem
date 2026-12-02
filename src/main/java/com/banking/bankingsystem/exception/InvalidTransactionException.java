package com.banking.bankingsystem.exception;

import com.banking.bankingsystem.entity.enums.ErrorCategory;

public class InvalidTransactionException extends BankingException {

    public InvalidTransactionException(String message) {
        super(message, ErrorCategory.VALIDATION_ERROR);
    }

    public InvalidTransactionException(String message, ErrorCategory errorCategory, String transactionId) {
        super(message, errorCategory, transactionId);
    }
}
