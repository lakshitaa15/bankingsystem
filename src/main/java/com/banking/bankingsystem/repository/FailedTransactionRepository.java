package com.banking.bankingsystem.repository;

import com.banking.bankingsystem.entity.FailedTransaction;
import com.banking.bankingsystem.entity.enums.ErrorCategory;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface FailedTransactionRepository extends JpaRepository<FailedTransaction, Long> {

    List<FailedTransaction> findAllByOrderByFailedAtDesc(Pageable pageable);

    List<FailedTransaction> findByAccountNumberOrderByFailedAtDesc(String accountNumber);

    List<FailedTransaction> findByErrorCategoryOrderByFailedAtDesc(ErrorCategory errorCategory);
}
