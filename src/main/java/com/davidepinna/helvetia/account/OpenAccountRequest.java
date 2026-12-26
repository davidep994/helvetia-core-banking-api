package com.davidepinna.helvetia.account;

import com.davidepinna.helvetia.common.Currency;
import jakarta.validation.constraints.NotNull;

public record OpenAccountRequest(

        @NotNull(message = "customerId is required")
        Long customerId,

        @NotNull(message = "currency is required")
        Currency currency,

        @NotNull(message = "type is required")
        AccountType type
) {
}