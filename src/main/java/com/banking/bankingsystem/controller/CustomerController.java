
package com.banking.bankingsystem.controller;

import com.banking.bankingsystem.dto.AccountResponse;
import com.banking.bankingsystem.dto.CustomerRequest;
import com.banking.bankingsystem.dto.CustomerResponse;
import com.banking.bankingsystem.dto.TransactionResponse;

import com.banking.bankingsystem.service.CustomerService;
import com.banking.bankingsystem.security.BankAuthorizationService;

import jakarta.validation.Valid;

import org.springframework.security.core.Authentication;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/customers")
public class CustomerController {

    private final CustomerService customerService;
    private final BankAuthorizationService bankAuthorizationService;

    public CustomerController(
            CustomerService customerService,
            BankAuthorizationService bankAuthorizationService) {

        this.customerService = customerService;
        this.bankAuthorizationService = bankAuthorizationService;
    }

    // ADMIN: Create customer
    @PostMapping
    public ResponseEntity<CustomerResponse> createCustomer(
            @Valid @RequestBody CustomerRequest request) {

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(customerService.createCustomer(request));
    }

    // ADMIN: View all customers
    @GetMapping
    public List<CustomerResponse> getAllCustomers() {

        return customerService.getAllCustomers();
    }

    // ADMIN or OWN CUSTOMER: View customer details
    @GetMapping("/{customerCode}")
    public ResponseEntity<CustomerResponse> getCustomer(
            @PathVariable String customerCode,
            Authentication authentication) {

        bankAuthorizationService.requireCustomerAccess(
                authentication, customerCode);

        return ResponseEntity.ok(
                customerService.getCustomerByCode(customerCode));
    }

    // ADMIN or OWN CUSTOMER: View accounts
    @GetMapping("/{customerCode}/accounts")
    public List<AccountResponse> getCustomerAccounts(
            @PathVariable String customerCode,
            Authentication authentication) {

        bankAuthorizationService.requireCustomerAccess(
                authentication, customerCode);

        return customerService.getAccountsByCustomerCode(customerCode);
    }

    // ADMIN or OWN CUSTOMER: View transaction history
    @GetMapping("/{customerCode}/transactions")
    public List<TransactionResponse> getCustomerTransactions(
            @PathVariable String customerCode,
            Authentication authentication) {

        bankAuthorizationService.requireCustomerAccess(
                authentication, customerCode);

        return customerService.getCustomerTransactionHistory(customerCode);
    }
}
