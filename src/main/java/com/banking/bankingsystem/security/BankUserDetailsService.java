
package com.banking.bankingsystem.security;

import com.banking.bankingsystem.entity.Account;
import com.banking.bankingsystem.entity.BankUser;
import com.banking.bankingsystem.repository.AccountRepository;
import com.banking.bankingsystem.repository.BankUserRepository;

import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import org.springframework.stereotype.Service;

@Service
public class BankUserDetailsService implements UserDetailsService {

    private final BankUserRepository bankUserRepository;
    private final AccountRepository accountRepository;

    public BankUserDetailsService(
            BankUserRepository bankUserRepository,
            AccountRepository accountRepository) {

        this.bankUserRepository = bankUserRepository;
        this.accountRepository = accountRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String loginId)
            throws UsernameNotFoundException {

        BankUser bankUser;

        // First check whether the input is an existing username.
        bankUser = bankUserRepository.findByUsername(loginId)
                .orElse(null);

        // If not found, check whether it is an account number.
        if (bankUser == null) {

            Account account = accountRepository
                    .findByAccountNumber(loginId)
                    .orElseThrow(() ->
                            new UsernameNotFoundException(
                                    "Invalid username or account number"
                            )
                    );

            String customerCode =
                    account.getCustomer().getCustomerCode();

            bankUser = bankUserRepository
                    .findByCustomer_CustomerCode(customerCode)
                    .orElseThrow(() ->
                            new UsernameNotFoundException(
                                    "Customer login not found"
                            )
                    );
        }

        return User.builder()
                // Keep canonical username for session and AuthController.
                .username(bankUser.getUsername())
                .password(bankUser.getPasswordHash())
                .roles(bankUser.getRole().name())
                .disabled(!bankUser.isEnabled() || !bankUser.isActivated())
                .build();
    }
}
