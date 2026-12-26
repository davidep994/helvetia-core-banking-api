package com.davidepinna.helvetia.customer;

import com.davidepinna.helvetia.common.ApiException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
public class CustomerService {

    private final CustomerRepository customerRepository;
    private final PasswordEncoder passwordEncoder;

    public CustomerService(CustomerRepository customerRepository,
                           PasswordEncoder passwordEncoder) {
        this.customerRepository = customerRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public CustomerResponse register(RegisterCustomerRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);

        if (customerRepository.existsByEmail(email)) {
            throw ApiException.conflict(
                    "EMAIL_ALREADY_REGISTERED",
                    "A customer with this email already exists");
        }

        Customer customer = new Customer(
                request.firstName().trim(),
                request.lastName().trim(),
                email,
                passwordEncoder.encode(request.password())
        );

        return CustomerResponse.from(customerRepository.save(customer));
    }

    @Transactional(readOnly = true)
    public CustomerResponse getById(Long id) {
        return customerRepository.findById(id)
                .map(CustomerResponse::from)
                .orElseThrow(() -> ApiException.notFound(
                        "CUSTOMER_NOT_FOUND",
                        "Customer " + id + " not found"));
    }
}