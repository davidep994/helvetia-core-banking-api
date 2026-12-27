package com.davidepinna.helvetia.auth;

import com.davidepinna.helvetia.customer.CustomerResponse;

public record LoginResponse(
        String accessToken,
        String tokenType,
        long expiresInSeconds,
        CustomerResponse customer) {
}