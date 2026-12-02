package com.banking.bankingsystem.exception;

import com.banking.bankingsystem.entity.enums.ErrorCategory;

public class InsufficientBalanceException extends BankingException {

    public InsufficientBalanceException(String message) {
        super(message, ErrorCategory.INSUFFICIENT_BALANCE);
    }

    public InsufficientBalanceException(String message, String transactionId) {
        super(message, ErrorCategory.INSUFFICIENT_BALANCE, transactionId);
    }
}
