
package com.banking.bankingsystem.security;

import com.banking.bankingsystem.entity.BankUser;
import com.banking.bankingsystem.repository.BankUserRepository;

import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import org.springframework.stereotype.Service;

@Service
public class BankUserDetailsService implements UserDetailsService {

    private final BankUserRepository bankUserRepository;

    public BankUserDetailsService(BankUserRepository bankUserRepository) {
        this.bankUserRepository = bankUserRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String username)
            throws UsernameNotFoundException {

        BankUser bankUser = bankUserRepository.findByUsername(username)
                .orElseThrow(() ->
                        new UsernameNotFoundException("User not found: " + username)
                );

        return User.builder()
                .username(bankUser.getUsername())
                .password(bankUser.getPasswordHash())
                .roles(bankUser.getRole().name())
                .disabled(!bankUser.isEnabled())
                .build();
    }
}
