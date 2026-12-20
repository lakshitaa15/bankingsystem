
package com.banking.bankingsystem.controller;

import com.banking.bankingsystem.dto.AccountRequest;
import com.banking.bankingsystem.dto.AccountResponse;
import com.banking.bankingsystem.dto.AccountStatusUpdateRequest;
import com.banking.bankingsystem.dto.TransactionResponse;
import com.banking.bankingsystem.dto.TransferRequest;
import com.banking.bankingsystem.exception.AccountNotFoundException;
import com.banking.bankingsystem.security.BankAuthorizationService;
import com.banking.bankingsystem.service.AccountService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;

import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/accounts")
public class AccountController {

    private final AccountService accountService;
    private final BankAuthorizationService bankAuthorizationService;

    public AccountController(
            AccountService accountService,
            BankAuthorizationService bankAuthorizationService) {

        this.accountService = accountService;
        this.bankAuthorizationService = bankAuthorizationService;
    }

    // ADMIN: Create account
    @PostMapping
    public ResponseEntity<AccountResponse> createAccount(
            @Valid @RequestBody AccountRequest request) {

        AccountResponse response = accountService.createAccount(request);

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    // ADMIN: View all accounts
    @GetMapping
    public List<AccountResponse> getAllAccounts() {

        return accountService.getAllAccounts();
    }

    // ADMIN or OWN CUSTOMER: View account details
    @GetMapping("/{accountNumber}")
    public ResponseEntity<AccountResponse> getAccountByNumber(
            @PathVariable String accountNumber,
            Authentication authentication) {

        bankAuthorizationService.requireAccountAccess(
                authentication, accountNumber);

        return accountService.getAccountByNumber(accountNumber)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    // ADMIN or OWN CUSTOMER: View balance
    @GetMapping("/{accountNumber}/balance")
    public ResponseEntity<Map<String, Object>> getAccountBalance(
            @PathVariable String accountNumber,
            Authentication authentication) {

        bankAuthorizationService.requireAccountAccess(
                authentication, accountNumber);

        AccountResponse account = accountService.getAccountByNumber(accountNumber)
                .orElseThrow(() ->
                        new AccountNotFoundException(
                                "Account not found: " + accountNumber));

        return ResponseEntity.ok(Map.of(
                "accountNumber", account.getAccountNumber(),
                "balance", account.getBalance(),
                "status", account.getStatus()
        ));
    }

    // ADMIN ONLY: Update account status
    @PatchMapping("/{accountNumber}/status")
    public ResponseEntity<AccountResponse> updateAccountStatus(
            @PathVariable String accountNumber,
            @Valid @RequestBody AccountStatusUpdateRequest request,
            Authentication authentication) {

        if (!bankAuthorizationService.isAdmin(authentication)) {
            throw new AccessDeniedException("Admin access required");
        }

        return ResponseEntity.ok(
                accountService.updateAccountStatus(
                        accountNumber, request.getStatus()));
    }

    // ADMIN or OWN CUSTOMER: Deposit money
    @PostMapping("/{accountNumber}/deposit")
    public ResponseEntity<AccountResponse> depositMoney(
            @PathVariable String accountNumber,
            @RequestBody Object requestBody,
            Authentication authentication) {

        bankAuthorizationService.requireAccountAccess(
                authentication, accountNumber);

        ParsedAmountRequest parsed = parseAmountBody(requestBody);

        AccountResponse updatedAccount = accountService.depositMoney(
                parsed.transactionId(),
                accountNumber,
                parsed.amount());

        return ResponseEntity.ok(updatedAccount);
    }

    // ADMIN or OWN CUSTOMER: Withdraw money
    @PostMapping("/{accountNumber}/withdraw")
    public ResponseEntity<AccountResponse> withdrawMoney(
            @PathVariable String accountNumber,
            @RequestBody Object requestBody,
            Authentication authentication) {

        bankAuthorizationService.requireAccountAccess(
                authentication, accountNumber);

        ParsedAmountRequest parsed = parseAmountBody(requestBody);

        AccountResponse updatedAccount = accountService.withdrawMoney(
                parsed.transactionId(),
                accountNumber,
                parsed.amount());

        return ResponseEntity.ok(updatedAccount);
    }

    // ADMIN or OWN CUSTOMER: Transfer from own account
    @PostMapping("/transfer")
    public ResponseEntity<TransactionResponse> transferMoney(
            @Valid @RequestBody TransferRequest request,
            Authentication authentication) {

        bankAuthorizationService.requireAccountAccess(
                authentication, request.getFromAccountNumber());

        return ResponseEntity.ok(
                accountService.transferMoney(request));
    }

    // ADMIN or OWN CUSTOMER: View own account transactions
    @GetMapping("/{accountNumber}/transactions")
    public List<TransactionResponse> getTransactionsByAccountNumber(
            @PathVariable String accountNumber,
            Authentication authentication) {

        bankAuthorizationService.requireAccountAccess(
                authentication, accountNumber);

        return accountService.getTransactionsByAccountNumber(accountNumber);
    }

    private ParsedAmountRequest parseAmountBody(Object requestBody) {

        if (requestBody instanceof Number number) {
            return new ParsedAmountRequest(
                    null,
                    new BigDecimal(number.toString()));
        }

        if (requestBody instanceof Map<?, ?> map) {

            Object txnObj = map.get("transactionId");
            String txnId = txnObj != null ? txnObj.toString() : null;

            Object amtObj = map.get("amount");
            BigDecimal amount = amtObj != null
                    ? new BigDecimal(amtObj.toString())
                    : null;

            return new ParsedAmountRequest(txnId, amount);
        }

        return new ParsedAmountRequest(null, null);
    }

    private record ParsedAmountRequest(
            String transactionId,
            BigDecimal amount) {
    }
}
