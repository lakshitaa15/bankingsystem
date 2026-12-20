
package com.banking.bankingsystem.security;

import com.banking.bankingsystem.entity.Account;
import com.banking.bankingsystem.entity.BankUser;
import com.banking.bankingsystem.entity.enums.UserRole;

import com.banking.bankingsystem.repository.AccountRepository;
import com.banking.bankingsystem.repository.BankUserRepository;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

import java.util.Objects;

@Service
public class BankAuthorizationService {

    private final BankUserRepository bankUserRepository;
    private final AccountRepository accountRepository;

    public BankAuthorizationService(
            BankUserRepository bankUserRepository,
            AccountRepository accountRepository) {

        this.bankUserRepository = bankUserRepository;
        this.accountRepository = accountRepository;
    }

    // Get currently logged-in user
    private BankUser getCurrentUser(Authentication authentication) {

        if (authentication == null ||
                !authentication.isAuthenticated() ||
                "anonymousUser".equals(authentication.getPrincipal())) {

            throw new AccessDeniedException("Login required");
        }

        return bankUserRepository.findByUsername(authentication.getName())
                .orElseThrow(() ->
                        new AccessDeniedException("User account not found"));
    }

    // Check whether logged-in user is ADMIN
    public boolean isAdmin(Authentication authentication) {

        BankUser user = getCurrentUser(authentication);

        return user.getRole() == UserRole.ADMIN;
    }

    // Customer can access only their own customer profile
    public void requireCustomerAccess(
            Authentication authentication,
            String customerCode) {

        BankUser user = getCurrentUser(authentication);

        if (user.getRole() == UserRole.ADMIN) {
            return;
        }

        if (user.getRole() != UserRole.CUSTOMER ||
                user.getCustomer() == null ||
                !Objects.equals(
                        user.getCustomer().getCustomerCode(),
                        customerCode)) {

            throw new AccessDeniedException(
                    "You cannot access another customer's information");
        }
    }

    // Customer can access only their own account
    public void requireAccountAccess(
            Authentication authentication,
            String accountNumber) {

        BankUser user = getCurrentUser(authentication);

        if (user.getRole() == UserRole.ADMIN) {
            return;
        }

        Account account = accountRepository
                .findByAccountNumber(accountNumber)
                .orElseThrow(() ->
                        new AccessDeniedException("Account access denied"));

        if (user.getRole() != UserRole.CUSTOMER ||
                user.getCustomer() == null ||
                account.getCustomer() == null ||
                !Objects.equals(
                        user.getCustomer().getCustomerCode(),
                        account.getCustomer().getCustomerCode())) {

            throw new AccessDeniedException(
                    "You cannot access another customer's account");
        }
    }

    // For transaction history, either account must belong to the customer
    public void requireTransactionAccess(
            Authentication authentication,
            String sourceAccount,
            String targetAccount) {

        BankUser user = getCurrentUser(authentication);

        if (user.getRole() == UserRole.ADMIN) {
            return;
        }

        if (user.getRole() != UserRole.CUSTOMER ||
                user.getCustomer() == null) {

            throw new AccessDeniedException("Access denied");
        }

        boolean sourceOwned = ownsAccount(user, sourceAccount);
        boolean targetOwned = ownsAccount(user, targetAccount);

        if (!sourceOwned && !targetOwned) {
            throw new AccessDeniedException(
                    "You cannot access this transaction");
        }
    }

    private boolean ownsAccount(BankUser user, String accountNumber) {

        if (accountNumber == null || accountNumber.isBlank()) {
            return false;
        }

        return accountRepository.findByAccountNumber(accountNumber)
                .map(account ->
                        account.getCustomer() != null &&
                                Objects.equals(
                                        account.getCustomer().getCustomerCode(),
                                        user.getCustomer().getCustomerCode()
                                ))
                .orElse(false);
    }
}
