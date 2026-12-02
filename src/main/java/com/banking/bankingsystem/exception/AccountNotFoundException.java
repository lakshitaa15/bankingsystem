package com.banking.bankingsystem.exception;

import com.banking.bankingsystem.entity.enums.ErrorCategory;

public class AccountNotFoundException extends BankingException {

    public AccountNotFoundException(String message) {
        super(message, ErrorCategory.ACCOUNT_NOT_FOUND);
    }

    public AccountNotFoundException(String message, String transactionId) {
        super(message, ErrorCategory.ACCOUNT_NOT_FOUND, transactionId);
    }
}
