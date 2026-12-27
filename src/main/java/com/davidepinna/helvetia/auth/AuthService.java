package com.davidepinna.helvetia.auth;

import com.davidepinna.helvetia.common.ApiException;
import com.davidepinna.helvetia.customer.Customer;
import com.davidepinna.helvetia.customer.CustomerRepository;
import com.davidepinna.helvetia.customer.CustomerResponse;
import com.davidepinna.helvetia.customer.CustomerStatus;
import java.util.Locale;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final CustomerRepository customerRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(CustomerRepository customerRepository,
                       PasswordEncoder passwordEncoder,
                       JwtService jwtService) {
        this.customerRepository = customerRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        Customer customer = customerRepository.findByEmail(email)
                .filter(c -> passwordEncoder.matches(request.password(), c.getPasswordHash()))
                .orElseThrow(() -> ApiException.unauthorized("INVALID_CREDENTIALS",
                        "Email or password is incorrect"));
        if (customer.getStatus() == CustomerStatus.BLOCKED) {
            throw ApiException.forbidden("CUSTOMER_BLOCKED",
                    "This customer account is blocked");
        }
        return new LoginResponse(
                jwtService.issueToken(customer),
                "Bearer",
                jwtService.expirationSeconds(),
                CustomerResponse.from(customer));
    }
}