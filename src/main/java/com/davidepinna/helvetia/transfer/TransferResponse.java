package com.davidepinna.helvetia.transfer;

import com.davidepinna.helvetia.common.Currency;

import java.math.BigDecimal;
import java.time.Instant;

public record TransferResponse(
        String reference,
        TransferType type,
        TransferStatus status,
        String sourceIban,
        String destinationIban,
        BigDecimal amount,
        Currency currency,
        String description,
        Instant createdAt
) {

    public static TransferResponse from(Transfer transfer) {
        return new TransferResponse(
                transfer.getReference(),
                transfer.getType(),
                transfer.getStatus(),
                transfer.getSourceAccount() == null ? null : transfer.getSourceAccount().getIban(),
                transfer.getDestinationAccount() == null ? null : transfer.getDestinationAccount().getIban(),
                transfer.getAmount(),
                transfer.getCurrency(),
                transfer.getDescription(),
                transfer.getCreatedAt()
        );
    }
}