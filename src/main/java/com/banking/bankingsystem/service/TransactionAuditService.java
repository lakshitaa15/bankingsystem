package com.banking.bankingsystem.service;

import com.banking.bankingsystem.entity.Account;
import com.banking.bankingsystem.entity.FailedTransaction;
import com.banking.bankingsystem.entity.Transaction;
import com.banking.bankingsystem.entity.TransactionAudit;
import com.banking.bankingsystem.entity.enums.ErrorCategory;
import com.banking.bankingsystem.entity.enums.TransactionStatus;
import com.banking.bankingsystem.repository.AccountRepository;
import com.banking.bankingsystem.repository.FailedTransactionRepository;
import com.banking.bankingsystem.repository.TransactionAuditRepository;
import com.banking.bankingsystem.repository.TransactionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Persists audit and failed transaction records in independent transactions
 * so they survive business transaction rollbacks without causing pool starvation.
 */
@Service
public class TransactionAuditService {

    private static final Logger log = LoggerFactory.getLogger(TransactionAuditService.class);

    private final TransactionRepository transactionRepository;
    private final TransactionAuditRepository transactionAuditRepository;
    private final FailedTransactionRepository failedTransactionRepository;
    private final AccountRepository accountRepository;

    public TransactionAuditService(TransactionRepository transactionRepository,
                                   TransactionAuditRepository transactionAuditRepository,
                                   FailedTransactionRepository failedTransactionRepository,
                                   AccountRepository accountRepository) {
        this.transactionRepository = transactionRepository;
        this.transactionAuditRepository = transactionAuditRepository;
        this.failedTransactionRepository = failedTransactionRepository;
        this.accountRepository = accountRepository;
    }

    public void recordSuccessAudit(String transactionId, String accountNumber, String targetAccountNumber,
                                   String operation, BigDecimal amount, long durationMs, String message) {
        TransactionAudit audit = buildAudit(
                transactionId, accountNumber, targetAccountNumber,
                operation, TransactionStatus.SUCCESS.name(),
                amount, durationMs, ErrorCategory.NONE, message
        );
        transactionAuditRepository.save(audit);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordFailureOutcome(String transactionId, String accountNumber, String targetAccountNumber,
                                     String operation, BigDecimal amount, TransactionStatus status,
                                     ErrorCategory errorCategory, String reason, long durationMs) {
        try {
            Account account = accountNumber != null
                    ? accountRepository.findByAccountNumber(accountNumber).orElse(null)
                    : null;
            Account targetAccount = targetAccountNumber != null
                    ? accountRepository.findByAccountNumber(targetAccountNumber).orElse(null)
                    : null;

            String threadName = Thread.currentThread().getName();
            LocalDateTime now = LocalDateTime.now();

            if (!transactionRepository.existsByTransactionId(transactionId)) {
                Transaction failedTxn = new Transaction();
                failedTxn.setTransactionId(transactionId);
                failedTxn.setAccount(account);
                failedTxn.setTargetAccount(targetAccount);
                failedTxn.setAccountNumber(accountNumber != null ? accountNumber : "UNKNOWN");
                failedTxn.setTargetAccountNumber(targetAccountNumber);
                failedTxn.setTransactionType(operation);
                failedTxn.setAmount(amount != null ? amount : BigDecimal.ZERO);
                failedTxn.setStatus(status);
                failedTxn.setFailureReason(truncate(reason, 500));
                failedTxn.setThreadName(threadName);
                failedTxn.setDurationMs(durationMs);
                failedTxn.setTransactionDate(now);
                transactionRepository.save(failedTxn);
            }

            FailedTransaction failedRecord = new FailedTransaction();
            failedRecord.setTransactionId(transactionId);
            failedRecord.setAccount(account);
            failedRecord.setAccountNumber(accountNumber);
            failedRecord.setTargetAccountNumber(targetAccountNumber);
            failedRecord.setTransactionType(operation);
            failedRecord.setAmount(amount);
            failedRecord.setStatus(status);
            failedRecord.setErrorCategory(errorCategory);
            failedRecord.setFailureReason(truncate(reason, 500));
            failedRecord.setThreadName(threadName);
            failedRecord.setFailedAt(now);
            failedTransactionRepository.save(failedRecord);

            TransactionAudit audit = buildAudit(
                    transactionId, accountNumber, targetAccountNumber,
                    operation, status.name(), amount, durationMs, errorCategory, reason
            );
            transactionAuditRepository.save(audit);
        } catch (Exception ex) {
            log.error("Unable to persist failure audit for txnId={}: {}", transactionId, ex.getMessage());
        }
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordDuplicateAttempt(String transactionId, String accountNumber, String targetAccountNumber,
                                       String operation, BigDecimal amount, String reason, long durationMs) {
        try {
            Account account = accountNumber != null
                    ? accountRepository.findByAccountNumber(accountNumber).orElse(null)
                    : null;

            FailedTransaction failedRecord = new FailedTransaction();
            failedRecord.setTransactionId(transactionId);
            failedRecord.setAccount(account);
            failedRecord.setAccountNumber(accountNumber);
            failedRecord.setTargetAccountNumber(targetAccountNumber);
            failedRecord.setTransactionType(operation);
            failedRecord.setAmount(amount);
            failedRecord.setStatus(TransactionStatus.REJECTED);
            failedRecord.setErrorCategory(ErrorCategory.DUPLICATE_TRANSACTION);
            failedRecord.setFailureReason(truncate(reason, 500));
            failedRecord.setThreadName(Thread.currentThread().getName());
            failedRecord.setFailedAt(LocalDateTime.now());
            failedTransactionRepository.save(failedRecord);

            TransactionAudit audit = buildAudit(
                    transactionId, accountNumber, targetAccountNumber,
                    operation, "DUPLICATE", amount, durationMs,
                    ErrorCategory.DUPLICATE_TRANSACTION, reason
            );
            transactionAuditRepository.save(audit);
        } catch (Exception ex) {
            log.error("Unable to persist duplicate audit for txnId={}: {}", transactionId, ex.getMessage());
        }
    }

    private TransactionAudit buildAudit(String transactionId, String accountNumber, String targetAccountNumber,
                                        String operation, String status, BigDecimal amount,
                                        long durationMs, ErrorCategory errorCategory, String message) {
        TransactionAudit audit = new TransactionAudit();
        audit.setTransactionId(transactionId);
        audit.setAccountNumber(accountNumber);
        audit.setTargetAccountNumber(targetAccountNumber);
        audit.setOperation(operation);
        audit.setStatus(status);
        audit.setAmount(amount);
        audit.setThreadName(Thread.currentThread().getName());
        audit.setDurationMs(durationMs);
        audit.setErrorCategory(errorCategory);
        audit.setMessage(truncate(message, 500));
        audit.setCreatedAt(LocalDateTime.now());
        return audit;
    }

    private String truncate(String value, int maxLen) {
        if (value == null) {
            return null;
        }
        return value.length() <= maxLen ? value : value.substring(0, maxLen);
    }
}
