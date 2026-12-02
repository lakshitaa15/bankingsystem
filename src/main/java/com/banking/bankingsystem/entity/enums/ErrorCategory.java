package com.banking.bankingsystem.entity.enums;

public enum ErrorCategory {
    NONE,
    VALIDATION_ERROR,
    ACCOUNT_NOT_FOUND,
    CUSTOMER_NOT_FOUND,
    ACCOUNT_INACTIVE,
    INSUFFICIENT_BALANCE,
    DUPLICATE_TRANSACTION,
    CONCURRENCY_ERROR,
    SYSTEM_ERROR
}
