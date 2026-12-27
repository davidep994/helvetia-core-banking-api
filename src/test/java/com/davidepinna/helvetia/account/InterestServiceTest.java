package com.davidepinna.helvetia.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.davidepinna.helvetia.common.Currency;
import com.davidepinna.helvetia.customer.Customer;
import com.davidepinna.helvetia.ledger.LedgerEntryRepository;
import com.davidepinna.helvetia.transfer.Transfer;
import com.davidepinna.helvetia.transfer.TransferRepository;
import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class InterestServiceTest {

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private TransferRepository transferRepository;

    @Mock
    private LedgerEntryRepository ledgerEntryRepository;

    private InterestService interestService() {
        return new InterestService(accountRepository, transferRepository,
                ledgerEntryRepository,
                new BigDecimal("0.015"), new BigDecimal("0.020"));
    }

    private Account savingsAccount(String balance) throws Exception {
        Customer anna = new Customer("Anna", "Muster", "anna.muster@example.ch", "hash");
        Account account = new Account(anna, "CH6699999458605924955",
                Currency.EUR, AccountType.SAVINGS);
        Field id = Account.class.getDeclaredField("id");
        id.setAccessible(true);
        id.set(account, 3L);
        Field balanceField = Account.class.getDeclaredField("balance");
        balanceField.setAccessible(true);
        balanceField.set(account, new BigDecimal(balance));
        return account;
    }

    @Test
    void creditsMonthlyInterestToSavingsAccount() throws Exception {
        Account account = savingsAccount("1740.00");
        when(accountRepository.findByTypeAndStatusNotOrderByIdAsc(
                AccountType.SAVINGS, AccountStatus.CLOSED))
                .thenReturn(List.of(account));
        when(accountRepository.findByIbanForUpdate(account.getIban()))
                .thenReturn(Optional.of(account));
        when(transferRepository.findByIdempotencyKey("interest-2026-12-3"))
                .thenReturn(Optional.empty());
        when(transferRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        InterestService.InterestSummary summary =
                interestService().runMonthlyInterest(YearMonth.of(2026, 12));

        // 1740 * 2% / 12 = 2.90
        assertThat(summary.creditedAccounts()).isEqualTo(1);
        assertThat(summary.totalCredited()).isEqualByComparingTo("2.90");
        assertThat(account.getBalance()).isEqualByComparingTo("1742.90");
        verify(ledgerEntryRepository).save(any());
    }

    @Test
    void secondRunForSamePeriodDoesNotCreditTwice() throws Exception {
        Account account = savingsAccount("1740.00");
        Transfer existing = Transfer.interest(account, new BigDecimal("2.90"),
                "Savings interest 2026-12", "interest-2026-12-3");
        when(accountRepository.findByTypeAndStatusNotOrderByIdAsc(
                AccountType.SAVINGS, AccountStatus.CLOSED))
                .thenReturn(List.of(account));
        when(accountRepository.findByIbanForUpdate(account.getIban()))
                .thenReturn(Optional.of(account));
        when(transferRepository.findByIdempotencyKey("interest-2026-12-3"))
                .thenReturn(Optional.of(existing));

        InterestService.InterestSummary summary =
                interestService().runMonthlyInterest(YearMonth.of(2026, 12));

        assertThat(summary.creditedAccounts()).isZero();
        assertThat(summary.skippedAccounts()).isEqualTo(1);
        assertThat(account.getBalance()).isEqualByComparingTo("1740.00");
        verify(ledgerEntryRepository, never()).save(any());
    }
}