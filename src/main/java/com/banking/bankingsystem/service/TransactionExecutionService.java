package com.banking.bankingsystem.service;

import com.banking.bankingsystem.dto.TransactionResponse;
import com.banking.bankingsystem.entity.Account;
import com.banking.bankingsystem.entity.Transaction;
import com.banking.bankingsystem.entity.enums.ErrorCategory;
import com.banking.bankingsystem.entity.enums.TransactionStatus;
import com.banking.bankingsystem.entity.enums.TransactionType;
import com.banking.bankingsystem.exception.AccountInactiveException;
import com.banking.bankingsystem.exception.AccountNotFoundException;
import com.banking.bankingsystem.exception.DuplicateTransactionException;
import com.banking.bankingsystem.exception.InsufficientBalanceException;
import com.banking.bankingsystem.exception.InvalidTransactionException;
import com.banking.bankingsystem.repository.AccountRepository;
import com.banking.bankingsystem.repository.TransactionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Executes core ACID banking operations inside database transactions using
 * PostgreSQL pessimistic row locking (SELECT ... FOR UPDATE) and deterministic lock ordering.
 */
@Service
public class TransactionExecutionService {

    private final AccountRepository accountRepository;
    private final TransactionRepository transactionRepository;
    private final TransactionAuditService transactionAuditService;

    public TransactionExecutionService(AccountRepository accountRepository,
                                       TransactionRepository transactionRepository,
                                       TransactionAuditService transactionAuditService) {
        this.accountRepository = accountRepository;
        this.transactionRepository = transactionRepository;
        this.transactionAuditService = transactionAuditService;
    }

    @Transactional
    public TransactionResponse executeDeposit(String transactionId, String accountNumber,
                                              BigDecimal amount, long startNanos) {
        validateAmount(amount, "Deposit", transactionId);
        ensureNotDuplicate(transactionId);

        Account account = accountRepository.findByAccountNumberForUpdate(accountNumber)
                .orElseThrow(() -> new AccountNotFoundException(
                        "Account not found: " + accountNumber, transactionId));

        ensureAccountActive(account, transactionId);

        BigDecimal balanceBefore = account.getBalance();
        BigDecimal balanceAfter = balanceBefore.add(amount);
        account.setBalance(balanceAfter);
        accountRepository.save(account);

        long durationMs = elapsedMs(startNanos);
        Transaction saved = saveSuccessTransaction(
                transactionId, account, null, accountNumber, null,
                TransactionType.DEPOSIT, amount, balanceBefore, balanceAfter, durationMs
        );
        transactionAuditService.recordSuccessAudit(
                transactionId, accountNumber, null, TransactionType.DEPOSIT.name(),
                amount, durationMs, "Deposit committed successfully"
        );
        return toResponse(saved);
    }

    @Transactional
    public TransactionResponse executeWithdrawal(String transactionId, String accountNumber,
                                                 BigDecimal amount, long startNanos) {
        validateAmount(amount, "Withdrawal", transactionId);
        ensureNotDuplicate(transactionId);

        Account account = accountRepository.findByAccountNumberForUpdate(accountNumber)
                .orElseThrow(() -> new AccountNotFoundException(
                        "Account not found: " + accountNumber, transactionId));

        ensureAccountActive(account, transactionId);

        BigDecimal balanceBefore = account.getBalance();
        if (balanceBefore.compareTo(amount) < 0) {
            throw new InsufficientBalanceException(
                    "Insufficient balance in account " + accountNumber
                            + ". Available=" + balanceBefore + ", Requested=" + amount,
                    transactionId
            );
        }

        BigDecimal balanceAfter = balanceBefore.subtract(amount);
        account.setBalance(balanceAfter);
        accountRepository.save(account);

        long durationMs = elapsedMs(startNanos);
        Transaction saved = saveSuccessTransaction(
                transactionId, account, null, accountNumber, null,
                TransactionType.WITHDRAWAL, amount, balanceBefore, balanceAfter, durationMs
        );
        transactionAuditService.recordSuccessAudit(
                transactionId, accountNumber, null, TransactionType.WITHDRAWAL.name(),
                amount, durationMs, "Withdrawal committed successfully"
        );
        return toResponse(saved);
    }

    @Transactional
    public TransactionResponse executeTransfer(String transactionId, String fromAccountNumber,
                                               String toAccountNumber, BigDecimal amount, long startNanos) {
        validateAmount(amount, "Transfer", transactionId);
        if (fromAccountNumber == null || fromAccountNumber.isBlank()
                || toAccountNumber == null || toAccountNumber.isBlank()) {
            throw new InvalidTransactionException(
                    "Both source and target account numbers are required",
                    ErrorCategory.VALIDATION_ERROR, transactionId);
        }
        if (fromAccountNumber.equals(toAccountNumber)) {
            throw new InvalidTransactionException(
                    "Source and target account cannot be the same: " + fromAccountNumber,
                    ErrorCategory.VALIDATION_ERROR, transactionId);
        }
        ensureNotDuplicate(transactionId);

        // Lock accounts in deterministic lexicographical order to eliminate circular-wait deadlocks.
        String firstNumber = fromAccountNumber.compareTo(toAccountNumber) <= 0
                ? fromAccountNumber : toAccountNumber;
        String secondNumber = fromAccountNumber.compareTo(toAccountNumber) <= 0
                ? toAccountNumber : fromAccountNumber;

        Account firstLocked = accountRepository.findByAccountNumberForUpdate(firstNumber)
                .orElseThrow(() -> new AccountNotFoundException(
                        "Account not found: " + firstNumber, transactionId));
        Account secondLocked = accountRepository.findByAccountNumberForUpdate(secondNumber)
                .orElseThrow(() -> new AccountNotFoundException(
                        "Account not found: " + secondNumber, transactionId));

        Account fromAccount = firstNumber.equals(fromAccountNumber) ? firstLocked : secondLocked;
        Account toAccount = firstNumber.equals(toAccountNumber) ? firstLocked : secondLocked;

        ensureAccountActive(fromAccount, transactionId);

        BigDecimal fromBalanceBefore = fromAccount.getBalance();
        if (fromBalanceBefore.compareTo(amount) < 0) {
            throw new InsufficientBalanceException(
                    "Insufficient balance in source account " + fromAccountNumber
                            + ". Available=" + fromBalanceBefore + ", Requested=" + amount,
                    transactionId
            );
        }

        // Perform debit first, then validate target account and perform credit so any failure
        // demonstrates full atomic rollback of the debit.
        BigDecimal fromBalanceAfter = fromBalanceBefore.subtract(amount);
        fromAccount.setBalance(fromBalanceAfter);
        accountRepository.save(fromAccount);

        ensureAccountActive(toAccount, transactionId);

        BigDecimal toBalanceAfter = toAccount.getBalance().add(amount);
        toAccount.setBalance(toBalanceAfter);
        accountRepository.save(toAccount);

        long durationMs = elapsedMs(startNanos);
        Transaction saved = saveSuccessTransaction(
                transactionId, fromAccount, toAccount, fromAccountNumber, toAccountNumber,
                TransactionType.TRANSFER, amount, fromBalanceBefore, fromBalanceAfter, durationMs
        );
        transactionAuditService.recordSuccessAudit(
                transactionId, fromAccountNumber, toAccountNumber, TransactionType.TRANSFER.name(),
                amount, durationMs, "Atomic transfer committed successfully"
        );
        return toResponse(saved);
    }

    private void validateAmount(BigDecimal amount, String operation, String transactionId) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidTransactionException(
                    operation + " amount must be greater than zero",
                    ErrorCategory.VALIDATION_ERROR, transactionId);
        }
    }

    private void ensureNotDuplicate(String transactionId) {
        if (transactionRepository.existsByTransactionId(transactionId)) {
            throw new DuplicateTransactionException(
                    "Duplicate transaction ID detected: " + transactionId, transactionId);
        }
    }

    private void ensureAccountActive(Account account, String transactionId) {
        if (!account.isActive()) {
            throw new AccountInactiveException(
                    "Account " + account.getAccountNumber() + " is " + account.getStatus()
                            + " and cannot perform transactions",
                    transactionId
            );
        }
    }

    private Transaction saveSuccessTransaction(String transactionId, Account account, Account targetAccount,
                                               String accountNumber, String targetAccountNumber,
                                               TransactionType type, BigDecimal amount,
                                               BigDecimal balanceBefore, BigDecimal balanceAfter,
                                               long durationMs) {
        Transaction transaction = new Transaction();
        transaction.setTransactionId(transactionId);
        transaction.setAccount(account);
        transaction.setTargetAccount(targetAccount);
        transaction.setAccountNumber(accountNumber);
        transaction.setTargetAccountNumber(targetAccountNumber);
        transaction.setTransactionType(type);
        transaction.setAmount(amount);
        transaction.setStatus(TransactionStatus.SUCCESS);
        transaction.setBalanceBefore(balanceBefore);
        transaction.setBalanceAfter(balanceAfter);
        transaction.setThreadName(Thread.currentThread().getName());
        transaction.setDurationMs(durationMs);
        transaction.setTransactionDate(LocalDateTime.now());
        return transactionRepository.save(transaction);
    }

    private long elapsedMs(long startNanos) {
        return (System.nanoTime() - startNanos) / 1_000_000L;
    }

    private TransactionResponse toResponse(Transaction t) {
        return new TransactionResponse(
                t.getId(),
                t.getTransactionId(),
                t.getAccountNumber(),
                t.getTargetAccountNumber(),
                t.getTransactionType(),
                t.getAmount(),
                t.getStatus() != null ? t.getStatus().name() : TransactionStatus.SUCCESS.name(),
                t.getFailureReason(),
                t.getBalanceBefore(),
                t.getBalanceAfter(),
                t.getThreadName(),
                t.getDurationMs(),
                t.getTransactionDate()
        );
    }
}
