
package com.banking.bankingsystem.repository;

import com.banking.bankingsystem.entity.BankUser;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface BankUserRepository extends JpaRepository<BankUser, Long> {

    @EntityGraph(attributePaths = "customer")
    Optional<BankUser> findByUsername(String username);

    @EntityGraph(attributePaths = "customer")
    Optional<BankUser> findByCustomer_CustomerCode(String customerCode);

    boolean existsByUsername(String username);

    boolean existsByCustomer_CustomerCode(String customerCode);
}
