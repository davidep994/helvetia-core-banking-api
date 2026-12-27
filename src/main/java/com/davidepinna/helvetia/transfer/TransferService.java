package com.davidepinna.helvetia.transfer;

import com.davidepinna.helvetia.account.Account;
import com.davidepinna.helvetia.account.AccountRepository;
import com.davidepinna.helvetia.account.AccountStatus;
import com.davidepinna.helvetia.auth.CurrentCustomer;
import com.davidepinna.helvetia.common.ApiException;
import com.davidepinna.helvetia.fraud.FraudService;
import com.davidepinna.helvetia.fx.ExchangeRateRepository;
import com.davidepinna.helvetia.fx.FxConversionRequest;
import com.davidepinna.helvetia.ledger.LedgerEntry;
import com.davidepinna.helvetia.ledger.LedgerEntryRepository;
import com.davidepinna.helvetia.ledger.ReconciliationResponse;
import com.davidepinna.helvetia.ledger.StatementEntryResponse;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TransferService {

    private static final ZoneId BANK_ZONE = ZoneId.of("Europe/Zurich");

    private final AccountRepository accountRepository;
    private final TransferRepository transferRepository;
    private final LedgerEntryRepository ledgerEntryRepository;
    private final JdbcTemplate jdbcTemplate;
    private final CurrentCustomer currentCustomer;
    private final ExchangeRateRepository exchangeRateRepository;
    private final FraudService fraudService;

    public TransferService(AccountRepository accountRepository,
                           TransferRepository transferRepository,
                           LedgerEntryRepository ledgerEntryRepository,
                           JdbcTemplate jdbcTemplate,
                           CurrentCustomer currentCustomer,
                           ExchangeRateRepository exchangeRateRepository,
                           FraudService fraudService) {
        this.accountRepository = accountRepository;
        this.transferRepository = transferRepository;
        this.ledgerEntryRepository = ledgerEntryRepository;
        this.jdbcTemplate = jdbcTemplate;
        this.currentCustomer = currentCustomer;
        this.exchangeRateRepository = exchangeRateRepository;
        this.fraudService = fraudService;
    }

    @Transactional
    public TransferResult deposit(DepositRequest request, String idempotencyKey) {
        String key = requireKey(idempotencyKey);
        lockKey(key);
        BigDecimal amount = normalize(request.amount());
        String description = normalizeDescription(request.description());

        Optional<TransferResult> replay = replayIfPresent(key, TransferType.DEPOSIT,
                null, normalizeIban(request.iban()), amount, description);
        if (replay.isPresent()) {
            return replay.get();
        }

        Account account = loadAccountForUpdate(request.iban());
        requireCanReceive(account);

        account.credit(amount);
        Transfer transfer = transferRepository.save(
                Transfer.deposit(account, amount, description, key));
        ledgerEntryRepository.save(
                LedgerEntry.credit(account, transfer, amount, account.getBalance()));
        return TransferResult.created(TransferResponse.from(transfer));
    }

    @Transactional
    public TransferResult withdraw(WithdrawalRequest request, String idempotencyKey) {
        String key = requireKey(idempotencyKey);
        lockKey(key);
        BigDecimal amount = normalize(request.amount());
        String description = normalizeDescription(request.description());

        Optional<TransferResult> replay = replayIfPresent(key, TransferType.WITHDRAWAL,
                normalizeIban(request.iban()), null, amount, description);
        if (replay.isPresent()) {
            return replay.get();
        }

        Account account = loadAccountForUpdate(request.iban());
        currentCustomer.requireOwner(account);
        requireCanSend(account);
        requireFunds(account, amount);
        requireWithinDailyLimit(account, amount);
        fraudService.checkOutgoing(account, amount);

        account.debit(amount);
        Transfer transfer = transferRepository.save(
                Transfer.withdrawal(account, amount, description, key));
        ledgerEntryRepository.save(
                LedgerEntry.debit(account, transfer, amount, account.getBalance()));
        return TransferResult.created(TransferResponse.from(transfer));
    }

    @Transactional
    public TransferResult transfer(TransferRequest request, String idempotencyKey) {
        return executeTransfer(request, idempotencyKey, true);
    }

    @Transactional
    public TransferResult transferInternal(TransferRequest request, String idempotencyKey) {
        return executeTransfer(request, idempotencyKey, false);
    }

    private TransferResult executeTransfer(TransferRequest request, String idempotencyKey,
                                           boolean requireOwnership) {
        String key = requireKey(idempotencyKey);
        lockKey(key);
        BigDecimal amount = normalize(request.amount());
        String description = normalizeDescription(request.description());

        Optional<TransferResult> replay = replayIfPresent(key, TransferType.TRANSFER,
                normalizeIban(request.sourceIban()), normalizeIban(request.destinationIban()),
                amount, description);
        if (replay.isPresent()) {
            return replay.get();
        }

        String sourceIban = normalizeIban(request.sourceIban());
        String destinationIban = normalizeIban(request.destinationIban());
        Account first = loadAccountForUpdate(
                sourceIban.compareTo(destinationIban) <= 0 ? sourceIban : destinationIban);
        Account second = loadAccountForUpdate(
                sourceIban.compareTo(destinationIban) <= 0 ? destinationIban : sourceIban);
        Account source = first.getIban().equals(sourceIban) ? first : second;
        Account destination = first.getIban().equals(destinationIban) ? first : second;

        if (requireOwnership) {
            currentCustomer.requireOwner(source);
        }
        if (source.getId().equals(destination.getId())) {
            throw ApiException.badRequest("SAME_ACCOUNT_TRANSFER",
                    "Source and destination accounts must be different");
        }
        requireCanSend(source);
        requireCanReceive(destination);
        if (source.getCurrency() != destination.getCurrency()) {
            throw ApiException.badRequest("CURRENCY_MISMATCH",
                    "Accounts have different currencies; use FX conversion instead");
        }
        requireFunds(source, amount);
        requireWithinDailyLimit(source, amount);
        fraudService.checkOutgoing(source, amount);

        source.debit(amount);
        destination.credit(amount);
        Transfer transfer = transferRepository.save(
                Transfer.transfer(source, destination, amount, description, key));
        ledgerEntryRepository.save(
                LedgerEntry.debit(source, transfer, amount, source.getBalance()));
        ledgerEntryRepository.save(
                LedgerEntry.credit(destination, transfer, amount, destination.getBalance()));
        return TransferResult.created(TransferResponse.from(transfer));
    }

    @Transactional
    public TransferResult convert(FxConversionRequest request, String idempotencyKey) {
        String key = requireKey(idempotencyKey);
        lockKey(key);
        BigDecimal amount = normalize(request.amount());
        String description = normalizeDescription(request.description());

        Optional<TransferResult> replay = replayIfPresent(key, TransferType.FX_TRANSFER,
                normalizeIban(request.sourceIban()), normalizeIban(request.destinationIban()),
                amount, description);
        if (replay.isPresent()) {
            return replay.get();
        }

        String sourceIban = normalizeIban(request.sourceIban());
        String destinationIban = normalizeIban(request.destinationIban());
        Account first = loadAccountForUpdate(
                sourceIban.compareTo(destinationIban) <= 0 ? sourceIban : destinationIban);
        Account second = loadAccountForUpdate(
                sourceIban.compareTo(destinationIban) <= 0 ? destinationIban : sourceIban);
        Account source = first.getIban().equals(sourceIban) ? first : second;
        Account destination = first.getIban().equals(destinationIban) ? first : second;

        currentCustomer.requireOwner(source);
        if (source.getId().equals(destination.getId())) {
            throw ApiException.badRequest("SAME_ACCOUNT_TRANSFER",
                    "Source and destination accounts must be different");
        }
        requireCanSend(source);
        requireCanReceive(destination);
        if (source.getCurrency() == destination.getCurrency()) {
            throw ApiException.badRequest("SAME_CURRENCY",
                    "Accounts have the same currency; use a regular transfer instead");
        }

        BigDecimal rate = exchangeRateRepository
                .findByBaseCurrencyAndQuoteCurrency(
                        source.getCurrency(), destination.getCurrency())
                .map(rateEntity -> rateEntity.getRate())
                .orElseThrow(() -> ApiException.conflict("FX_RATE_NOT_AVAILABLE",
                        "No exchange rate for " + source.getCurrency()
                                + " to " + destination.getCurrency()));

        BigDecimal fee = amount.multiply(new BigDecimal("0.005"))
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal totalDebit = amount.add(fee);
        BigDecimal converted = amount.multiply(rate)
                .setScale(2, RoundingMode.HALF_UP);

        requireFunds(source, totalDebit);
        requireWithinDailyLimit(source, totalDebit);
        fraudService.checkOutgoing(source, totalDebit);

        source.debit(amount);
        BigDecimal balanceAfterAmount = source.getBalance();
        if (fee.signum() > 0) {
            source.debit(fee);
        }
        destination.credit(converted);

        Transfer transfer = transferRepository.save(Transfer.fxTransfer(
                source, destination, amount, converted, rate, fee, description, key));
        ledgerEntryRepository.save(
                LedgerEntry.debit(source, transfer, amount, balanceAfterAmount));
        if (fee.signum() > 0) {
            ledgerEntryRepository.save(
                    LedgerEntry.debit(source, transfer, fee, source.getBalance()));
        }
        ledgerEntryRepository.save(
                LedgerEntry.credit(destination, transfer, converted, destination.getBalance()));
        return TransferResult.created(TransferResponse.from(transfer));
    }

    @Transactional(readOnly = true)
    public TransferResponse getByReference(String reference) {
        Transfer transfer = transferRepository.findByReference(reference)
                .orElseThrow(() -> ApiException.notFound("TRANSFER_NOT_FOUND",
                        "Transfer " + reference + " does not exist"));
        boolean participant = isOwner(transfer.getSourceAccount())
                || isOwner(transfer.getDestinationAccount());
        if (!participant && !currentCustomer.isAdmin()) {
            throw ApiException.forbidden("FORBIDDEN",
                    "You can only view your own transfers");
        }
        return TransferResponse.from(transfer);
    }

    @Transactional(readOnly = true)
    public Page<StatementEntryResponse> statement(String iban, Pageable pageable) {
        Account account = loadAccount(iban);
        currentCustomer.requireOwnerOrAdmin(account);
        return ledgerEntryRepository
                .findByAccountIdOrderByCreatedAtDescIdDesc(account.getId(), pageable)
                .map(StatementEntryResponse::from);
    }

    @Transactional(readOnly = true)
    public String statementCsv(String iban) {
        Account account = loadAccount(iban);
        currentCustomer.requireOwnerOrAdmin(account);
        StringBuilder csv = new StringBuilder();
        csv.append("date,reference,type,direction,amount,currency,balance_after,description\n");
        for (LedgerEntry entry : ledgerEntryRepository
                .findByAccountIdOrderByCreatedAtAscIdAsc(account.getId())) {
            Transfer transfer = entry.getTransfer();
            csv.append(entry.getCreatedAt()).append(',')
                    .append(transfer.getReference()).append(',')
                    .append(transfer.getType()).append(',')
                    .append(entry.getDirection()).append(',')
                    .append(entry.getAmount().toPlainString()).append(',')
                    .append(account.getCurrency()).append(',')
                    .append(entry.getBalanceAfter().toPlainString()).append(',')
                    .append(csvField(transfer.getDescription()))
                    .append('\n');
        }
        return csv.toString();
    }

    private String csvField(String value) {
        if (value == null) {
            return "";
        }
        if (value.contains(",") || value.contains("\"") || value.contains("\n")) {
            return '"' + value.replace("\"", "\"\"") + '"';
        }
        return value;
    }

    @Transactional(readOnly = true)
    public ReconciliationResponse reconciliation(String iban) {
        Account account = loadAccount(iban);
        currentCustomer.requireOwnerOrAdmin(account);
        BigDecimal ledgerBalance = ledgerEntryRepository
                .sumAmountByAccountId(account.getId());
        BigDecimal difference = account.getBalance().subtract(ledgerBalance);
        return new ReconciliationResponse(
                account.getIban(),
                account.getCurrency(),
                account.getBalance(),
                ledgerBalance,
                difference,
                difference.signum() == 0);
    }

    private boolean isOwner(Account account) {
        return account != null
                && account.getCustomer().getId().equals(currentCustomer.id());
    }

    private Optional<TransferResult> replayIfPresent(String key, TransferType type,
                                                     String sourceIban, String destinationIban,
                                                     BigDecimal amount, String description) {
        return transferRepository.findByIdempotencyKey(key).map(existing -> {
            boolean samePayload = existing.getType() == type
                    && Objects.equals(ibanOf(existing.getSourceAccount()), sourceIban)
                    && Objects.equals(ibanOf(existing.getDestinationAccount()), destinationIban)
                    && existing.getAmount().compareTo(amount) == 0
                    && Objects.equals(existing.getDescription(), description);
            if (!samePayload) {
                throw ApiException.conflict("IDEMPOTENCY_KEY_REUSED",
                        "Idempotency-Key was already used with a different request");
            }
            return TransferResult.replayed(TransferResponse.from(existing));
        });
    }

    private String ibanOf(Account account) {
        return account == null ? null : account.getIban();
    }

    private String requireKey(String idempotencyKey) {
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw ApiException.badRequest("IDEMPOTENCY_KEY_REQUIRED",
                    "Idempotency-Key header is required for money movements");
        }
        String key = idempotencyKey.trim();
        if (key.length() > 100) {
            throw ApiException.badRequest("IDEMPOTENCY_KEY_INVALID",
                    "Idempotency-Key must be at most 100 characters");
        }
        return key;
    }

    private void lockKey(String key) {
        // Serializes concurrent requests carrying the same key, so the second
        // one waits, then finds the first transfer and replays its result.
        jdbcTemplate.query(
                "SELECT pg_advisory_xact_lock(hashtextextended(?, 0))",
                ps -> ps.setString(1, key),
                rs -> {
                });
    }

    private Account loadAccount(String iban) {
        String normalized = normalizeIban(iban);
        return accountRepository.findByIban(normalized)
                .orElseThrow(() -> ApiException.notFound("ACCOUNT_NOT_FOUND",
                        "Account " + normalized + " does not exist"));
    }

    private Account loadAccountForUpdate(String iban) {
        String normalized = normalizeIban(iban);
        return accountRepository.findByIbanForUpdate(normalized)
                .orElseThrow(() -> ApiException.notFound("ACCOUNT_NOT_FOUND",
                        "Account " + normalized + " does not exist"));
    }

    private String normalizeIban(String iban) {
        return iban.replace(" ", "").toUpperCase(Locale.ROOT);
    }

    private void requireCanSend(Account account) {
        if (account.getStatus() == AccountStatus.FROZEN) {
            throw ApiException.conflict("ACCOUNT_FROZEN",
                    "Account " + account.getIban() + " is frozen and cannot send money");
        }
        if (account.getStatus() == AccountStatus.CLOSED) {
            throw ApiException.conflict("ACCOUNT_CLOSED",
                    "Account " + account.getIban() + " is closed");
        }
    }

    private void requireCanReceive(Account account) {
        if (account.getStatus() == AccountStatus.CLOSED) {
            throw ApiException.conflict("ACCOUNT_CLOSED",
                    "Account " + account.getIban() + " is closed");
        }
    }

    private void requireFunds(Account account, BigDecimal amount) {
        if (account.getBalance().compareTo(amount) < 0) {
            throw ApiException.conflict("INSUFFICIENT_FUNDS",
                    "Insufficient funds: balance is " + account.getBalance()
                            + " " + account.getCurrency());
        }
    }

    private void requireWithinDailyLimit(Account account, BigDecimal amount) {
        LocalDate today = LocalDate.now(BANK_ZONE);
        Instant from = today.atStartOfDay(BANK_ZONE).toInstant();
        Instant to = today.plusDays(1).atStartOfDay(BANK_ZONE).toInstant();
        BigDecimal alreadySent = transferRepository.sumOutgoingBetween(account.getId(), from, to);
        if (alreadySent.add(amount).compareTo(account.getDailyLimit()) > 0) {
            throw ApiException.conflict("DAILY_LIMIT_EXCEEDED",
                    "Daily limit of " + account.getDailyLimit() + " " + account.getCurrency()
                            + " exceeded; already sent today: " + alreadySent);
        }
    }

    private BigDecimal normalize(BigDecimal amount) {
        return amount.setScale(2, RoundingMode.UNNECESSARY);
    }

    private String normalizeDescription(String description) {
        if (description == null || description.isBlank()) {
            return null;
        }
        return description.trim();
    }
}