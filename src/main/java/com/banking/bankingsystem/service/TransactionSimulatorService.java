package com.banking.bankingsystem.service;

import com.banking.bankingsystem.dto.SimulationReport;
import com.banking.bankingsystem.dto.SimulationRequest;
import com.banking.bankingsystem.dto.TransactionCommand;
import com.banking.bankingsystem.entity.Account;
import com.banking.bankingsystem.entity.Customer;
import com.banking.bankingsystem.entity.enums.AccountStatus;
import com.banking.bankingsystem.entity.enums.AccountType;
import com.banking.bankingsystem.entity.enums.CustomerStatus;
import com.banking.bankingsystem.entity.enums.TransactionType;
import com.banking.bankingsystem.repository.AccountRepository;
import com.banking.bankingsystem.repository.CustomerRepository;
import com.banking.bankingsystem.service.ConcurrentTransactionProcessor.BatchExecutionResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;

/**
 * Generates and executes high-volume simulated banking workloads (50,000+ transactions)
 * and verifies mathematical balance conservation invariants after concurrent execution.
 */
@Service
public class TransactionSimulatorService {

    private static final Logger log = LoggerFactory.getLogger(TransactionSimulatorService.class);
    private static final BigDecimal INITIAL_ACCOUNT_BALANCE = new BigDecimal("100000.00");

    private final CustomerRepository customerRepository;
    private final AccountRepository accountRepository;
    private final ConcurrentTransactionProcessor processor;
    private final JdbcTemplate jdbcTemplate;

    public TransactionSimulatorService(CustomerRepository customerRepository,
                                       AccountRepository accountRepository,
                                       ConcurrentTransactionProcessor processor,
                                       JdbcTemplate jdbcTemplate) {
        this.customerRepository = customerRepository;
        this.accountRepository = accountRepository;
        this.processor = processor;
        this.jdbcTemplate = jdbcTemplate;
    }

    public SimulationReport runSimulation(SimulationRequest request) {
        String batchId = UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        int accountCount = request.getAccountCount();
        int transactionCount = request.getTransactionCount();
        int workers = request.getWorkerThreads();

        log.info("Preparing simulation batchId={} accounts={} transactions={} workers={}",
                batchId, accountCount, transactionCount, workers);

        List<String> simAccountNumbers = prepareSimulationAccounts(batchId, accountCount);
        BigDecimal initialTotalBalance = INITIAL_ACCOUNT_BALANCE
                .multiply(BigDecimal.valueOf(simAccountNumbers.size()))
                .setScale(2, RoundingMode.HALF_UP);

        List<TransactionCommand> commands = generateCommands(
                batchId, simAccountNumbers, transactionCount, request.isIncludeFailureScenarios());

        BatchExecutionResult batchResult = processor.processBatch(commands, workers);

        String txnPrefix = "SIM-" + batchId + "-%";
        BigDecimal netDeposits = jdbcTemplate.queryForObject(
                "SELECT COALESCE(SUM(amount), 0.00) FROM transactions "
                        + "WHERE transaction_id LIKE ? AND transaction_type = 'DEPOSIT' AND status = 'SUCCESS'",
                BigDecimal.class, txnPrefix);
        BigDecimal netWithdrawals = jdbcTemplate.queryForObject(
                "SELECT COALESCE(SUM(amount), 0.00) FROM transactions "
                        + "WHERE transaction_id LIKE ? AND transaction_type = 'WITHDRAWAL' AND status = 'SUCCESS'",
                BigDecimal.class, txnPrefix);

        BigDecimal expectedTotalBalance = initialTotalBalance
                .add(netDeposits != null ? netDeposits : BigDecimal.ZERO)
                .subtract(netWithdrawals != null ? netWithdrawals : BigDecimal.ZERO)
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal actualTotalBalance = sumBalances(simAccountNumbers);
        boolean invariantPreserved = expectedTotalBalance.compareTo(actualTotalBalance) == 0;

        log.info("Completed simulation batchId={} workers={} total={} success={} failed={} rejected={} "
                        + "timeMs={} tps={} invariantPreserved={}",
                batchId, workers, batchResult.totalTransactions(), batchResult.successCount(),
                batchResult.failedCount(), batchResult.rejectedCount(),
                batchResult.totalTimeMs(), String.format("%.2f", batchResult.tps()), invariantPreserved);

        return new SimulationReport(
                batchResult.workerThreads(),
                batchResult.totalTransactions(),
                batchResult.successCount(),
                batchResult.failedCount(),
                batchResult.rejectedCount(),
                batchResult.totalTimeMs(),
                batchResult.totalTimeSeconds(),
                batchResult.tps(),
                batchResult.avgLatencyMs(),
                batchResult.p95LatencyMs(),
                expectedTotalBalance,
                actualTotalBalance,
                invariantPreserved
        );
    }

    private List<String> prepareSimulationAccounts(String batchId, int count) {
        String customerCode = "SIMCUST-" + batchId;
        Customer customer = new Customer();
        customer.setCustomerCode(customerCode);
        customer.setFullName("Simulation Batch " + batchId);
        customer.setEmail("sim." + batchId.toLowerCase() + "@banking.local");
        customer.setPhone("+91-9000000000");
        customer.setStatus(CustomerStatus.ACTIVE);
        Customer savedCustomer = customerRepository.save(customer);

        long baseNumeric = 700_000_000_000L + (Math.abs(batchId.hashCode()) % 100_000) * 10_000L;
        List<Account> accounts = new ArrayList<>(count);
        List<String> numbers = new ArrayList<>(count);

        for (int i = 0; i < count; i++) {
            String accNum = String.valueOf(baseNumeric + i);
            Account account = new Account();
            account.setCustomer(savedCustomer);
            account.setAccountHolderName("Sim User " + batchId + "-" + i);
            account.setAccountNumber(accNum);
            account.setAccountType(AccountType.SAVINGS);
            account.setBalance(INITIAL_ACCOUNT_BALANCE);
            account.setStatus(AccountStatus.ACTIVE);
            accounts.add(account);
            numbers.add(accNum);
        }
        accountRepository.saveAll(accounts);
        return numbers;
    }

    private List<TransactionCommand> generateCommands(String batchId,
                                                      List<String> accountNumbers,
                                                      int count,
                                                      boolean includeFailures) {
        Random random = new Random(42L);
        List<TransactionCommand> commands = new ArrayList<>(count);
        int numAccounts = accountNumbers.size();

        for (int i = 0; i < count; i++) {
            String txnId = "SIM-" + batchId + "-" + String.format("%06d", i);
            int roll = random.nextInt(100);
            String acc = accountNumbers.get(random.nextInt(numAccounts));

            if (includeFailures && i % 50 == 48) {
                // Intentional insufficient balance failure
                commands.add(new TransactionCommand(
                        txnId, TransactionType.WITHDRAWAL, acc, null, new BigDecimal("99999999.00")));
            } else if (includeFailures && i % 100 == 99) {
                // Intentional invalid negative amount rejection
                commands.add(new TransactionCommand(
                        txnId, TransactionType.DEPOSIT, acc, null, new BigDecimal("-25.00")));
            } else if (roll < 40) {
                BigDecimal amt = BigDecimal.valueOf(10 + random.nextInt(491)).setScale(2, RoundingMode.HALF_UP);
                commands.add(new TransactionCommand(txnId, TransactionType.DEPOSIT, acc, null, amt));
            } else if (roll < 75) {
                BigDecimal amt = BigDecimal.valueOf(10 + random.nextInt(291)).setScale(2, RoundingMode.HALF_UP);
                commands.add(new TransactionCommand(txnId, TransactionType.WITHDRAWAL, acc, null, amt));
            } else {
                int idxA = random.nextInt(numAccounts);
                int idxB = (idxA + 1 + random.nextInt(numAccounts - 1)) % numAccounts;
                BigDecimal amt = BigDecimal.valueOf(10 + random.nextInt(241)).setScale(2, RoundingMode.HALF_UP);
                commands.add(new TransactionCommand(
                        txnId, TransactionType.TRANSFER, accountNumbers.get(idxA), accountNumbers.get(idxB), amt));
            }
        }
        return commands;
    }

    private BigDecimal sumBalances(List<String> accountNumbers) {
        return accountNumbers.stream()
                .map(num -> accountRepository.findByAccountNumber(num).map(Account::getBalance).orElse(BigDecimal.ZERO))
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
    }
}
