package com.banking.bankingsystem.service;

import com.banking.bankingsystem.dto.AccountResponse;
import com.banking.bankingsystem.dto.CustomerRequest;
import com.banking.bankingsystem.dto.CustomerResponse;
import com.banking.bankingsystem.dto.TransactionResponse;
import com.banking.bankingsystem.entity.Account;
import com.banking.bankingsystem.entity.Customer;
import com.banking.bankingsystem.entity.Transaction;
import com.banking.bankingsystem.entity.enums.CustomerStatus;
import com.banking.bankingsystem.exception.CustomerNotFoundException;
import com.banking.bankingsystem.repository.AccountRepository;
import com.banking.bankingsystem.repository.CustomerRepository;
import com.banking.bankingsystem.repository.TransactionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class CustomerService {

    private final CustomerRepository customerRepository;
    private final AccountRepository accountRepository;
    private final TransactionRepository transactionRepository;

    public CustomerService(CustomerRepository customerRepository,
                           AccountRepository accountRepository,
                           TransactionRepository transactionRepository) {
        this.customerRepository = customerRepository;
        this.accountRepository = accountRepository;
        this.transactionRepository = transactionRepository;
    }

    @Transactional
    public CustomerResponse createCustomer(CustomerRequest request) {
        if (customerRepository.existsByEmail(request.getEmail())) {
            throw new IllegalArgumentException("Customer email already exists: " + request.getEmail());
        }

        String code = (request.getCustomerCode() != null && !request.getCustomerCode().isBlank())
                ? request.getCustomerCode().trim()
                : "CUST-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        if (customerRepository.existsByCustomerCode(code)) {
            throw new IllegalArgumentException("Customer code already exists: " + code);
        }

        Customer customer = new Customer();
        customer.setCustomerCode(code);
        customer.setFullName(request.getFullName().trim());
        customer.setEmail(request.getEmail().trim().toLowerCase());
        customer.setPhone(request.getPhone().trim());
        customer.setAddress(request.getAddress());
        customer.setStatus(CustomerStatus.ACTIVE);

        Customer saved = customerRepository.save(customer);
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<CustomerResponse> getAllCustomers() {
        return customerRepository.findAll().stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public CustomerResponse getCustomerByCode(String customerCode) {
        Customer customer = customerRepository.findByCustomerCode(customerCode)
                .orElseThrow(() -> new CustomerNotFoundException("Customer not found: " + customerCode));
        return toResponse(customer);
    }

    @Transactional(readOnly = true)
    public List<AccountResponse> getAccountsByCustomerCode(String customerCode) {
        if (!customerRepository.existsByCustomerCode(customerCode)) {
            throw new CustomerNotFoundException("Customer not found: " + customerCode);
        }
        return accountRepository.findByCustomerCustomerCode(customerCode).stream()
                .map(this::toAccountResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<TransactionResponse> getCustomerTransactionHistory(String customerCode) {
        if (!customerRepository.existsByCustomerCode(customerCode)) {
            throw new CustomerNotFoundException("Customer not found: " + customerCode);
        }
        return transactionRepository.findCustomerTransactionHistory(customerCode).stream()
                .map(this::toTransactionResponse)
                .toList();
    }

    private CustomerResponse toResponse(Customer customer) {
        return new CustomerResponse(
                customer.getId(),
                customer.getCustomerCode(),
                customer.getFullName(),
                customer.getEmail(),
                customer.getPhone(),
                customer.getAddress(),
                customer.getStatus() != null ? customer.getStatus().name() : null,
                customer.getCreatedAt()
        );
    }

    private AccountResponse toAccountResponse(Account account) {
        return new AccountResponse(
                account.getId(),
                account.getCustomer() != null ? account.getCustomer().getCustomerCode() : null,
                account.getAccountHolderName(),
                account.getAccountNumber(),
                account.getAccountType() != null ? account.getAccountType().name() : "SAVINGS",
                account.getBalance(),
                account.getStatus() != null ? account.getStatus().name() : "ACTIVE"
        );
    }

    private TransactionResponse toTransactionResponse(Transaction t) {
        return new TransactionResponse(
                t.getId(),
                t.getTransactionId(),
                t.getAccountNumber(),
                t.getTargetAccountNumber(),
                t.getTransactionType(),
                t.getAmount(),
                t.getStatus() != null ? t.getStatus().name() : "SUCCESS",
                t.getFailureReason(),
                t.getBalanceBefore(),
                t.getBalanceAfter(),
                t.getThreadName(),
                t.getDurationMs(),
                t.getTransactionDate()
        );
    }
}
