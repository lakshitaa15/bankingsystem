package com.banking.bankingsystem.repository;

import com.banking.bankingsystem.entity.TransactionAudit;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TransactionAuditRepository extends JpaRepository<TransactionAudit, Long> {

    List<TransactionAudit> findByTransactionIdOrderByCreatedAtDesc(String transactionId);

    List<TransactionAudit> findByAccountNumberOrderByCreatedAtDesc(String accountNumber);
}
