package com.davidepinna.helvetia.account;

import com.davidepinna.helvetia.common.Currency;
import com.davidepinna.helvetia.ledger.LedgerEntry;
import com.davidepinna.helvetia.ledger.LedgerEntryRepository;
import com.davidepinna.helvetia.transfer.Transfer;
import com.davidepinna.helvetia.transfer.TransferRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InterestService {

    private static final Logger log = LoggerFactory.getLogger(InterestService.class);
    private static final BigDecimal MONTHS_PER_YEAR = new BigDecimal("12");
    private static final BigDecimal MINIMUM_INTEREST = new BigDecimal("0.01");

    private final AccountRepository accountRepository;
    private final TransferRepository transferRepository;
    private final LedgerEntryRepository ledgerEntryRepository;
    private final BigDecimal chfRate;
    private final BigDecimal eurRate;

    public InterestService(AccountRepository accountRepository,
                           TransferRepository transferRepository,
                           LedgerEntryRepository ledgerEntryRepository,
                           @Value("${interest.rate.chf}") BigDecimal chfRate,
                           @Value("${interest.rate.eur}") BigDecimal eurRate) {
        this.accountRepository = accountRepository;
        this.transferRepository = transferRepository;
        this.ledgerEntryRepository = ledgerEntryRepository;
        this.chfRate = chfRate;
        this.eurRate = eurRate;
    }

    /** First day of each month at 02:00 Zurich time, for the previous month. */
    @Scheduled(cron = "0 0 2 1 * *", zone = "Europe/Zurich")
    public void scheduledMonthlyInterest() {
        YearMonth previous = YearMonth.now(ZoneId.of("Europe/Zurich")).minusMonths(1);
        InterestSummary summary = runMonthlyInterest(previous);
        log.info("Monthly interest for {}: {} accounts credited, {} skipped",
                previous, summary.creditedAccounts(), summary.skippedAccounts());
    }

    @Transactional
    public InterestSummary runMonthlyInterest(YearMonth period) {
        List<Account> savings = accountRepository
                .findByTypeAndStatusNotOrderByIdAsc(AccountType.SAVINGS, AccountStatus.CLOSED);

        int credited = 0;
        int skipped = 0;
        BigDecimal totalCredited = BigDecimal.ZERO;

        for (Account candidate : savings) {
            Account account = accountRepository.findByIbanForUpdate(candidate.getIban())
                    .orElseThrow();
            String key = "interest-" + period + "-" + account.getId();
            if (transferRepository.findByIdempotencyKey(key).isPresent()) {
                skipped++;
                continue;
            }
            BigDecimal interest = monthlyInterest(account);
            if (interest.compareTo(MINIMUM_INTEREST) < 0) {
                skipped++;
                continue;
            }
            account.credit(interest);
            Transfer transfer = transferRepository.save(Transfer.interest(
                    account, interest, "Savings interest " + period, key));
            ledgerEntryRepository.save(LedgerEntry.credit(
                    account, transfer, interest, account.getBalance()));
            credited++;
            totalCredited = totalCredited.add(interest);
        }
        return new InterestSummary(period.toString(), credited, skipped, totalCredited);
    }

    private BigDecimal monthlyInterest(Account account) {
        BigDecimal annualRate = account.getCurrency() == Currency.CHF ? chfRate : eurRate;
        return account.getBalance()
                .multiply(annualRate)
                .divide(MONTHS_PER_YEAR, 2, RoundingMode.HALF_UP);
    }

    public record InterestSummary(String period, int creditedAccounts,
                                  int skippedAccounts, BigDecimal totalCredited) {
    }
}