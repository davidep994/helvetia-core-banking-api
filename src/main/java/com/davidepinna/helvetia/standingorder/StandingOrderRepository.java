package com.davidepinna.helvetia.standingorder;

import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StandingOrderRepository extends JpaRepository<StandingOrder, Long> {

    List<StandingOrder> findBySourceAccountCustomerIdOrderByCreatedAtAsc(Long customerId);

    List<StandingOrder> findByStatusAndNextExecutionDateLessThanEqualOrderByIdAsc(
            StandingOrderStatus status, LocalDate date);
}