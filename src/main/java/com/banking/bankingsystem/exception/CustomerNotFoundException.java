package com.banking.bankingsystem.exception;

import com.banking.bankingsystem.entity.enums.ErrorCategory;

public class CustomerNotFoundException extends BankingException {

    public CustomerNotFoundException(String message) {
        super(message, ErrorCategory.CUSTOMER_NOT_FOUND);
    }
}
