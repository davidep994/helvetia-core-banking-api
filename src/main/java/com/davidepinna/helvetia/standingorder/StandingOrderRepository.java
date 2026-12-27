package com.davidepinna.helvetia.standingorder;

import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StandingOrderRepository extends JpaRepository<StandingOrder, Long> {

    List<StandingOrder> findBySourceAccountCustomerIdOrderByCreatedAtAsc(Long customerId);

    @Query("""
            SELECT o FROM StandingOrder o
            JOIN FETCH o.sourceAccount
            JOIN FETCH o.destinationAccount
            WHERE o.status = :status AND o.nextExecutionDate <= :date
            ORDER BY o.id ASC
            """)
    List<StandingOrder> findByStatusAndNextExecutionDateLessThanEqualOrderByIdAsc(
            @Param("status") StandingOrderStatus status, @Param("date") LocalDate date);
}