package com.banking.bankingsystem.service;

import com.banking.bankingsystem.dto.CustomerRequest;
import com.banking.bankingsystem.dto.CustomerResponse;
import com.banking.bankingsystem.entity.Customer;
import com.banking.bankingsystem.entity.enums.CustomerStatus;
import com.banking.bankingsystem.exception.CustomerNotFoundException;
import com.banking.bankingsystem.repository.AccountRepository;
import com.banking.bankingsystem.repository.CustomerRepository;
import com.banking.bankingsystem.repository.TransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class CustomerServiceTest {

    @Mock
    private CustomerRepository customerRepository;

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private TransactionRepository transactionRepository;

    private CustomerService customerService;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        customerService = new CustomerService(customerRepository, accountRepository, transactionRepository);
    }

    @Test
    void testCreateCustomerSuccess() {
        CustomerRequest request = new CustomerRequest();
        request.setCustomerCode("CUST9001");
        request.setFullName("Rohan Das");
        request.setEmail("rohan.das@example.com");
        request.setPhone("+91-9811111111");
        request.setAddress("Kolkata, India");

        when(customerRepository.existsByEmail("rohan.das@example.com")).thenReturn(false);
        when(customerRepository.existsByCustomerCode("CUST9001")).thenReturn(false);
        when(customerRepository.save(any(Customer.class))).thenAnswer(inv -> {
            Customer c = inv.getArgument(0);
            c.setId(1L);
            c.setStatus(CustomerStatus.ACTIVE);
            return c;
        });

        CustomerResponse response = customerService.createCustomer(request);

        assertNotNull(response);
        assertEquals("CUST9001", response.getCustomerCode());
        assertEquals("Rohan Das", response.getFullName());
        assertEquals("ACTIVE", response.getStatus());
    }

    @Test
    void testGetCustomerNotFound() {
        when(customerRepository.findByCustomerCode("UNKNOWN")).thenReturn(Optional.empty());
        assertThrows(CustomerNotFoundException.class, () -> customerService.getCustomerByCode("UNKNOWN"));
    }
}
