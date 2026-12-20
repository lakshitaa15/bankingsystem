
package com.banking.bankingsystem.entity;

import com.banking.bankingsystem.entity.enums.UserRole;
import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "bank_users")
public class BankUser {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 150)
    private String username;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private UserRole role;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "customer_id", unique = true)
    private Customer customer;

    @Column(nullable = false)
    private boolean enabled = true;

    @Column(nullable = false)
    private boolean activated = true;

    @Column(name = "activation_otp_hash")
    private String activationOtpHash;

    @Column(name = "activation_otp_expires_at")
    private LocalDateTime activationOtpExpiresAt;

    @Column(name = "activation_otp_attempts", nullable = false)
    private int activationOtpAttempts = 0;

    public BankUser() {
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public UserRole getRole() {
        return role;
    }

    public void setRole(UserRole role) {
        this.role = role;
    }

    public Customer getCustomer() {
        return customer;
    }

    public void setCustomer(Customer customer) {
        this.customer = customer;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public boolean isActivated() {
        return activated;
    }

    public void setActivated(boolean activated) {
        this.activated = activated;
    }

    public String getActivationOtpHash() {
        return activationOtpHash;
    }

    public void setActivationOtpHash(String activationOtpHash) {
        this.activationOtpHash = activationOtpHash;
    }

    public LocalDateTime getActivationOtpExpiresAt() {
        return activationOtpExpiresAt;
    }

    public void setActivationOtpExpiresAt(LocalDateTime activationOtpExpiresAt) {
        this.activationOtpExpiresAt = activationOtpExpiresAt;
    }

    public int getActivationOtpAttempts() {
        return activationOtpAttempts;
    }

    public void setActivationOtpAttempts(int activationOtpAttempts) {
        this.activationOtpAttempts = activationOtpAttempts;
    }
}
