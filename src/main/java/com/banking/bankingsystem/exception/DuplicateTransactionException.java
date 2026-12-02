package com.banking.bankingsystem.exception;

import com.banking.bankingsystem.entity.enums.ErrorCategory;

public class DuplicateTransactionException extends BankingException {

    public DuplicateTransactionException(String message, String transactionId) {
        super(message, ErrorCategory.DUPLICATE_TRANSACTION, transactionId);
    }
}
