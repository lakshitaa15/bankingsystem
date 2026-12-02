package com.banking.bankingsystem.dto;

import java.time.LocalDateTime;

public class ErrorResponse {

    private LocalDateTime timestamp;
    private int status;
    private String error;
    private String errorCategory;
    private String transactionId;
    private String message;

    public ErrorResponse() {
    }

    public ErrorResponse(int status, String error, String errorCategory, String transactionId, String message) {
        this.timestamp = LocalDateTime.now();
        this.status = status;
        this.error = error;
        this.errorCategory = errorCategory;
        this.transactionId = transactionId;
        this.message = message;
    }

    public LocalDateTime getTimestamp() {
        return timestamp;
    }

    public int getStatus() {
        return status;
    }

    public String getError() {
        return error;
    }

    public String getErrorCategory() {
        return errorCategory;
    }

    public String getTransactionId() {
        return transactionId;
    }

    public String getMessage() {
        return message;
    }
}
