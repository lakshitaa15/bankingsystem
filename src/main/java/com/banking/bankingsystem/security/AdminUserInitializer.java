
package com.banking.bankingsystem.security;

import com.banking.bankingsystem.entity.BankUser;
import com.banking.bankingsystem.entity.enums.UserRole;
import com.banking.bankingsystem.repository.BankUserRepository;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class AdminUserInitializer implements CommandLineRunner {

    private final BankUserRepository bankUserRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${ADMIN_USERNAME:}")
    private String adminUsername;

    @Value("${ADMIN_PASSWORD:}")
    private String adminPassword;

    public AdminUserInitializer(
            BankUserRepository bankUserRepository,
            PasswordEncoder passwordEncoder) {
        this.bankUserRepository = bankUserRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {

        if (adminUsername.isBlank() || adminPassword.isBlank()) {
            System.out.println("Admin credentials not configured.");
            return;
        }

        BankUser admin = bankUserRepository
                .findByUsername(adminUsername)
                .orElseGet(BankUser::new);

        admin.setUsername(adminUsername);
        admin.setPasswordHash(passwordEncoder.encode(adminPassword));
        admin.setRole(UserRole.ADMIN);
        admin.setEnabled(true);
        admin.setActivated(true);

        bankUserRepository.save(admin);

        System.out.println("Admin account password initialized successfully.");
    }
}
