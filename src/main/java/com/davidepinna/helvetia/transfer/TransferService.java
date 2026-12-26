package com.davidepinna.helvetia.transfer;

import com.davidepinna.helvetia.account.Account;
import com.davidepinna.helvetia.account.AccountRepository;
import com.davidepinna.helvetia.account.AccountStatus;
import com.davidepinna.helvetia.common.ApiException;
import com.davidepinna.helvetia.ledger.LedgerEntry;
import com.davidepinna.helvetia.ledger.LedgerEntryRepository;
import com.davidepinna.helvetia.ledger.StatementEntryResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Locale;

@Service
public class TransferService {

    private static final ZoneId BANK_ZONE = ZoneId.of("Europe/Zurich");

    private final AccountRepository accountRepository;
    private final TransferRepository transferRepository;
    private final LedgerEntryRepository ledgerEntryRepository;

    public TransferService(AccountRepository accountRepository,
                           TransferRepository transferRepository,
                           LedgerEntryRepository ledgerEntryRepository) {
        this.accountRepository = accountRepository;
        this.transferRepository = transferRepository;
        this.ledgerEntryRepository = ledgerEntryRepository;
    }

    @Transactional
    public TransferResponse deposit(DepositRequest request) {
        Account account = loadAccount(request.iban());
        requireCanReceive(account);
        BigDecimal amount = normalize(request.amount());

        account.credit(amount);
        Transfer transfer = transferRepository.save(
                Transfer.deposit(account, amount, normalizeDescription(request.description())));
        ledgerEntryRepository.save(
                LedgerEntry.credit(account, transfer, amount, account.getBalance()));

        return TransferResponse.from(transfer);
    }

    @Transactional
    public TransferResponse withdraw(WithdrawalRequest request) {
        Account account = loadAccount(request.iban());
        requireCanSend(account);
        BigDecimal amount = normalize(request.amount());
        requireSufficientFunds(account, amount);
        requireWithinDailyLimit(account, amount);

        account.debit(amount);
        Transfer transfer = transferRepository.save(
                Transfer.withdrawal(account, amount, normalizeDescription(request.description())));
        ledgerEntryRepository.save(
                LedgerEntry.debit(account, transfer, amount, account.getBalance()));

        return TransferResponse.from(transfer);
    }

    @Transactional
    public TransferResponse transfer(TransferRequest request) {
        Account source = loadAccount(request.sourceIban());
        Account destination = loadAccount(request.destinationIban());

        if (source.getId().equals(destination.getId())) {
            throw ApiException.badRequest("SAME_ACCOUNT_TRANSFER",
                    "Source and destination accounts must be different");
        }
        requireCanSend(source);
        requireCanReceive(destination);
        if (source.getCurrency() != destination.getCurrency()) {
            throw ApiException.badRequest("CURRENCY_MISMATCH",
                    "Transfers require matching currencies; use FX conversion instead");
        }
        BigDecimal amount = normalize(request.amount());
        requireSufficientFunds(source, amount);
        requireWithinDailyLimit(source, amount);

        source.debit(amount);
        destination.credit(amount);
        Transfer transfer = transferRepository.save(
                Transfer.transfer(source, destination, amount,
                        normalizeDescription(request.description())));
        ledgerEntryRepository.save(
                LedgerEntry.debit(source, transfer, amount, source.getBalance()));
        ledgerEntryRepository.save(
                LedgerEntry.credit(destination, transfer, amount, destination.getBalance()));

        return TransferResponse.from(transfer);
    }

    @Transactional(readOnly = true)
    public TransferResponse getByReference(String reference) {
        return transferRepository.findByReference(reference)
                .map(TransferResponse::from)
                .orElseThrow(() -> ApiException.notFound("TRANSFER_NOT_FOUND",
                        "No transfer found with reference " + reference));
    }

    @Transactional(readOnly = true)
    public Page<StatementEntryResponse> statement(String iban, Pageable pageable) {
        Account account = loadAccount(iban);
        return ledgerEntryRepository
                .findByAccountIdOrderByCreatedAtDescIdDesc(account.getId(), pageable)
                .map(StatementEntryResponse::from);
    }

    private Account loadAccount(String iban) {
        String normalized = iban.replace(" ", "").toUpperCase(Locale.ROOT);
        return accountRepository.findByIban(normalized)
                .orElseThrow(() -> ApiException.notFound("ACCOUNT_NOT_FOUND",
                        "No account found with IBAN " + normalized));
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
                    "Account " + account.getIban() + " is closed and cannot receive money");
        }
    }

    private void requireSufficientFunds(Account account, BigDecimal amount) {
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
        BigDecimal alreadySent = transferRepository
                .sumOutgoingBetween(account.getId(), from, to);
        if (alreadySent.add(amount).compareTo(account.getDailyLimit()) > 0) {
            throw ApiException.conflict("DAILY_LIMIT_EXCEEDED",
                    "Daily limit of " + account.getDailyLimit() + " " + account.getCurrency()
                            + " would be exceeded; already sent today: " + alreadySent);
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