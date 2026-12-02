package com.banking.bankingsystem.controller;

import com.banking.bankingsystem.dto.SimulationReport;
import com.banking.bankingsystem.dto.SimulationRequest;
import com.banking.bankingsystem.service.TransactionSimulatorService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;

@RestController
@RequestMapping("/api/simulator")
public class SimulatorController {

    private final TransactionSimulatorService simulatorService;

    public SimulatorController(TransactionSimulatorService simulatorService) {
        this.simulatorService = simulatorService;
    }

    @PostMapping("/run")
    public ResponseEntity<SimulationReport> runSimulation(@Valid @RequestBody SimulationRequest request) {
        return ResponseEntity.ok(simulatorService.runSimulation(request));
    }

    @PostMapping("/benchmark")
    public ResponseEntity<List<SimulationReport>> runThreadComparisonBenchmark(
            @RequestParam(defaultValue = "50000") int transactionCount,
            @RequestParam(defaultValue = "50") int accountCount) {
        int[] threadCounts = {1, 5, 10, 20};
        List<SimulationReport> reports = new ArrayList<>();
        for (int threads : threadCounts) {
            SimulationRequest req = new SimulationRequest();
            req.setTransactionCount(transactionCount);
            req.setAccountCount(accountCount);
            req.setWorkerThreads(threads);
            req.setIncludeFailureScenarios(true);
            reports.add(simulatorService.runSimulation(req));
        }
        return ResponseEntity.ok(reports);
    }
}
