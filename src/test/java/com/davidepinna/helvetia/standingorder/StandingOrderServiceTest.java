package com.davidepinna.helvetia.standingorder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.davidepinna.helvetia.account.Account;
import com.davidepinna.helvetia.account.AccountRepository;
import com.davidepinna.helvetia.account.AccountType;
import com.davidepinna.helvetia.auth.CurrentCustomer;
import com.davidepinna.helvetia.common.ApiException;
import com.davidepinna.helvetia.common.Currency;
import com.davidepinna.helvetia.customer.Customer;
import com.davidepinna.helvetia.transfer.TransferRequest;
import com.davidepinna.helvetia.transfer.TransferService;
import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class StandingOrderServiceTest {

    @Mock
    private StandingOrderRepository standingOrderRepository;

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private TransferService transferService;

    @Mock
    private CurrentCustomer currentCustomer;

    private StandingOrderService service() {
        return new StandingOrderService(standingOrderRepository, accountRepository,
                transferService, currentCustomer);
    }

    private StandingOrder dueOrder() throws Exception {
        Customer anna = new Customer("Anna", "Muster", "anna.muster@example.ch", "hash");
        Customer lukas = new Customer("Lukas", "Frei", "lukas.frei@example.ch", "hash");
        Account source = new Account(anna, "CH8299999366556629388",
                Currency.CHF, AccountType.CURRENT);
        Account destination = new Account(lukas, "CH8699999559958123020",
                Currency.CHF, AccountType.CURRENT);
        LocalDate today = LocalDate.now(ZoneId.of("Europe/Zurich"));
        StandingOrder order = new StandingOrder(source, destination,
                new BigDecimal("1200.00"), "Rent share", today.getDayOfMonth(), today);
        Field id = StandingOrder.class.getDeclaredField("id");
        id.setAccessible(true);
        id.set(order, 1L);
        return order;
    }

    @Test
    void executesDueOrderAndAdvancesNextDate() throws Exception {
        StandingOrder order = dueOrder();
        LocalDate today = LocalDate.now(ZoneId.of("Europe/Zurich"));
        when(standingOrderRepository
                .findByStatusAndNextExecutionDateLessThanEqualOrderByIdAsc(
                        eq(StandingOrderStatus.ACTIVE), any()))
                .thenReturn(List.of(order));

        StandingOrderService.ExecutionSummary summary = service().executeDue();

        assertThat(summary.executed()).isEqualTo(1);
        assertThat(summary.failed()).isZero();
        assertThat(order.getNextExecutionDate()).isEqualTo(today.plusMonths(1));
        assertThat(order.getLastFailureReason()).isNull();
        verify(transferService).transferInternal(any(TransferRequest.class),
                eq("standing-1-" + today));
        verify(standingOrderRepository).save(order);
    }

    @Test
    void failedOrderStaysActiveWithReasonAndSameDate() throws Exception {
        StandingOrder order = dueOrder();
        LocalDate today = LocalDate.now(ZoneId.of("Europe/Zurich"));
        when(standingOrderRepository
                .findByStatusAndNextExecutionDateLessThanEqualOrderByIdAsc(
                        eq(StandingOrderStatus.ACTIVE), any()))
                .thenReturn(List.of(order));
        when(transferService.transferInternal(any(), any()))
                .thenThrow(ApiException.conflict("INSUFFICIENT_FUNDS", "Not enough money"));

        StandingOrderService.ExecutionSummary summary = service().executeDue();

        assertThat(summary.executed()).isZero();
        assertThat(summary.failed()).isEqualTo(1);
        assertThat(order.isActive()).isTrue();
        assertThat(order.getNextExecutionDate()).isEqualTo(today);
        assertThat(order.getLastFailureReason()).contains("INSUFFICIENT_FUNDS");
    }
}