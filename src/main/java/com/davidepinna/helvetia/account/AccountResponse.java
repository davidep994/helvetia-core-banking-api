package com.davidepinna.helvetia.account;

import com.davidepinna.helvetia.common.Currency;

import java.math.BigDecimal;
import java.time.Instant;

public record AccountResponse(
        Long id,
        Long customerId,
        String iban,
        String formattedIban,
        Currency currency,
        AccountType type,
        AccountStatus status,
        BigDecimal balance,
        BigDecimal dailyLimit,
        Instant openedAt
) {

    public static AccountResponse from(Account account) {
        return new AccountResponse(
                account.getId(),
                account.getCustomer().getId(),
                account.getIban(),
                IbanGenerator.format(account.getIban()),
                account.getCurrency(),
                account.getType(),
                account.getStatus(),
                account.getBalance(),
                account.getDailyLimit(),
                account.getOpenedAt()
        );
    }
}