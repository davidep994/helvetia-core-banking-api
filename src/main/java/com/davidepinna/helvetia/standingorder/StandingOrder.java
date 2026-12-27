package com.davidepinna.helvetia.standingorder;

import com.davidepinna.helvetia.account.Account;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "standing_orders")
public class StandingOrder {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "source_account_id", nullable = false)
    private Account sourceAccount;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "destination_account_id", nullable = false)
    private Account destinationAccount;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(length = 140)
    private String description;

    @Column(nullable = false)
    private int dayOfMonth;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StandingOrderStatus status;

    @Column(nullable = false)
    private LocalDate nextExecutionDate;

    private Instant lastExecutedAt;

    @Column(length = 255)
    private String lastFailureReason;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    protected StandingOrder() {
        // JPA
    }

    public StandingOrder(Account sourceAccount, Account destinationAccount, BigDecimal amount,
                         String description, int dayOfMonth, LocalDate nextExecutionDate) {
        this.sourceAccount = sourceAccount;
        this.destinationAccount = destinationAccount;
        this.amount = amount;
        this.description = description;
        this.dayOfMonth = dayOfMonth;
        this.status = StandingOrderStatus.ACTIVE;
        this.nextExecutionDate = nextExecutionDate;
        this.createdAt = Instant.now();
    }

    public void markExecuted(LocalDate executedFor) {
        this.lastExecutedAt = Instant.now();
        this.lastFailureReason = null;
        this.nextExecutionDate = executedFor.plusMonths(1).withDayOfMonth(dayOfMonth);
    }

    public void markFailed(String reason) {
        this.lastFailureReason = reason;
    }

    public void cancel() {
        this.status = StandingOrderStatus.CANCELLED;
    }

    public boolean isActive() {
        return status == StandingOrderStatus.ACTIVE;
    }

    public Long getId() {
        return id;
    }

    public Account getSourceAccount() {
        return sourceAccount;
    }

    public Account getDestinationAccount() {
        return destinationAccount;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public String getDescription() {
        return description;
    }

    public int getDayOfMonth() {
        return dayOfMonth;
    }

    public StandingOrderStatus getStatus() {
        return status;
    }

    public LocalDate getNextExecutionDate() {
        return nextExecutionDate;
    }

    public Instant getLastExecutedAt() {
        return lastExecutedAt;
    }

    public String getLastFailureReason() {
        return lastFailureReason;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}