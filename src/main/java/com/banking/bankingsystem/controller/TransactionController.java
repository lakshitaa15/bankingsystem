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
import com.banking.bankingsystem.service.AccountService;
import com.banking.bankingsystem.service.ConcurrentTransactionProcessor;
import com.banking.bankingsystem.service.ConcurrentTransactionProcessor.BatchExecutionResult;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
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

    public TransactionController(AccountService accountService,
                                 ConcurrentTransactionProcessor concurrentProcessor,
                                 TransactionRepository transactionRepository,
                                 TransactionAuditRepository transactionAuditRepository,
                                 FailedTransactionRepository failedTransactionRepository) {
        this.accountService = accountService;
        this.concurrentProcessor = concurrentProcessor;
        this.transactionRepository = transactionRepository;
        this.transactionAuditRepository = transactionAuditRepository;
        this.failedTransactionRepository = failedTransactionRepository;
    }

    @PostMapping("/{accountNumber}/deposit")
    public ResponseEntity<TransactionResponse> deposit(
            @PathVariable String accountNumber,
            @RequestBody AmountRequest request) {
        return ResponseEntity.ok(
                accountService.depositWithReceipt(request.getTransactionId(), accountNumber, request.getAmount()));
    }

    @PostMapping("/{accountNumber}/withdraw")
    public ResponseEntity<TransactionResponse> withdraw(
            @PathVariable String accountNumber,
            @RequestBody AmountRequest request) {
        return ResponseEntity.ok(
                accountService.withdrawWithReceipt(request.getTransactionId(), accountNumber, request.getAmount()));
    }

    @PostMapping("/transfer")
    public ResponseEntity<TransactionResponse> transfer(@Valid @RequestBody TransferRequest request) {
        return ResponseEntity.ok(accountService.transferMoney(request));
    }

    @PostMapping("/batch")
    public ResponseEntity<BatchExecutionResult> processBatch(
            @RequestBody List<TransactionCommand> commands,
            @RequestParam(defaultValue = "10") int workers) {
        return ResponseEntity.ok(concurrentProcessor.processBatch(commands, workers));
    }

    @GetMapping("/{transactionId}")
    public ResponseEntity<TransactionResponse> getByTransactionId(@PathVariable String transactionId) {
        return transactionRepository.findByTransactionId(transactionId)
                .map(this::toResponse)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @GetMapping("/{transactionId}/audit")
    public List<TransactionAudit> getAuditLogs(@PathVariable String transactionId) {
        return transactionAuditRepository.findByTransactionIdOrderByCreatedAtDesc(transactionId);
    }

    @GetMapping("/failed")
    public List<FailedTransactionResponse> getFailedTransactions(
            @RequestParam(defaultValue = "100") int limit) {
        int boundedLimit = Math.max(1, Math.min(limit, 5000));
        return failedTransactionRepository.findAllByOrderByFailedAtDesc(PageRequest.of(0, boundedLimit))
                .stream()
                .map(this::toFailedResponse)
                .toList();
    }

    private FailedTransactionResponse toFailedResponse(FailedTransaction f) {
        return new FailedTransactionResponse(
                f.getId(),
                f.getTransactionId(),
                f.getAccountNumber(),
                f.getTargetAccountNumber(),
                f.getTransactionType(),
                f.getAmount(),
                f.getStatus() != null ? f.getStatus().name() : null,
                f.getErrorCategory() != null ? f.getErrorCategory().name() : null,
                f.getFailureReason(),
                f.getThreadName(),
                f.getFailedAt()
        );
    }

    private TransactionResponse toResponse(Transaction t) {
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
