
package com.banking.bankingsystem.controller;

import com.banking.bankingsystem.service.CustomerLoginService;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/customer-logins")
public class CustomerLoginAdminController {

    private final CustomerLoginService customerLoginService;

    public CustomerLoginAdminController(
            CustomerLoginService customerLoginService) {
        this.customerLoginService = customerLoginService;
    }

    @PostMapping("/{customerCode}")
    public ResponseEntity<CustomerLoginService.CustomerLoginResult>
    createCustomerLogin(@PathVariable String customerCode) {

        CustomerLoginService.CustomerLoginResult result =
                customerLoginService.createCustomerLogin(customerCode);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(result);
    }
}
