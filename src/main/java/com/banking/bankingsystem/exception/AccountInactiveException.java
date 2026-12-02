package com.banking.bankingsystem.exception;

import com.banking.bankingsystem.entity.enums.ErrorCategory;

public class AccountInactiveException extends InvalidTransactionException {

    public AccountInactiveException(String message, String transactionId) {
        super(message, ErrorCategory.ACCOUNT_INACTIVE, transactionId);
    }
}
