package com.davidepinna.helvetia.transfer;

import com.davidepinna.helvetia.account.Account;
import com.davidepinna.helvetia.common.Currency;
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
import java.util.UUID;

@Entity
@Table(name = "transfers")
public class Transfer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 36)
    private String reference;

    @Column(name = "idempotency_key", length = 100)
    private String idempotencyKey;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TransferType type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TransferStatus status;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "source_account_id")
    private Account sourceAccount;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "destination_account_id")
    private Account destinationAccount;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 3)
    private Currency currency;

    @Column(precision = 19, scale = 2)
    private BigDecimal convertedAmount;

    @Column(precision = 19, scale = 8)
    private BigDecimal exchangeRate;

    @Column(precision = 19, scale = 2)
    private BigDecimal feeAmount;

    @Column(length = 140)
    private String description;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    protected Transfer() {
        // JPA
    }

    private Transfer(TransferType type, Account sourceAccount, Account destinationAccount,
                     BigDecimal amount, Currency currency, String description,
                     String idempotencyKey) {
        this.reference = UUID.randomUUID().toString();
        this.idempotencyKey = idempotencyKey;
        this.type = type;
        this.status = TransferStatus.COMPLETED;
        this.sourceAccount = sourceAccount;
        this.destinationAccount = destinationAccount;
        this.amount = amount;
        this.currency = currency;
        this.description = description;
        this.createdAt = Instant.now();
    }

    public static Transfer deposit(Account destination, BigDecimal amount, String description,
                                   String idempotencyKey) {
        return new Transfer(TransferType.DEPOSIT, null, destination, amount,
                destination.getCurrency(), description, idempotencyKey);
    }

    public static Transfer interest(Account destination, BigDecimal amount, String description,
                                    String idempotencyKey) {
        return new Transfer(TransferType.INTEREST, null, destination, amount,
                destination.getCurrency(), description, idempotencyKey);
    }

    public static Transfer withdrawal(Account source, BigDecimal amount, String description,
                                      String idempotencyKey) {
        return new Transfer(TransferType.WITHDRAWAL, source, null, amount,
                source.getCurrency(), description, idempotencyKey);
    }

    public static Transfer transfer(Account source, Account destination, BigDecimal amount,
                                    String description, String idempotencyKey) {
        return new Transfer(TransferType.TRANSFER, source, destination, amount,
                source.getCurrency(), description, idempotencyKey);
    }

    public static Transfer fxTransfer(Account source, Account destination, BigDecimal amount,
                                      BigDecimal convertedAmount, BigDecimal exchangeRate,
                                      BigDecimal feeAmount, String description,
                                      String idempotencyKey) {
        Transfer transfer = new Transfer(TransferType.FX_TRANSFER, source, destination, amount,
                source.getCurrency(), description, idempotencyKey);
        transfer.convertedAmount = convertedAmount;
        transfer.exchangeRate = exchangeRate;
        transfer.feeAmount = feeAmount;
        return transfer;
    }

    public Long getId() {
        return id;
    }

    public String getReference() {
        return reference;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public TransferType getType() {
        return type;
    }

    public TransferStatus getStatus() {
        return status;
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

    public Currency getCurrency() {
        return currency;
    }

    public BigDecimal getConvertedAmount() {
        return convertedAmount;
    }

    public BigDecimal getExchangeRate() {
        return exchangeRate;
    }

    public BigDecimal getFeeAmount() {
        return feeAmount;
    }

    public String getDescription() {
        return description;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}