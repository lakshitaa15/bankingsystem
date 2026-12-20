
package com.banking.bankingsystem.controller;

import com.banking.bankingsystem.dto.AmountRequest;
import com.banking.bankingsystem.dto.FailedTransactionResponse;
import com.banking.bankingsystem.dto.TransactionCommand;
import com.banking.bankingsystem.dto.TransactionResponse;
import com.banking.bankingsystem.dto.TransferRequest;

import com.banking.bankingsystem.entity.FailedTransaction;
import com.banking.bankingsystem.entity.Transaction;
import com.banking.bankingsystem.entity.TransactionAudit;

import com.banking.bankingsystem.repository.FailedTransactionRepository;
import com.banking.bankingsystem.repository.TransactionAuditRepository;
import com.banking.bankingsystem.repository.TransactionRepository;

import com.banking.bankingsystem.security.BankAuthorizationService;

import com.banking.bankingsystem.service.AccountService;
import com.banking.bankingsystem.service.ConcurrentTransactionProcessor;
import com.banking.bankingsystem.service.ConcurrentTransactionProcessor.BatchExecutionResult;

import jakarta.validation.Valid;

import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/transactions")
public class TransactionController {

    private final AccountService accountService;
    private final ConcurrentTransactionProcessor concurrentProcessor;

    private final TransactionRepository transactionRepository;
    private final TransactionAuditRepository transactionAuditRepository;
    private final FailedTransactionRepository failedTransactionRepository;

    private final BankAuthorizationService bankAuthorizationService;

    // Constructor
    public TransactionController(
            AccountService accountService,
            ConcurrentTransactionProcessor concurrentProcessor,
            TransactionRepository transactionRepository,
            TransactionAuditRepository transactionAuditRepository,
            FailedTransactionRepository failedTransactionRepository,
            BankAuthorizationService bankAuthorizationService) {

        this.accountService = accountService;
        this.concurrentProcessor = concurrentProcessor;
        this.transactionRepository = transactionRepository;
        this.transactionAuditRepository = transactionAuditRepository;
        this.failedTransactionRepository = failedTransactionRepository;
        this.bankAuthorizationService = bankAuthorizationService;
    }

    // DEPOSIT MONEY
    // Admin can deposit into any account.
    // Customer can deposit only into their own account.

    @PostMapping("/{accountNumber}/deposit")
    public ResponseEntity<TransactionResponse> deposit(
            @PathVariable String accountNumber,
            @RequestBody AmountRequest request,
            Authentication authentication) {

        bankAuthorizationService.requireAccountAccess(
                authentication,
                accountNumber
        );

        return ResponseEntity.ok(
                accountService.depositWithReceipt(
                        request.getTransactionId(),
                        accountNumber,
                        request.getAmount()
                )
        );
    }

    // WITHDRAW MONEY
    // Customer can withdraw only from their own account.

    @PostMapping("/{accountNumber}/withdraw")
    public ResponseEntity<TransactionResponse> withdraw(
            @PathVariable String accountNumber,
            @RequestBody AmountRequest request,
            Authentication authentication) {

        bankAuthorizationService.requireAccountAccess(
                authentication,
                accountNumber
        );

        return ResponseEntity.ok(
                accountService.withdrawWithReceipt(
                        request.getTransactionId(),
                        accountNumber,
                        request.getAmount()
                )
        );
    }

    // TRANSFER MONEY
    // Customer can transfer money only FROM their own account.
    // Destination account can belong to another customer.

    @PostMapping("/transfer")
    public ResponseEntity<TransactionResponse> transfer(
            @Valid @RequestBody TransferRequest request,
            Authentication authentication) {

        bankAuthorizationService.requireAccountAccess(
                authentication,
                request.getFromAccountNumber()
        );

        return ResponseEntity.ok(
                accountService.transferMoney(request)
        );
    }

    // BATCH TRANSACTION PROCESSING
    // Only Admin can run batch processing and simulations.

    @PostMapping("/batch")
    public ResponseEntity<BatchExecutionResult> processBatch(
            @RequestBody List<TransactionCommand> commands,
            @RequestParam(defaultValue = "10") int workers,
            Authentication authentication) {

        if (!bankAuthorizationService.isAdmin(authentication)) {
            throw new AccessDeniedException(
                    "Only Admin can process batch transactions"
            );
        }

        return ResponseEntity.ok(
                concurrentProcessor.processBatch(commands, workers)
        );
    }

    // VIEW TRANSACTION DETAILS
    // Admin can view all transactions.
    // Customer can view details of transactions originating
    // from their own account.

    @GetMapping("/{transactionId}")
    public ResponseEntity<TransactionResponse> getByTransactionId(
            @PathVariable String transactionId,
            Authentication authentication) {

        return transactionRepository.findByTransactionId(transactionId)

                .map(transaction -> {

                    bankAuthorizationService.requireAccountAccess(
                            authentication,
                            transaction.getAccountNumber()
                    );

                    return toResponse(transaction);
                })

                .map(ResponseEntity::ok)

                .orElseGet(() ->
                        ResponseEntity.notFound().build()
                );
    }

    // VIEW AUDIT LOGS
    // Only Admin can access audit logs.

    @GetMapping("/{transactionId}/audit")
    public List<TransactionAudit> getAuditLogs(
            @PathVariable String transactionId,
            Authentication authentication) {

        if (!bankAuthorizationService.isAdmin(authentication)) {
            throw new AccessDeniedException(
                    "Only Admin can access transaction audit logs"
            );
        }

        return transactionAuditRepository
                .findByTransactionIdOrderByCreatedAtDesc(transactionId);
    }

    // VIEW FAILED TRANSACTIONS
    // Only Admin can view failed transaction records.

    @GetMapping("/failed")
    public List<FailedTransactionResponse> getFailedTransactions(
            @RequestParam(defaultValue = "100") int limit,
            Authentication authentication) {

        if (!bankAuthorizationService.isAdmin(authentication)) {
            throw new AccessDeniedException(
                    "Only Admin can view failed transactions"
            );
        }

        int boundedLimit = Math.max(1, Math.min(limit, 5000));

        return failedTransactionRepository
                .findAllByOrderByFailedAtDesc(
                        PageRequest.of(0, boundedLimit)
                )
                .stream()
                .map(this::toFailedResponse)
                .toList();
    }

    // CONVERT FAILED TRANSACTION ENTITY TO RESPONSE DTO

    private FailedTransactionResponse toFailedResponse(
            FailedTransaction f) {

        return new FailedTransactionResponse(
                f.getId(),
                f.getTransactionId(),
                f.getAccountNumber(),
                f.getTargetAccountNumber(),
                f.getTransactionType(),
                f.getAmount(),
                f.getStatus() != null
                        ? f.getStatus().name()
                        : null,
                f.getErrorCategory() != null
                        ? f.getErrorCategory().name()
                        : null,
                f.getFailureReason(),
                f.getThreadName(),
                f.getFailedAt()
        );
    }

    // CONVERT TRANSACTION ENTITY TO RESPONSE DTO

    private TransactionResponse toResponse(Transaction t) {

        return new TransactionResponse(
                t.getId(),
                t.getTransactionId(),
                t.getAccountNumber(),
                t.getTargetAccountNumber(),
                t.getTransactionType(),
                t.getAmount(),
                t.getStatus() != null
                        ? t.getStatus().name()
                        : "SUCCESS",
                t.getFailureReason(),
                t.getBalanceBefore(),
                t.getBalanceAfter(),
                t.getThreadName(),
                t.getDurationMs(),
                t.getTransactionDate()
        );
    }
}
