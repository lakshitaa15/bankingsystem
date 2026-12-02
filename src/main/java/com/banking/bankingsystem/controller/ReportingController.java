package com.banking.bankingsystem.controller;

import com.banking.bankingsystem.service.ReportingService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/reports")
public class ReportingController {

    private final ReportingService reportingService;

    public ReportingController(ReportingService reportingService) {
        this.reportingService = reportingService;
    }

    @GetMapping("/top-accounts")
    public List<Map<String, Object>> getTop10Accounts() {
        return reportingService.getTop10AccountsByVolume();
    }

    @GetMapping("/failed-by-reason")
    public List<Map<String, Object>> getFailedByReason() {
        return reportingService.getFailedTransactionsGroupedByReason();
    }

    @GetMapping("/daily-summary")
    public List<Map<String, Object>> getDailySummary() {
        return reportingService.getDailyTransactionAmountsByType();
    }

    @GetMapping("/active-accounts")
    public List<Map<String, Object>> getAccountsAboveThreshold(
            @RequestParam(defaultValue = "10") int minTransactions) {
        return reportingService.getAccountsWithMoreThanNTransactions(minTransactions);
    }

    @GetMapping("/customer-history/{customerCode}")
    public List<Map<String, Object>> getCustomerHistory(@PathVariable String customerCode) {
        return reportingService.getCompleteCustomerHistory(customerCode);
    }
}
