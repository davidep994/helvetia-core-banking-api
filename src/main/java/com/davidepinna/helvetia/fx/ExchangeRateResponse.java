package com.davidepinna.helvetia.fx;

import com.davidepinna.helvetia.common.Currency;
import java.math.BigDecimal;
import java.time.Instant;

public record ExchangeRateResponse(
        Currency baseCurrency,
        Currency quoteCurrency,
        BigDecimal rate,
        Instant updatedAt) {

    public static ExchangeRateResponse from(ExchangeRate exchangeRate) {
        return new ExchangeRateResponse(
                exchangeRate.getBaseCurrency(),
                exchangeRate.getQuoteCurrency(),
                exchangeRate.getRate(),
                exchangeRate.getUpdatedAt());
    }
}