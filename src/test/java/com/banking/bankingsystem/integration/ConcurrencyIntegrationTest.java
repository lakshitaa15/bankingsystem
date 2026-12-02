package com.banking.bankingsystem.integration;

import com.banking.bankingsystem.dto.AccountRequest;
import com.banking.bankingsystem.dto.TransferRequest;
import com.banking.bankingsystem.entity.Account;
import com.banking.bankingsystem.exception.InsufficientBalanceException;
import com.banking.bankingsystem.repository.AccountRepository;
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
class ConcurrencyIntegrationTest {

    @Autowired
    private AccountService accountService;

    @Autowired
    private AccountRepository accountRepository;

    @Test
    void testConcurrentWithdrawalsNeverOverdrawBalance() throws Exception {
        String accNum = uniqueAccountNumber();
        createTestAccount("Race Test User", accNum, new BigDecimal("10000.00"));

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger successCount = new AtomicInteger();
        AtomicInteger insufficientCount = new AtomicInteger();

        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<?> f1 = pool.submit(() -> {
                ready.countDown();
                start.await();
                try {
                    accountService.withdrawMoney("RACE-A-" + accNum, accNum, new BigDecimal("7000.00"));
                    successCount.incrementAndGet();
                } catch (InsufficientBalanceException ex) {
                    insufficientCount.incrementAndGet();
                }
                return null;
            });

            Future<?> f2 = pool.submit(() -> {
                ready.countDown();
                start.await();
                try {
                    accountService.withdrawMoney("RACE-B-" + accNum, accNum, new BigDecimal("5000.00"));
                    successCount.incrementAndGet();
                } catch (InsufficientBalanceException ex) {
                    insufficientCount.incrementAndGet();
                }
                return null;
            });

            assertTrue(ready.await(5, TimeUnit.SECONDS));
            start.countDown();
            f1.get(15, TimeUnit.SECONDS);
            f2.get(15, TimeUnit.SECONDS);
        } finally {
            pool.shutdownNow();
        }

        assertEquals(1, successCount.get(), "Exactly one withdrawal must succeed");
        assertEquals(1, insufficientCount.get(), "Second withdrawal must fail with InsufficientBalanceException");

        Account finalAcc = accountRepository.findByAccountNumber(accNum).orElseThrow();
        assertTrue(finalAcc.getBalance().compareTo(BigDecimal.ZERO) >= 0, "Balance must never be negative");
        assertTrue(
                finalAcc.getBalance().compareTo(new BigDecimal("3000.00")) == 0
                        || finalAcc.getBalance().compareTo(new BigDecimal("5000.00")) == 0,
                "Balance must be either 3000.00 or 5000.00, was " + finalAcc.getBalance()
        );
    }

    @Test
    void testTwentyThreadsConcurrentDepositsAndWithdrawalsPreserveExactBalance() throws Exception {
        String accNum = uniqueAccountNumber();
        BigDecimal initial = new BigDecimal("50000.00");
        createTestAccount("Hot Account User", accNum, initial);

        int threads = 20;
        int opsPerThread = 10; // 200 concurrent ops
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<BigDecimal>> futures = new ArrayList<>();

        try {
            for (int i = 0; i < threads * opsPerThread; i++) {
                final int idx = i;
                futures.add(pool.submit(() -> {
                    start.await();
                    if (idx % 2 == 0) {
                        BigDecimal amt = new BigDecimal("100.00");
                        accountService.depositMoney("HOT-DEP-" + accNum + "-" + idx, accNum, amt);
                        return amt;
                    } else {
                        BigDecimal amt = new BigDecimal("50.00");
                        accountService.withdrawMoney("HOT-WD-" + accNum + "-" + idx, accNum, amt);
                        return amt.negate();
                    }
                }));
            }
            start.countDown();

            BigDecimal netChange = BigDecimal.ZERO;
            for (Future<BigDecimal> future : futures) {
                netChange = netChange.add(future.get(30, TimeUnit.SECONDS));
            }

            BigDecimal expected = initial.add(netChange);
            Account finalAcc = accountRepository.findByAccountNumber(accNum).orElseThrow();
            assertEquals(0, expected.compareTo(finalAcc.getBalance()),
                    "Expected=" + expected + " Actual=" + finalAcc.getBalance());
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void testBidirectionalConcurrentTransfersDeadlockFreeAndConserveMoney() throws Exception {
        String accA = uniqueAccountNumber();
        String accB = uniqueAccountNumber();
        BigDecimal initialEach = new BigDecimal("50000.00");
        createTestAccount("Transfer User A", accA, initialEach);
        createTestAccount("Transfer User B", accB, initialEach);

        int totalTransfers = 100;
        ExecutorService pool = Executors.newFixedThreadPool(20);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<?>> futures = new ArrayList<>();

        try {
            for (int i = 0; i < totalTransfers; i++) {
                final int idx = i;
                futures.add(pool.submit(() -> {
                    start.await();
                    String from = (idx % 2 == 0) ? accA : accB;
                    String to = (idx % 2 == 0) ? accB : accA;
                    accountService.transferMoney(new TransferRequest(
                            "DL-TRF-" + accA + "-" + idx, from, to, new BigDecimal("25.00")));
                    return null;
                }));
            }
            start.countDown();

            for (Future<?> f : futures) {
                f.get(30, TimeUnit.SECONDS);
            }
        } finally {
            pool.shutdownNow();
        }

        Account finalA = accountRepository.findByAccountNumber(accA).orElseThrow();
        Account finalB = accountRepository.findByAccountNumber(accB).orElseThrow();
        BigDecimal totalFinal = finalA.getBalance().add(finalB.getBalance());
        assertEquals(0, new BigDecimal("100000.00").compareTo(totalFinal),
                "Total balance across A+B must remain strictly conserved");
    }

    private void createTestAccount(String holder, String accNum, BigDecimal balance) {
        AccountRequest request = new AccountRequest();
        request.setAccountHolderName(holder);
        request.setAccountNumber(accNum);
        request.setBalance(balance);
        accountService.createAccount(request);
    }

    private String uniqueAccountNumber() {
        long val = 800_000_000_000L + Math.abs(UUID.randomUUID().toString().hashCode() % 90_000_000);
        return String.valueOf(val);
    }
}
