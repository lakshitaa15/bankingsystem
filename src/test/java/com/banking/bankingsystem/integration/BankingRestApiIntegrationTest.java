package com.banking.bankingsystem.integration;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class BankingRestApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void testEndToEndRestEndpointsAndErrorHandling() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        String custCode = "APICUST-" + suffix;
        String accA = String.valueOf(840_000_000_000L + Math.abs(suffix.hashCode() % 9_000_000));
        String accB = String.valueOf(850_000_000_000L + Math.abs(suffix.hashCode() % 9_000_000));

        // 1. Create Customer
        mockMvc.perform(post("/api/customers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "customerCode": "%s",
                                  "fullName": "API Test Customer",
                                  "email": "api.%s@example.com",
                                  "phone": "+91-9800000001",
                                  "address": "Delhi"
                                }
                                """.formatted(custCode, suffix.toLowerCase())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.customerCode").value(custCode));

        // 2. Create two Accounts linked to Customer
        mockMvc.perform(post("/api/accounts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "customerCode": "%s",
                                  "accountHolderName": "API Test Customer",
                                  "accountNumber": "%s",
                                  "balance": 10000.00
                                }
                                """.formatted(custCode, accA)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        mockMvc.perform(post("/api/accounts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "customerCode": "%s",
                                  "accountHolderName": "API Test Customer",
                                  "accountNumber": "%s",
                                  "balance": 5000.00
                                }
                                """.formatted(custCode, accB)))
                .andExpect(status().isCreated());

        // 3. Deposit with explicit transactionId (idempotency)
        String depTxnId = "API-DEP-" + suffix;
        mockMvc.perform(post("/api/accounts/" + accA + "/deposit")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"transactionId": "%s", "amount": 2000.00}
                                """.formatted(depTxnId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(12000.00));

        // 4. Duplicate transactionId -> 409 Conflict
        mockMvc.perform(post("/api/accounts/" + accA + "/deposit")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"transactionId": "%s", "amount": 2000.00}
                                """.formatted(depTxnId)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCategory").value("DUPLICATE_TRANSACTION"));

        // 5. Transfer A -> B
        mockMvc.perform(post("/api/transactions/transfer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "transactionId": "API-TRF-%s",
                                  "fromAccountNumber": "%s",
                                  "toAccountNumber": "%s",
                                  "amount": 2000.00
                                }
                                """.formatted(suffix, accA, accB)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCESS"));

        // 6. Verify balances
        mockMvc.perform(get("/api/accounts/" + accA + "/balance"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(10000.00));
        mockMvc.perform(get("/api/accounts/" + accB + "/balance"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(7000.00));

        // 7. Freeze account B and verify withdrawal is rejected
        mockMvc.perform(patch("/api/accounts/" + accB + "/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"FROZEN\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("FROZEN"));

        mockMvc.perform(post("/api/accounts/" + accB + "/withdraw")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\": 100.00}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCategory").value("ACCOUNT_INACTIVE"));

        // 8. Check reports, audit, and failed-transactions endpoints
        mockMvc.perform(get("/api/reports/top-accounts"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/reports/customer-history/" + custCode))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/transactions/" + depTxnId + "/audit"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].transactionId").value(depTxnId));
        mockMvc.perform(get("/api/transactions/failed"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].transactionId").exists());
    }
}
