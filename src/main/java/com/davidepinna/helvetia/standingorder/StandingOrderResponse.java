package com.davidepinna.helvetia.standingorder;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public record StandingOrderResponse(
        Long id,
        String sourceIban,
        String destinationIban,
        BigDecimal amount,
        String description,
        int dayOfMonth,
        StandingOrderStatus status,
        LocalDate nextExecutionDate,
        Instant lastExecutedAt,
        String lastFailureReason,
        Instant createdAt) {

    public static StandingOrderResponse from(StandingOrder order) {
        return new StandingOrderResponse(
                order.getId(),
                order.getSourceAccount().getIban(),
                order.getDestinationAccount().getIban(),
                order.getAmount(),
                order.getDescription(),
                order.getDayOfMonth(),
                order.getStatus(),
                order.getNextExecutionDate(),
                order.getLastExecutedAt(),
                order.getLastFailureReason(),
                order.getCreatedAt());
    }
}