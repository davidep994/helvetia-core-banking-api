package com.davidepinna.helvetia.auth;

import com.davidepinna.helvetia.account.Account;
import com.davidepinna.helvetia.common.ApiException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

@Component
public class CurrentCustomer {

    public Long id() {
        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof Jwt jwt) {
            return Long.valueOf(jwt.getSubject());
        }
        throw ApiException.unauthorized("UNAUTHORIZED", "Authentication is required");
    }

    public boolean isAdmin() {
        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();
        return authentication != null && authentication.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
    }

    public void requireSelfOrAdmin(Long customerId) {
        if (!isAdmin() && !id().equals(customerId)) {
            throw ApiException.forbidden("FORBIDDEN",
                    "You can only access your own data");
        }
    }

    public void requireOwnerOrAdmin(Account account) {
        requireSelfOrAdmin(account.getCustomer().getId());
    }

    public void requireOwner(Account account) {
        if (!id().equals(account.getCustomer().getId())) {
            throw ApiException.forbidden("FORBIDDEN",
                    "You can only move money from your own accounts");
        }
    }
}