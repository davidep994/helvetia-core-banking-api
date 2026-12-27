package com.davidepinna.helvetia.fx;

import com.davidepinna.helvetia.common.Currency;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ExchangeRateRepository extends JpaRepository<ExchangeRate, Long> {

    Optional<ExchangeRate> findByBaseCurrencyAndQuoteCurrency(
            Currency baseCurrency, Currency quoteCurrency);
}