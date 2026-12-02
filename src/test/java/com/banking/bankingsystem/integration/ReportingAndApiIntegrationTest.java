package com.banking.bankingsystem.integration;

import com.banking.bankingsystem.dto.AccountRequest;
import com.banking.bankingsystem.dto.CustomerRequest;
import com.banking.bankingsystem.dto.CustomerResponse;
import com.banking.bankingsystem.dto.TransactionCommand;
import com.banking.bankingsystem.dto.TransferRequest;
import com.banking.bankingsystem.entity.enums.TransactionType;
import com.banking.bankingsystem.service.AccountService;
import com.banking.bankingsystem.service.ConcurrentTransactionProcessor;
import com.banking.bankingsystem.service.ConcurrentTransactionProcessor.BatchExecutionResult;
import com.banking.bankingsystem.service.CustomerService;
import com.banking.bankingsystem.service.ReportingService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class ReportingAndApiIntegrationTest {

    @Autowired
    private CustomerService customerService;

    @Autowired
    private AccountService accountService;

    @Autowired
    private ConcurrentTransactionProcessor processor;

    @Autowired
    private ReportingService reportingService;

    @Test
    void testCustomerLifecycleAndSqlReports() {
        String suffix = UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        CustomerRequest custReq = new CustomerRequest();
        custReq.setCustomerCode("CUST-" + suffix);
        custReq.setFullName("Integration Customer " + suffix);
        custReq.setEmail("cust." + suffix.toLowerCase() + "@example.com");
        custReq.setPhone("+91-9999988888");
        custReq.setAddress("Chennai, India");

        CustomerResponse customer = customerService.createCustomer(custReq);
        assertNotNull(customer.getId());

        String acc1 = uniqueAccountNumber();
        String acc2 = uniqueAccountNumber();

        AccountRequest req1 = new AccountRequest();
        req1.setCustomerCode(customer.getCustomerCode());
        req1.setAccountHolderName(customer.getFullName());
        req1.setAccountNumber(acc1);
        req1.setBalance(new BigDecimal("10000.00"));
        accountService.createAccount(req1);

        AccountRequest req2 = new AccountRequest();
        req2.setCustomerCode(customer.getCustomerCode());
        req2.setAccountHolderName(customer.getFullName());
        req2.setAccountNumber(acc2);
        req2.setBalance(new BigDecimal("5000.00"));
        accountService.createAccount(req2);

        List<TransactionCommand> commands = List.of(
                new TransactionCommand("BATCH-" + suffix + "-1", TransactionType.DEPOSIT, acc1, null, new BigDecimal("500.00")),
                new TransactionCommand("BATCH-" + suffix + "-2", TransactionType.WITHDRAWAL, acc1, null, new BigDecimal("200.00")),
                new TransactionCommand("BATCH-" + suffix + "-3", TransactionType.TRANSFER, acc1, acc2, new BigDecimal("1000.00"))
        );

        BatchExecutionResult batch = processor.processBatch(commands, 3);
        assertEquals(3, batch.successCount());
        assertEquals(0, batch.failedCount());

        assertEquals(2, customerService.getAccountsByCustomerCode(customer.getCustomerCode()).size());
        assertFalse(customerService.getCustomerTransactionHistory(customer.getCustomerCode()).isEmpty());

        assertNotNull(reportingService.getTop10AccountsByVolume());
        assertNotNull(reportingService.getFailedTransactionsGroupedByReason());
        assertNotNull(reportingService.getDailyTransactionAmountsByType());
        assertNotNull(reportingService.getAccountsWithMoreThanNTransactions(1));
        assertFalse(reportingService.getCompleteCustomerHistory(customer.getCustomerCode()).isEmpty());
    }

    private String uniqueAccountNumber() {
        long val = 830_000_000_000L + Math.abs(UUID.randomUUID().toString().hashCode() % 90_000_000);
        return String.valueOf(val);
    }
}
