package com.davidepinna.helvetia.ledger;

import com.davidepinna.helvetia.account.Account;
import com.davidepinna.helvetia.transfer.Transfer;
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

@Entity
@Table(name = "ledger_entries")
public class LedgerEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "account_id", nullable = false)
    private Account account;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "transfer_id", nullable = false)
    private Transfer transfer;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private LedgerDirection direction;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(name = "balance_after", nullable = false, precision = 19, scale = 2)
    private BigDecimal balanceAfter;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected LedgerEntry() {
        // required by JPA
    }

    private LedgerEntry(Account account, Transfer transfer, LedgerDirection direction,
                        BigDecimal signedAmount, BigDecimal balanceAfter) {
        this.account = account;
        this.transfer = transfer;
        this.direction = direction;
        this.amount = signedAmount;
        this.balanceAfter = balanceAfter;
        this.createdAt = Instant.now();
    }

    public static LedgerEntry credit(Account account, Transfer transfer,
                                     BigDecimal amount, BigDecimal balanceAfter) {
        return new LedgerEntry(account, transfer, LedgerDirection.CREDIT, amount, balanceAfter);
    }

    public static LedgerEntry debit(Account account, Transfer transfer,
                                    BigDecimal amount, BigDecimal balanceAfter) {
        return new LedgerEntry(account, transfer, LedgerDirection.DEBIT, amount.negate(), balanceAfter);
    }

    public Long getId() {
        return id;
    }

    public Account getAccount() {
        return account;
    }

    public Transfer getTransfer() {
        return transfer;
    }

    public LedgerDirection getDirection() {
        return direction;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public BigDecimal getBalanceAfter() {
        return balanceAfter;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}