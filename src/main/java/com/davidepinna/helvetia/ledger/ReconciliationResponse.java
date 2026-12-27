package com.davidepinna.helvetia.ledger;

import com.davidepinna.helvetia.common.Currency;
import java.math.BigDecimal;

public record ReconciliationResponse(
        String iban,
        Currency currency,
        BigDecimal balance,
        BigDecimal ledgerBalance,
        BigDecimal difference,
        boolean balanced) {
}