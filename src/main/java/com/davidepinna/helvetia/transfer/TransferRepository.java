package com.davidepinna.helvetia.transfer;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

public interface TransferRepository extends JpaRepository<Transfer, Long> {

    Optional<Transfer> findByReference(String reference);

    @Query("""
            SELECT COALESCE(SUM(t.amount), 0)
            FROM Transfer t
            WHERE t.sourceAccount.id = :accountId
              AND t.status = com.davidepinna.helvetia.transfer.TransferStatus.COMPLETED
              AND t.createdAt >= :from
              AND t.createdAt < :to
            """)
    BigDecimal sumOutgoingBetween(@Param("accountId") Long accountId,
                                  @Param("from") Instant from,
                                  @Param("to") Instant to);
}