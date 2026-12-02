package com.banking.bankingsystem.controller;

import com.banking.bankingsystem.dto.AccountResponse;
import com.banking.bankingsystem.dto.CustomerRequest;
import com.banking.bankingsystem.dto.CustomerResponse;
import com.banking.bankingsystem.dto.TransactionResponse;
import com.banking.bankingsystem.service.CustomerService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/customers")
public class CustomerController {

    private final CustomerService customerService;

    public CustomerController(CustomerService customerService) {
        this.customerService = customerService;
    }

    @PostMapping
    public ResponseEntity<CustomerResponse> createCustomer(@Valid @RequestBody CustomerRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(customerService.createCustomer(request));
    }

    @GetMapping
    public List<CustomerResponse> getAllCustomers() {
        return customerService.getAllCustomers();
    }

    @GetMapping("/{customerCode}")
    public ResponseEntity<CustomerResponse> getCustomer(@PathVariable String customerCode) {
        return ResponseEntity.ok(customerService.getCustomerByCode(customerCode));
    }

    @GetMapping("/{customerCode}/accounts")
    public List<AccountResponse> getCustomerAccounts(@PathVariable String customerCode) {
        return customerService.getAccountsByCustomerCode(customerCode);
    }

    @GetMapping("/{customerCode}/transactions")
    public List<TransactionResponse> getCustomerTransactions(@PathVariable String customerCode) {
        return customerService.getCustomerTransactionHistory(customerCode);
    }
}
