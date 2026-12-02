package com.banking.bankingsystem.repository;

import com.banking.bankingsystem.entity.Transaction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface TransactionRepository extends JpaRepository<Transaction, Long> {

    Optional<Transaction> findByTransactionId(String transactionId);

    boolean existsByTransactionId(String transactionId);

    List<Transaction> findByAccountNumberOrderByTransactionDateDesc(String accountNumber);

    List<Transaction> findByAccountNumberOrTargetAccountNumberOrderByTransactionDateDesc(
            String accountNumber, String targetAccountNumber);

    @Query("""
            SELECT t FROM Transaction t
            JOIN Account a ON (t.accountNumber = a.accountNumber OR t.targetAccountNumber = a.accountNumber)
            WHERE a.customer.customerCode = :customerCode
            ORDER BY t.transactionDate DESC
            """)
    List<Transaction> findCustomerTransactionHistory(@Param("customerCode") String customerCode);
}
