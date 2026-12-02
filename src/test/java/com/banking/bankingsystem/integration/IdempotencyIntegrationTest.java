package com.banking.bankingsystem.integration;

import com.banking.bankingsystem.dto.AccountRequest;
import com.banking.bankingsystem.entity.Account;
import com.banking.bankingsystem.exception.DuplicateTransactionException;
import com.banking.bankingsystem.repository.AccountRepository;
import com.banking.bankingsystem.repository.TransactionAuditRepository;
import com.banking.bankingsystem.service.AccountService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class IdempotencyIntegrationTest {

    @Autowired
    private AccountService accountService;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private TransactionAuditRepository auditRepository;

    @Test
    void testDuplicateTransactionIdDoesNotUpdateBalanceTwice() {
        String accNum = uniqueAccountNumber();
        String txnId = "IDEMP-SEQ-" + UUID.randomUUID();
        createTestAccount("Idempotency User", accNum, new BigDecimal("1000.00"));

        accountService.depositMoney(txnId, accNum, new BigDecimal("1000.00"));

        assertThrows(DuplicateTransactionException.class,
                () -> accountService.depositMoney(txnId, accNum, new BigDecimal("1000.00")));

        Account account = accountRepository.findByAccountNumber(accNum).orElseThrow();
        assertEquals(0, new BigDecimal("2000.00").compareTo(account.getBalance()),
                "Balance must reflect the deposit only once");

        assertTrue(auditRepository.findByTransactionIdOrderByCreatedAtDesc(txnId)
                .stream().anyMatch(a -> "DUPLICATE".equals(a.getStatus())));
    }

    @Test
    void testConcurrentDuplicateSubmissionsOnlyProcessOnce() throws Exception {
        String accNum = uniqueAccountNumber();
        String txnId = "IDEMP-CONC-" + UUID.randomUUID();
        createTestAccount("Concurrent Idempotency User", accNum, new BigDecimal("5000.00"));

        int threads = 10;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger successCount = new AtomicInteger();
        AtomicInteger duplicateCount = new AtomicInteger();
        List<Future<?>> futures = new ArrayList<>();

        try {
            for (int i = 0; i < threads; i++) {
                futures.add(pool.submit(() -> {
                    start.await();
                    try {
                        accountService.depositMoney(txnId, accNum, new BigDecimal("1000.00"));
                        successCount.incrementAndGet();
                    } catch (DuplicateTransactionException ex) {
                        duplicateCount.incrementAndGet();
                    }
                    return null;
                }));
            }
            start.countDown();
            for (Future<?> f : futures) {
                f.get(20, TimeUnit.SECONDS);
            }
        } finally {
            pool.shutdownNow();
        }

        assertEquals(1, successCount.get());
        assertEquals(threads - 1, duplicateCount.get());

        Account account = accountRepository.findByAccountNumber(accNum).orElseThrow();
        assertEquals(0, new BigDecimal("6000.00").compareTo(account.getBalance()));
    }

    private void createTestAccount(String holder, String accNum, BigDecimal balance) {
        AccountRequest request = new AccountRequest();
        request.setAccountHolderName(holder);
        request.setAccountNumber(accNum);
        request.setBalance(balance);
        accountService.createAccount(request);
    }

    private String uniqueAccountNumber() {
        long val = 810_000_000_000L + Math.abs(UUID.randomUUID().toString().hashCode() % 90_000_000);
        return String.valueOf(val);
    }
}
