package com.banking.bankingsystem.logging;

import com.banking.bankingsystem.entity.enums.ErrorCategory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * Emits structured transaction logs with SLF4J MDC fields:
 * timestamp, transactionId, accountNumber, threadName, operation, result, durationMs, errorCategory.
 */
@Component
public class StructuredTransactionLogger {

    private static final Logger log = LoggerFactory.getLogger(StructuredTransactionLogger.class);

    public void logStarted(String transactionId, String accountNumber, String operation, BigDecimal amount) {
        if (!log.isDebugEnabled()) {
            return;
        }
        withMdc(transactionId, accountNumber, operation, "STARTED", 0L, ErrorCategory.NONE,
                () -> log.debug("Processing {} amount={}", operation, amount));
    }

    public void logSuccess(String transactionId, String accountNumber, String operation,
                           BigDecimal amount, long durationMs) {
        withMdc(transactionId, accountNumber, operation, "SUCCESS", durationMs, ErrorCategory.NONE,
                () -> log.info("Completed {} amount={}", operation, amount));
    }

    public void logRejected(String transactionId, String accountNumber, String operation,
                            BigDecimal amount, long durationMs, ErrorCategory errorCategory, String reason) {
        withMdc(transactionId, accountNumber, operation, "REJECTED", durationMs, errorCategory,
                () -> log.warn("Rejected {} amount={} reason={}", operation, amount, reason));
    }

    public void logFailed(String transactionId, String accountNumber, String operation,
                          BigDecimal amount, long durationMs, ErrorCategory errorCategory, String reason) {
        withMdc(transactionId, accountNumber, operation, "FAILED", durationMs, errorCategory,
                () -> log.error("Failed {} amount={} reason={}", operation, amount, reason));
    }

    private void withMdc(String transactionId, String accountNumber, String operation,
                         String result, long durationMs, ErrorCategory errorCategory, Runnable action) {
        MDC.put("transactionId", safe(transactionId));
        MDC.put("accountNumber", safe(accountNumber));
        MDC.put("operation", safe(operation));
        MDC.put("result", safe(result));
        MDC.put("durationMs", String.valueOf(durationMs));
        MDC.put("errorCategory", errorCategory != null ? errorCategory.name() : ErrorCategory.NONE.name());
        try {
            action.run();
        } finally {
            MDC.remove("transactionId");
            MDC.remove("accountNumber");
            MDC.remove("operation");
            MDC.remove("result");
            MDC.remove("durationMs");
            MDC.remove("errorCategory");
        }
    }

    private String safe(String value) {
        return value != null && !value.isBlank() ? value : "N/A";
    }
}
