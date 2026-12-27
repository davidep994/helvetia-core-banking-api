package com.davidepinna.helvetia.ledger;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;

public interface LedgerEntryRepository extends JpaRepository<LedgerEntry, Long> {

    Page<LedgerEntry> findByAccountIdOrderByCreatedAtDescIdDesc(Long accountId, Pageable pageable);

    @Query("""
            SELECT COALESCE(SUM(e.amount), 0)
            FROM LedgerEntry e
            WHERE e.account.id = :accountId
            """)
    BigDecimal sumAmountByAccountId(@Param("accountId") Long accountId);

    List<LedgerEntry> findByAccountIdOrderByCreatedAtAscIdAsc(Long accountId);
}