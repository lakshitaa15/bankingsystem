package com.banking.bankingsystem.dto;

import java.math.BigDecimal;

public class AccountResponse {

    private Long id;
    private String customerCode;
    private String accountHolderName;
    private String accountNumber;
    private String accountType;
    private BigDecimal balance;
    private String status;

    public AccountResponse() {
    }

    public AccountResponse(Long id, String accountHolderName,
                           String accountNumber, BigDecimal balance) {
        this(id, null, accountHolderName, accountNumber, "SAVINGS", balance, "ACTIVE");
    }

    public AccountResponse(Long id, String customerCode, String accountHolderName,
                           String accountNumber, String accountType, BigDecimal balance, String status) {
        this.id = id;
        this.customerCode = customerCode;
        this.accountHolderName = accountHolderName;
        this.accountNumber = accountNumber;
        this.accountType = accountType;
        this.balance = balance;
        this.status = status;
    }

    public Long getId() {
        return id;
    }

    public String getCustomerCode() {
        return customerCode;
    }

    public String getAccountHolderName() {
        return accountHolderName;
    }

    public String getAccountNumber() {
        return accountNumber;
    }

    public String getAccountType() {
        return accountType;
    }

    public BigDecimal getBalance() {
        return balance;
    }

    public String getStatus() {
        return status;
    }
}
