
package com.banking.bankingsystem.controller;

import com.banking.bankingsystem.service.CustomerLoginService;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class CustomerActivationController {

    private final CustomerLoginService customerLoginService;

    public CustomerActivationController(
            CustomerLoginService customerLoginService) {
        this.customerLoginService = customerLoginService;
    }

    @PostMapping("/activate")
    public ResponseEntity<CustomerLoginService.ActivationResult>
    activate(@Valid @RequestBody ActivationRequest request) {

        CustomerLoginService.ActivationResult result =
                customerLoginService.activateCustomer(
                        request.accountNumber(),
                        request.otp(),
                        request.password(),
                        request.confirmPassword()
                );

        return ResponseEntity.ok(result);
    }

    public record ActivationRequest(

            @NotBlank
            String accountNumber,

            @NotBlank
            @Size(min = 6, max = 6)
            String otp,

            @NotBlank
            @Size(min = 12, max = 72)
            String password,

            @NotBlank
            String confirmPassword
    ) {
    }
}
