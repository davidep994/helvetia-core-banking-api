package com.davidepinna.helvetia.customer;

import java.time.Instant;

public record CustomerResponse(
        Long id,
        String firstName,
        String lastName,
        String email,
        Role role,
        CustomerStatus status,
        Instant createdAt
) {

    public static CustomerResponse from(Customer customer) {
        return new CustomerResponse(
                customer.getId(),
                customer.getFirstName(),
                customer.getLastName(),
                customer.getEmail(),
                customer.getRole(),
                customer.getStatus(),
                customer.getCreatedAt()
        );
    }
}