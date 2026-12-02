
package com.banking.bankingsystem.controller;

import com.banking.bankingsystem.entity.BankUser;
import com.banking.bankingsystem.repository.BankUserRepository;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;

import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final SecurityContextRepository securityContextRepository;
    private final BankUserRepository bankUserRepository;

    public AuthController(
            AuthenticationManager authenticationManager,
            SecurityContextRepository securityContextRepository,
            BankUserRepository bankUserRepository) {

        this.authenticationManager = authenticationManager;
        this.securityContextRepository = securityContextRepository;
        this.bankUserRepository = bankUserRepository;
    }

    // LOGIN API
    @PostMapping("/login")
    public ResponseEntity<?> login(
            @RequestBody LoginRequest loginRequest,
            HttpServletRequest request,
            HttpServletResponse response) {

        try {

            Authentication authentication =
                    authenticationManager.authenticate(
                            UsernamePasswordAuthenticationToken.unauthenticated(
                                    loginRequest.username(),
                                    loginRequest.password()
                            )
                    );

            SecurityContext context =
                    SecurityContextHolder.createEmptyContext();

            context.setAuthentication(authentication);
            SecurityContextHolder.setContext(context);

            // Save login session
            securityContextRepository.saveContext(
                    context, request, response
            );

            BankUser bankUser = bankUserRepository
                    .findByUsername(authentication.getName())
                    .orElseThrow();

            String customerCode = bankUser.getCustomer() == null
                    ? null
                    : bankUser.getCustomer().getCustomerCode();

            return ResponseEntity.ok(
                    new AuthResponse(
                            bankUser.getUsername(),
                            bankUser.getRole().name(),
                            customerCode,
                            "Login successful"
                    )
            );

        } catch (AuthenticationException exception) {

            return ResponseEntity
                    .status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of(
                            "message",
                            "Invalid username or password"
                    ));
        }
    }

    // CURRENT LOGGED-IN USER
    @GetMapping("/me")
    public ResponseEntity<?> currentUser(Authentication authentication) {

        if (authentication == null ||
                !authentication.isAuthenticated()) {

            return ResponseEntity
                    .status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("message", "Not logged in"));
        }

        BankUser bankUser = bankUserRepository
                .findByUsername(authentication.getName())
                .orElseThrow();

        String customerCode = bankUser.getCustomer() == null
                ? null
                : bankUser.getCustomer().getCustomerCode();

        return ResponseEntity.ok(
                new AuthResponse(
                        bankUser.getUsername(),
                        bankUser.getRole().name(),
                        customerCode,
                        "Authenticated"
                )
        );
    }

    // LOGOUT API
    @PostMapping("/logout")
    public ResponseEntity<?> logout(
            HttpServletRequest request,
            HttpServletResponse response) {

        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        new SecurityContextLogoutHandler()
                .logout(request, response, authentication);

        return ResponseEntity.ok(
                Map.of("message", "Logout successful")
        );
    }

    // LOGIN REQUEST
    public record LoginRequest(
            String username,
            String password
    ) {
    }

    // LOGIN RESPONSE
    public record AuthResponse(
            String username,
            String role,
            String customerCode,
            String message
    ) {
    }
}
