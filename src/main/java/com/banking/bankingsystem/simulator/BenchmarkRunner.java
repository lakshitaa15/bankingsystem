package com.banking.bankingsystem.simulator;

import com.banking.bankingsystem.dto.SimulationReport;
import com.banking.bankingsystem.dto.SimulationRequest;
import com.banking.bankingsystem.service.TransactionSimulatorService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Optional CLI runner activated with --banking.benchmark.enabled=true
 * to execute 50,000+ transaction benchmarks across 1, 5, 10, and 20 worker threads.
 */
@Component
@ConditionalOnProperty(name = "banking.benchmark.enabled", havingValue = "true")
public class BenchmarkRunner implements CommandLineRunner {

    private final TransactionSimulatorService simulatorService;

    public BenchmarkRunner(TransactionSimulatorService simulatorService) {
        this.simulatorService = simulatorService;
    }

    @Override
    public void run(String... args) {
        int txnCount = Integer.getInteger("benchmark.transactions", 50000);
        int accountCount = Integer.getInteger("benchmark.accounts", 50);
        int[] threadCounts = {1, 5, 10, 20};

        List<SimulationReport> results = new ArrayList<>();
        System.out.println("=== BANKING PERFORMANCE BENCHMARK (" + txnCount + " transactions, " + accountCount + " accounts) ===");

        for (int threads : threadCounts) {
            SimulationRequest request = new SimulationRequest();
            request.setTransactionCount(txnCount);
            request.setAccountCount(accountCount);
            request.setWorkerThreads(threads);
            request.setIncludeFailureScenarios(true);

            SimulationReport report = simulatorService.runSimulation(request);
            results.add(report);
            System.out.printf(
                    "BENCHMARK_ROW|threads=%d|total=%d|success=%d|failed=%d|rejected=%d|timeMs=%d|timeSec=%.3f|tps=%.2f|avgMs=%.2f|p95Ms=%d|expected=%s|actual=%s|invariant=%s%n",
                    report.getWorkerThreads(),
                    report.getTotalTransactions(),
                    report.getSuccessCount(),
                    report.getFailedCount(),
                    report.getRejectedCount(),
                    report.getTotalTimeMs(),
                    report.getTotalTimeSeconds(),
                    report.getTps(),
                    report.getAvgLatencyMs(),
                    report.getP95LatencyMs(),
                    report.getExpectedTotalBalance(),
                    report.getActualTotalBalance(),
                    report.isBalanceInvariantPreserved()
            );
        }
        System.out.println("=== BENCHMARK COMPLETE (" + results.size() + " runs) ===");
    }
}
