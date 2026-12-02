package com.banking.bankingsystem.service;

import com.banking.bankingsystem.dto.AccountRequest;
import com.banking.bankingsystem.dto.AccountResponse;
import com.banking.bankingsystem.dto.TransactionResponse;
import com.banking.bankingsystem.dto.TransferRequest;
import com.banking.bankingsystem.entity.Account;
import com.banking.bankingsystem.entity.Customer;
import com.banking.bankingsystem.entity.Transaction;
import com.banking.bankingsystem.entity.enums.AccountStatus;
import com.banking.bankingsystem.exception.AccountInactiveException;
import com.banking.bankingsystem.exception.AccountNotFoundException;
import com.banking.bankingsystem.exception.DuplicateTransactionException;
import com.banking.bankingsystem.exception.InsufficientBalanceException;
import com.banking.bankingsystem.exception.InvalidTransactionException;
import com.banking.bankingsystem.logging.StructuredTransactionLogger;
import com.banking.bankingsystem.repository.AccountRepository;
import com.banking.bankingsystem.repository.CustomerRepository;
import com.banking.bankingsystem.repository.TransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class AccountServiceTest {

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private CustomerRepository customerRepository;

    @Mock
    private TransactionRepository transactionRepository;

    @Mock
    private TransactionAuditService transactionAuditService;

    @Mock
    private StructuredTransactionLogger structuredLogger;

    private TransactionExecutionService executionService;
    private AccountService accountService;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        executionService = new TransactionExecutionService(
                accountRepository, transactionRepository, transactionAuditService);
        accountService = new AccountService(
                accountRepository, customerRepository, transactionRepository,
                executionService, transactionAuditService, structuredLogger);
    }

    @Test
    void testCreateAccount() {
        AccountRequest request = new AccountRequest();
        request.setAccountHolderName("Aman Sharma");
        request.setAccountNumber("100005");
        request.setBalance(new BigDecimal("2000"));

        when(accountRepository.existsByAccountNumber("100005")).thenReturn(false);
        when(customerRepository.findByCustomerCode("CUST-100005")).thenReturn(Optional.empty());
        when(customerRepository.save(any(Customer.class))).thenAnswer(inv -> {
            Customer c = inv.getArgument(0);
            c.setId(10L);
            return c;
        });
        when(accountRepository.save(any(Account.class))).thenAnswer(inv -> {
            Account account = inv.getArgument(0);
            account.setId(3L);
            return account;
        });

        AccountResponse response = accountService.createAccount(request);

        assertNotNull(response);
        assertEquals("Aman Sharma", response.getAccountHolderName());
        assertEquals("100005", response.getAccountNumber());
        assertEquals(new BigDecimal("2000"), response.getBalance());
        assertEquals("ACTIVE", response.getStatus());
        verify(accountRepository, times(1)).save(any(Account.class));
    }

    @Test
    void testCreateDuplicateAccount() {
        AccountRequest request = new AccountRequest();
        request.setAccountHolderName("Aman Sharma");
        request.setAccountNumber("100005");
        request.setBalance(new BigDecimal("2000"));

        when(accountRepository.existsByAccountNumber("100005")).thenReturn(true);

        assertThrows(IllegalArgumentException.class, () -> accountService.createAccount(request));
        verify(accountRepository, never()).save(any(Account.class));
    }

    @Test
    void testDepositMoney() {
        Account account = buildAccount(1L, "Rahul Sharma", "100001", new BigDecimal("5000"), AccountStatus.ACTIVE);

        when(transactionRepository.existsByTransactionId("TXN-DEP-1")).thenReturn(false);
        when(accountRepository.findByAccountNumberForUpdate("100001")).thenReturn(Optional.of(account));
        when(accountRepository.findByAccountNumber("100001")).thenReturn(Optional.of(account));
        when(accountRepository.save(any(Account.class))).thenAnswer(inv -> inv.getArgument(0));
        when(transactionRepository.save(any(Transaction.class))).thenAnswer(inv -> inv.getArgument(0));

        AccountResponse response = accountService.depositMoney("TXN-DEP-1", "100001", new BigDecimal("1000"));

        assertEquals(new BigDecimal("6000"), response.getBalance());
        verify(accountRepository, times(1)).save(account);
        verify(transactionRepository, times(1)).save(any(Transaction.class));
        verify(transactionAuditService, times(1))
                .recordSuccessAudit(eq("TXN-DEP-1"), eq("100001"), isNull(), eq("DEPOSIT"),
                        eq(new BigDecimal("1000")), anyLong(), anyString());
    }

    @Test
    void testWithdrawMoney() {
        Account account = buildAccount(1L, "Rahul Sharma", "100001", new BigDecimal("5000"), AccountStatus.ACTIVE);

        when(transactionRepository.existsByTransactionId("TXN-WD-1")).thenReturn(false);
        when(accountRepository.findByAccountNumberForUpdate("100001")).thenReturn(Optional.of(account));
        when(accountRepository.findByAccountNumber("100001")).thenReturn(Optional.of(account));
        when(accountRepository.save(any(Account.class))).thenAnswer(inv -> inv.getArgument(0));
        when(transactionRepository.save(any(Transaction.class))).thenAnswer(inv -> inv.getArgument(0));

        AccountResponse response = accountService.withdrawMoney("TXN-WD-1", "100001", new BigDecimal("500"));

        assertEquals(new BigDecimal("4500"), response.getBalance());
        verify(accountRepository, times(1)).save(account);
        verify(transactionRepository, times(1)).save(any(Transaction.class));
    }

    @Test
    void testWithdrawWithInsufficientBalance() {
        Account account = buildAccount(1L, "Rahul Sharma", "100001", new BigDecimal("1000"), AccountStatus.ACTIVE);

        when(transactionRepository.existsByTransactionId("TXN-WD-FAIL")).thenReturn(false);
        when(accountRepository.findByAccountNumberForUpdate("100001")).thenReturn(Optional.of(account));

        assertThrows(InsufficientBalanceException.class,
                () -> accountService.withdrawMoney("TXN-WD-FAIL", "100001", new BigDecimal("2000")));

        verify(accountRepository, never()).save(any(Account.class));
        verify(transactionAuditService, times(1))
                .recordFailureOutcome(eq("TXN-WD-FAIL"), eq("100001"), isNull(), eq("WITHDRAWAL"),
                        eq(new BigDecimal("2000")), any(), any(), anyString(), anyLong());
    }

    @Test
    void testTransferMoneySuccess() {
        Account accA = buildAccount(1L, "Rahul", "100001", new BigDecimal("10000"), AccountStatus.ACTIVE);
        Account accB = buildAccount(2L, "Priya", "100003", new BigDecimal("5000"), AccountStatus.ACTIVE);

        when(transactionRepository.existsByTransactionId("TXN-TRF-1")).thenReturn(false);
        when(accountRepository.findByAccountNumberForUpdate("100001")).thenReturn(Optional.of(accA));
        when(accountRepository.findByAccountNumberForUpdate("100003")).thenReturn(Optional.of(accB));
        when(accountRepository.save(any(Account.class))).thenAnswer(inv -> inv.getArgument(0));
        when(transactionRepository.save(any(Transaction.class))).thenAnswer(inv -> inv.getArgument(0));

        TransactionResponse response = accountService.transferMoney(
                new TransferRequest("TXN-TRF-1", "100001", "100003", new BigDecimal("2000")));

        assertEquals("SUCCESS", response.getStatus());
        assertEquals(new BigDecimal("8000"), accA.getBalance());
        assertEquals(new BigDecimal("7000"), accB.getBalance());
        verify(accountRepository, times(2)).save(any(Account.class));
    }

    @Test
    void testInactiveAccountRejected() {
        Account inactive = buildAccount(5L, "Vikram", "100006", new BigDecimal("2000"), AccountStatus.INACTIVE);

        when(transactionRepository.existsByTransactionId("TXN-INACT")).thenReturn(false);
        when(accountRepository.findByAccountNumberForUpdate("100006")).thenReturn(Optional.of(inactive));

        assertThrows(AccountInactiveException.class,
                () -> accountService.depositMoney("TXN-INACT", "100006", new BigDecimal("500")));
        verify(accountRepository, never()).save(any(Account.class));
    }

    @Test
    void testDuplicateTransactionRejected() {
        when(transactionRepository.existsByTransactionId("TXN1001")).thenReturn(true);

        assertThrows(DuplicateTransactionException.class,
                () -> accountService.depositMoney("TXN1001", "100001", new BigDecimal("1000")));
        verify(accountRepository, never()).save(any(Account.class));
        verify(transactionAuditService, times(1))
                .recordDuplicateAttempt(eq("TXN1001"), eq("100001"), isNull(), eq("DEPOSIT"),
                        eq(new BigDecimal("1000")), anyString(), anyLong());
    }

    @Test
    void testGetTransactionsByAccountNumber() {
        Transaction transaction = new Transaction();
        transaction.setTransactionId("TXN-1");
        transaction.setAccountNumber("100001");
        transaction.setTransactionType("DEPOSIT");
        transaction.setAmount(new BigDecimal("1000"));
        transaction.setTransactionDate(LocalDateTime.now());

        when(accountRepository.existsByAccountNumber("100001")).thenReturn(true);
        when(transactionRepository.findByAccountNumberOrTargetAccountNumberOrderByTransactionDateDesc("100001", "100001"))
                .thenReturn(List.of(transaction));

        List<TransactionResponse> transactions = accountService.getTransactionsByAccountNumber("100001");

        assertEquals(1, transactions.size());
        assertEquals("DEPOSIT", transactions.get(0).getTransactionType());
        assertEquals(new BigDecimal("1000"), transactions.get(0).getAmount());
    }

    @Test
    void testGetTransactionsForNonExistingAccount() {
        when(accountRepository.existsByAccountNumber("999999")).thenReturn(false);

        assertThrows(AccountNotFoundException.class,
                () -> accountService.getTransactionsByAccountNumber("999999"));
        verify(transactionRepository, never())
                .findByAccountNumberOrTargetAccountNumberOrderByTransactionDateDesc(anyString(), anyString());
    }

    @Test
    void testDepositWithZeroAmount() {
        assertThrows(InvalidTransactionException.class,
                () -> accountService.depositMoney("TXN-ZERO-D", "100001", BigDecimal.ZERO));
        verify(accountRepository, never()).save(any(Account.class));
    }

    @Test
    void testDepositWithNegativeAmount() {
        assertThrows(InvalidTransactionException.class,
                () -> accountService.depositMoney("TXN-NEG-D", "100001", new BigDecimal("-500")));
        verify(accountRepository, never()).save(any(Account.class));
    }

    @Test
    void testWithdrawWithZeroAmount() {
        assertThrows(InvalidTransactionException.class,
                () -> accountService.withdrawMoney("TXN-ZERO-W", "100001", BigDecimal.ZERO));
        verify(accountRepository, never()).save(any(Account.class));
    }

    @Test
    void testWithdrawWithNegativeAmount() {
        assertThrows(InvalidTransactionException.class,
                () -> accountService.withdrawMoney("TXN-NEG-W", "100001", new BigDecimal("-500")));
        verify(accountRepository, never()).save(any(Account.class));
    }

    private Account buildAccount(Long id, String name, String number, BigDecimal balance, AccountStatus status) {
        Account account = new Account();
        account.setId(id);
        account.setAccountHolderName(name);
        account.setAccountNumber(number);
        account.setBalance(balance);
        account.setStatus(status);
        return account;
    }
}
