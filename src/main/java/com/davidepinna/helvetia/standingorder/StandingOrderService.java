package com.davidepinna.helvetia.standingorder;

import com.davidepinna.helvetia.account.Account;
import com.davidepinna.helvetia.account.AccountRepository;
import com.davidepinna.helvetia.auth.CurrentCustomer;
import com.davidepinna.helvetia.common.ApiException;
import com.davidepinna.helvetia.transfer.TransferRequest;
import com.davidepinna.helvetia.transfer.TransferService;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class StandingOrderService {

    private static final Logger log = LoggerFactory.getLogger(StandingOrderService.class);
    private static final ZoneId ZURICH = ZoneId.of("Europe/Zurich");

    private final StandingOrderRepository standingOrderRepository;
    private final AccountRepository accountRepository;
    private final TransferService transferService;
    private final CurrentCustomer currentCustomer;

    public StandingOrderService(StandingOrderRepository standingOrderRepository,
                                AccountRepository accountRepository,
                                TransferService transferService,
                                CurrentCustomer currentCustomer) {
        this.standingOrderRepository = standingOrderRepository;
        this.accountRepository = accountRepository;
        this.transferService = transferService;
        this.currentCustomer = currentCustomer;
    }

    @Transactional
    public StandingOrderResponse create(CreateStandingOrderRequest request) {
        Account source = loadAccount(request.sourceIban());
        Account destination = loadAccount(request.destinationIban());
        currentCustomer.requireOwner(source);
        if (source.getId().equals(destination.getId())) {
            throw ApiException.badRequest("SAME_ACCOUNT_TRANSFER",
                    "Source and destination accounts must be different");
        }
        if (source.getCurrency() != destination.getCurrency()) {
            throw ApiException.badRequest("CURRENCY_MISMATCH",
                    "Standing orders require matching currencies; use FX conversion instead");
        }
        String description = request.description() == null
                || request.description().isBlank() ? null : request.description().trim();
        StandingOrder order = new StandingOrder(source, destination, request.amount(),
                description, request.dayOfMonth(), nextDate(request.dayOfMonth()));
        return StandingOrderResponse.from(standingOrderRepository.save(order));
    }

    @Transactional(readOnly = true)
    public List<StandingOrderResponse> listMine() {
        return standingOrderRepository
                .findBySourceAccountCustomerIdOrderByCreatedAtAsc(currentCustomer.id())
                .stream()
                .map(StandingOrderResponse::from)
                .toList();
    }

    @Transactional
    public StandingOrderResponse cancel(Long id) {
        StandingOrder order = standingOrderRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("STANDING_ORDER_NOT_FOUND",
                        "No standing order with id " + id));
        currentCustomer.requireOwner(order.getSourceAccount());
        order.cancel();
        return StandingOrderResponse.from(order);
    }

    /** Every day at 03:00 Zurich time: execute everything that is due. */
    @Scheduled(cron = "0 0 3 * * *", zone = "Europe/Zurich")
    public void scheduledExecution() {
        ExecutionSummary summary = executeDue();
        if (summary.executed() > 0 || summary.failed() > 0) {
            log.info("Standing orders: {} executed, {} failed",
                    summary.executed(), summary.failed());
        }
    }

    public ExecutionSummary executeDue() {
        LocalDate today = LocalDate.now(ZURICH);
        List<StandingOrder> due = standingOrderRepository
                .findByStatusAndNextExecutionDateLessThanEqualOrderByIdAsc(
                        StandingOrderStatus.ACTIVE, today);
        int executed = 0;
        int failed = 0;
        for (StandingOrder order : due) {
            LocalDate executionDate = order.getNextExecutionDate();
            String key = "standing-" + order.getId() + "-" + executionDate;
            try {
                transferService.transferInternal(new TransferRequest(
                        order.getSourceAccount().getIban(),
                        order.getDestinationAccount().getIban(),
                        order.getAmount(),
                        order.getDescription()), key);
                order.markExecuted(executionDate);
                executed++;
            } catch (ApiException e) {
                order.markFailed(e.getCode() + ": " + e.getMessage());
                failed++;
                log.warn("Standing order {} failed: {}", order.getId(), e.getCode());
            }
            standingOrderRepository.save(order);
        }
        return new ExecutionSummary(executed, failed);
    }

    private LocalDate nextDate(int dayOfMonth) {
        LocalDate today = LocalDate.now(ZURICH);
        LocalDate thisMonth = today.withDayOfMonth(dayOfMonth);
        return thisMonth.isBefore(today) ? thisMonth.plusMonths(1) : thisMonth;
    }

    private Account loadAccount(String iban) {
        String normalized = iban.replace(" ", "").toUpperCase();
        return accountRepository.findByIban(normalized)
                .orElseThrow(() -> ApiException.notFound("ACCOUNT_NOT_FOUND",
                        "No account with IBAN " + normalized));
    }

    public record ExecutionSummary(int executed, int failed) {
    }
}