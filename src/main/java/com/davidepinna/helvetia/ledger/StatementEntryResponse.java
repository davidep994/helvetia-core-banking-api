package com.davidepinna.helvetia.ledger;

import com.davidepinna.helvetia.transfer.TransferType;

import java.math.BigDecimal;
import java.time.Instant;

public record StatementEntryResponse(
        Long id,
        LedgerDirection direction,
        BigDecimal amount,
        BigDecimal balanceAfter,
        String transferReference,
        TransferType transferType,
        String description,
        Instant createdAt
) {

    public static StatementEntryResponse from(LedgerEntry entry) {
        return new StatementEntryResponse(
                entry.getId(),
                entry.getDirection(),
                entry.getAmount(),
                entry.getBalanceAfter(),
                entry.getTransfer().getReference(),
                entry.getTransfer().getType(),
                entry.getTransfer().getDescription(),
                entry.getCreatedAt()
        );
    }
}