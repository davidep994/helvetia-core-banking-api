package com.davidepinna.helvetia.customer;

import com.davidepinna.helvetia.auth.CurrentCustomer;
import com.davidepinna.helvetia.common.ApiException;
import java.util.Locale;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CustomerService {

    private final CustomerRepository customerRepository;
    private final PasswordEncoder passwordEncoder;
    private final CurrentCustomer currentCustomer;

    public CustomerService(CustomerRepository customerRepository,
                           PasswordEncoder passwordEncoder,
                           CurrentCustomer currentCustomer) {
        this.customerRepository = customerRepository;
        this.passwordEncoder = passwordEncoder;
        this.currentCustomer = currentCustomer;
    }

    @Transactional
    public CustomerResponse register(RegisterCustomerRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (customerRepository.existsByEmail(email)) {
            throw ApiException.conflict("EMAIL_ALREADY_REGISTERED",
                    "Email " + email + " is already registered");
        }
        Customer customer = new Customer(
                request.firstName().trim(),
                request.lastName().trim(),
                email,
                passwordEncoder.encode(request.password()));
        return CustomerResponse.from(customerRepository.save(customer));
    }

    @Transactional(readOnly = true)
    public CustomerResponse getById(Long id) {
        currentCustomer.requireSelfOrAdmin(id);
        return customerRepository.findById(id)
                .map(CustomerResponse::from)
                .orElseThrow(() -> ApiException.notFound("CUSTOMER_NOT_FOUND",
                        "Customer " + id + " does not exist"));
    }
}