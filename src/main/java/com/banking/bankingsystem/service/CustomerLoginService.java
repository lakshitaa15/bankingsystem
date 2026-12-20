
package com.banking.bankingsystem.service;

import com.banking.bankingsystem.entity.Account;
import com.banking.bankingsystem.entity.BankUser;
import com.banking.bankingsystem.entity.Customer;
import com.banking.bankingsystem.entity.enums.CustomerStatus;
import com.banking.bankingsystem.entity.enums.UserRole;

import com.banking.bankingsystem.repository.AccountRepository;
import com.banking.bankingsystem.repository.BankUserRepository;
import com.banking.bankingsystem.repository.CustomerRepository;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.UUID;

@Service
public class CustomerLoginService {

    private final CustomerRepository customerRepository;
    private final BankUserRepository bankUserRepository;
    private final AccountRepository accountRepository;
    private final PasswordEncoder passwordEncoder;

    private final SecureRandom secureRandom = new SecureRandom();

    public CustomerLoginService(
            CustomerRepository customerRepository,
            BankUserRepository bankUserRepository,
            AccountRepository accountRepository,
            PasswordEncoder passwordEncoder) {

        this.customerRepository = customerRepository;
        this.bankUserRepository = bankUserRepository;
        this.accountRepository = accountRepository;
        this.passwordEncoder = passwordEncoder;
    }

    // ADMIN CREATES CUSTOMER LOGIN AND GENERATES OTP
    @Transactional
    public CustomerLoginResult createCustomerLogin(String customerCode) {

        Customer customer = customerRepository
                .findByCustomerCode(customerCode)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Customer not found"));

        if (customer.getStatus() != CustomerStatus.ACTIVE) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Inactive customer cannot receive login activation");
        }

        if (bankUserRepository.existsByCustomer_CustomerCode(customerCode)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Customer login already exists");
        }

        String username = customer.getEmail()
                .trim()
                .toLowerCase(Locale.ROOT);

        if (bankUserRepository.existsByUsername(username)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "This email is already used by another login");
        }

        String otp = String.format(
                Locale.ROOT, "%06d", secureRandom.nextInt(1_000_000));

        BankUser bankUser = new BankUser();

        bankUser.setUsername(username);

        // Temporary random password hash until customer activates login.
        bankUser.setPasswordHash(
                passwordEncoder.encode(UUID.randomUUID().toString()));

        bankUser.setRole(UserRole.CUSTOMER);
        bankUser.setCustomer(customer);
        bankUser.setEnabled(true);
        bankUser.setActivated(false);

        bankUser.setActivationOtpHash(passwordEncoder.encode(otp));
        bankUser.setActivationOtpExpiresAt(
                LocalDateTime.now().plusHours(24));
        bankUser.setActivationOtpAttempts(0);

        bankUserRepository.save(bankUser);

        // OTP is returned only during creation.
        return new CustomerLoginResult(
                username,
                customerCode,
                "CUSTOMER",
                otp,
                "Customer activation created successfully. OTP expires in 24 hours."
        );
    }

    // CUSTOMER ACTIVATES LOGIN USING ACCOUNT NUMBER AND OTP
    @Transactional(noRollbackFor = ResponseStatusException.class)
    public ActivationResult activateCustomer(
            String accountNumber,
            String otp,
            String password,
            String confirmPassword) {

        Account account = accountRepository
                .findByAccountNumber(accountNumber)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Invalid account number"));

        String customerCode = account.getCustomer().getCustomerCode();

        BankUser bankUser = bankUserRepository
                .findByCustomer_CustomerCode(customerCode)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Customer activation not found"));

        if (bankUser.isActivated()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Customer account is already activated");
        }

        if (bankUser.getActivationOtpAttempts() >= 5) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Maximum OTP attempts exceeded. Contact administrator.");
        }

        if (bankUser.getActivationOtpExpiresAt() == null ||
                LocalDateTime.now().isAfter(
                        bankUser.getActivationOtpExpiresAt())) {

            bankUser.setActivationOtpHash(null);
            bankUser.setActivationOtpExpiresAt(null);

            throw new ResponseStatusException(
                    HttpStatus.GONE, "OTP has expired. Contact administrator.");
        }

        if (otp == null ||
                bankUser.getActivationOtpHash() == null ||
                !passwordEncoder.matches(
                        otp, bankUser.getActivationOtpHash())) {

            bankUser.setActivationOtpAttempts(
                    bankUser.getActivationOtpAttempts() + 1);

            if (bankUser.getActivationOtpAttempts() >= 5) {
                bankUser.setActivationOtpHash(null);
                bankUser.setActivationOtpExpiresAt(null);
            }

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED, "Invalid OTP");
        }

        if (password == null ||
                password.length() < 12 ||
                password.length() > 72) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Password must be between 12 and 72 characters");
        }

        if (!password.equals(confirmPassword)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Password and confirm password do not match");
        }

        // Set the customer's permanent password.
        bankUser.setPasswordHash(passwordEncoder.encode(password));
        bankUser.setActivated(true);
        bankUser.setEnabled(true);

        // OTP is permanently invalidated after successful activation.
        bankUser.setActivationOtpHash(null);
        bankUser.setActivationOtpExpiresAt(null);
        bankUser.setActivationOtpAttempts(0);

        return new ActivationResult(
                bankUser.getUsername(),
                customerCode,
                "Customer account activated successfully. You can now log in."
        );
    }

    public record CustomerLoginResult(
            String username,
            String customerCode,
            String role,
            String activationOtp,
            String message
    ) {
    }

    public record ActivationResult(
            String username,
            String customerCode,
            String message
    ) {
    }
}
