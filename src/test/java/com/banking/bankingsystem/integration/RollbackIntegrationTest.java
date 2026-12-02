package com.banking.bankingsystem.integration;

import com.banking.bankingsystem.dto.AccountRequest;
import com.banking.bankingsystem.dto.TransferRequest;
import com.banking.bankingsystem.entity.Account;
import com.banking.bankingsystem.entity.Transaction;
import com.banking.bankingsystem.entity.enums.AccountStatus;
import com.banking.bankingsystem.entity.enums.TransactionStatus;
import com.banking.bankingsystem.exception.AccountInactiveException;
import com.banking.bankingsystem.repository.AccountRepository;
import com.banking.bankingsystem.repository.FailedTransactionRepository;
import com.banking.bankingsystem.repository.TransactionRepository;
import com.banking.bankingsystem.service.AccountService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class RollbackIntegrationTest {

    @Autowired
    private AccountService accountService;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private TransactionRepository transactionRepository;

    @Autowired
    private FailedTransactionRepository failedTransactionRepository;

    @Test
    void testTransferRollsBackDebitWhenCreditAccountIsInactive() {
        String accA = uniqueAccountNumber();
        String accB = uniqueAccountNumber();
        String txnId = "RB-INACT-" + UUID.randomUUID();

        createTestAccount("Source Active", accA, new BigDecimal("10000.00"), AccountStatus.ACTIVE);
        createTestAccount("Target Inactive", accB, new BigDecimal("5000.00"), AccountStatus.INACTIVE);

        assertThrows(AccountInactiveException.class, () ->
                accountService.transferMoney(new TransferRequest(txnId, accA, accB, new BigDecimal("2000.00"))));

        Account afterA = accountRepository.findByAccountNumber(accA).orElseThrow();
        Account afterB = accountRepository.findByAccountNumber(accB).orElseThrow();

        // Debit on A must be completely rolled back!
        assertEquals(0, new BigDecimal("10000.00").compareTo(afterA.getBalance()));
        assertEquals(0, new BigDecimal("5000.00").compareTo(afterB.getBalance()));

        // Failure & audit records must still be persisted independently
        Transaction recordedTxn = transactionRepository.findByTransactionId(txnId).orElseThrow();
        assertEquals(TransactionStatus.REJECTED, recordedTxn.getStatus());
        assertNotNull(recordedTxn.getFailureReason());

        assertFalse(failedTransactionRepository.findByAccountNumberOrderByFailedAtDesc(accA).isEmpty());
    }

    @Test
    void testStatusChangeBlocksSubsequentTransactions() {
        String accNum = uniqueAccountNumber();
        createTestAccount("Status Toggle User", accNum, new BigDecimal("5000.00"), AccountStatus.ACTIVE);

        accountService.updateAccountStatus(accNum, AccountStatus.FROZEN);

        assertThrows(AccountInactiveException.class, () ->
                accountService.withdrawMoney("FROZEN-WD-" + accNum, accNum, new BigDecimal("100.00")));

        Account unchanged = accountRepository.findByAccountNumber(accNum).orElseThrow();
        assertEquals(0, new BigDecimal("5000.00").compareTo(unchanged.getBalance()));
    }

    private void createTestAccount(String holder, String accNum, BigDecimal balance, AccountStatus status) {
        AccountRequest request = new AccountRequest();
        request.setAccountHolderName(holder);
        request.setAccountNumber(accNum);
        request.setBalance(balance);
        request.setStatus(status);
        accountService.createAccount(request);
    }

    private String uniqueAccountNumber() {
        long val = 820_000_000_000L + Math.abs(UUID.randomUUID().toString().hashCode() % 90_000_000);
        return String.valueOf(val);
    }
}
