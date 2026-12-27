package com.davidepinna.helvetia.transfer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.davidepinna.helvetia.account.Account;
import com.davidepinna.helvetia.account.AccountRepository;
import com.davidepinna.helvetia.account.AccountType;
import com.davidepinna.helvetia.common.ApiException;
import com.davidepinna.helvetia.common.Currency;
import com.davidepinna.helvetia.customer.Customer;
import com.davidepinna.helvetia.fraud.FraudService;
import com.davidepinna.helvetia.ledger.LedgerDirection;
import com.davidepinna.helvetia.ledger.LedgerEntry;
import com.davidepinna.helvetia.ledger.LedgerEntryRepository;
import com.davidepinna.helvetia.fx.ExchangeRate;
import com.davidepinna.helvetia.fx.ExchangeRateRepository;
import com.davidepinna.helvetia.fx.FxConversionRequest;
import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.jdbc.core.JdbcTemplate;
import com.davidepinna.helvetia.auth.CurrentCustomer;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class TransferServiceTest {

    private static final String ANNA_IBAN = "CH1699999423282837796";
    private static final String LUKAS_IBAN = "CH8699999559958123020";

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private TransferRepository transferRepository;

    @Mock
    private LedgerEntryRepository ledgerEntryRepository;

    @Mock
    private JdbcTemplate jdbcTemplate;

    @Mock
    private CurrentCustomer currentCustomer;

    @Mock
    private ExchangeRateRepository exchangeRateRepository;

    @Mock
    private FraudService fraudService;

    @InjectMocks
    private TransferService transferService;

    @Test
    void depositCreditsAccountAndWritesLedgerEntry() {
        Account anna = account(1L, ANNA_IBAN, Currency.CHF, "0.00");
        when(accountRepository.findByIbanForUpdate(ANNA_IBAN)).thenReturn(Optional.of(anna));
        when(transferRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        TransferResult result = transferService.deposit(
                new DepositRequest(ANNA_IBAN, new BigDecimal("5000.00"), "Salary December"),
                "key-deposit-1");

        assertThat(result.replayed()).isFalse();
        assertThat(anna.getBalance()).isEqualByComparingTo("5000.00");
        ArgumentCaptor<LedgerEntry> captor = ArgumentCaptor.forClass(LedgerEntry.class);
        verify(ledgerEntryRepository).save(captor.capture());
        assertThat(captor.getValue().getDirection()).isEqualTo(LedgerDirection.CREDIT);
        assertThat(captor.getValue().getAmount()).isEqualByComparingTo("5000.00");
        assertThat(captor.getValue().getBalanceAfter()).isEqualByComparingTo("5000.00");
    }

    @Test
    void withdrawalWithInsufficientFundsIsRejected() {
        Account anna = account(1L, ANNA_IBAN, Currency.CHF, "3800.00");
        when(accountRepository.findByIbanForUpdate(ANNA_IBAN)).thenReturn(Optional.of(anna));

        assertThatThrownBy(() -> transferService.withdraw(
                new WithdrawalRequest(ANNA_IBAN, new BigDecimal("9999.00"), "ATM withdrawal"),
                "key-withdrawal-1"))
                .isInstanceOf(ApiException.class)
                .extracting("code").isEqualTo("INSUFFICIENT_FUNDS");

        assertThat(anna.getBalance()).isEqualByComparingTo("3800.00");
        verify(transferRepository, never()).save(any());
        verify(ledgerEntryRepository, never()).save(any());
    }

    @Test
    void transferMovesMoneyAndWritesTwoLedgerEntriesSummingToZero() {
        Account anna = account(1L, ANNA_IBAN, Currency.CHF, "5000.00");
        Account lukas = account(2L, LUKAS_IBAN, Currency.CHF, "0.00");
        when(accountRepository.findByIbanForUpdate(ANNA_IBAN)).thenReturn(Optional.of(anna));
        when(accountRepository.findByIbanForUpdate(LUKAS_IBAN)).thenReturn(Optional.of(lukas));
        when(transferRepository.sumOutgoingBetween(any(), any(), any()))
                .thenReturn(BigDecimal.ZERO);
        when(transferRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        TransferResult result = transferService.transfer(
                new TransferRequest(ANNA_IBAN, LUKAS_IBAN,
                        new BigDecimal("1200.00"), "Rent share January"),
                "key-transfer-1");

        assertThat(result.replayed()).isFalse();
        assertThat(anna.getBalance()).isEqualByComparingTo("3800.00");
        assertThat(lukas.getBalance()).isEqualByComparingTo("1200.00");

        ArgumentCaptor<LedgerEntry> captor = ArgumentCaptor.forClass(LedgerEntry.class);
        verify(ledgerEntryRepository, times(2)).save(captor.capture());
        List<LedgerEntry> entries = captor.getAllValues();
        assertThat(entries.get(0).getAmount()).isEqualByComparingTo("-1200.00");
        assertThat(entries.get(1).getAmount()).isEqualByComparingTo("1200.00");
        assertThat(entries.get(0).getAmount().add(entries.get(1).getAmount()))
                .isEqualByComparingTo("0.00");
    }

    @Test
    void transferExceedingDailyLimitIsRejected() {
        Account anna = account(1L, ANNA_IBAN, Currency.CHF, "20000.00");
        Account lukas = account(2L, LUKAS_IBAN, Currency.CHF, "0.00");
        when(accountRepository.findByIbanForUpdate(ANNA_IBAN)).thenReturn(Optional.of(anna));
        when(accountRepository.findByIbanForUpdate(LUKAS_IBAN)).thenReturn(Optional.of(lukas));
        when(transferRepository.sumOutgoingBetween(any(), any(), any()))
                .thenReturn(new BigDecimal("9500.00"));

        assertThatThrownBy(() -> transferService.transfer(
                new TransferRequest(ANNA_IBAN, LUKAS_IBAN,
                        new BigDecimal("1000.00"), null),
                "key-transfer-2"))
                .isInstanceOf(ApiException.class)
                .extracting("code").isEqualTo("DAILY_LIMIT_EXCEEDED");

        assertThat(anna.getBalance()).isEqualByComparingTo("20000.00");
        verify(ledgerEntryRepository, never()).save(any());
    }

    @Test
    void transferBetweenDifferentCurrenciesIsRejected() {
        Account anna = account(1L, ANNA_IBAN, Currency.CHF, "5000.00");
        Account euro = account(3L, "CH9309999999999999999", Currency.EUR, "0.00");
        when(accountRepository.findByIbanForUpdate(ANNA_IBAN)).thenReturn(Optional.of(anna));
        when(accountRepository.findByIbanForUpdate(euro.getIban()))
                .thenReturn(Optional.of(euro));

        assertThatThrownBy(() -> transferService.transfer(
                new TransferRequest(ANNA_IBAN, euro.getIban(),
                        new BigDecimal("100.00"), null),
                "key-transfer-3"))
                .isInstanceOf(ApiException.class)
                .extracting("code").isEqualTo("CURRENCY_MISMATCH");

        verify(ledgerEntryRepository, never()).save(any());
    }

    @Test
    void frozenAccountCannotSendMoney() {
        Account anna = account(1L, ANNA_IBAN, Currency.CHF, "5000.00");
        anna.freeze();
        Account lukas = account(2L, LUKAS_IBAN, Currency.CHF, "0.00");
        when(accountRepository.findByIbanForUpdate(ANNA_IBAN)).thenReturn(Optional.of(anna));
        when(accountRepository.findByIbanForUpdate(LUKAS_IBAN)).thenReturn(Optional.of(lukas));

        assertThatThrownBy(() -> transferService.transfer(
                new TransferRequest(ANNA_IBAN, LUKAS_IBAN,
                        new BigDecimal("100.00"), null),
                "key-transfer-4"))
                .isInstanceOf(ApiException.class)
                .extracting("code").isEqualTo("ACCOUNT_FROZEN");

        verify(ledgerEntryRepository, never()).save(any());
    }

    @Test
    void transferToSameAccountIsRejected() {
        Account anna = account(1L, ANNA_IBAN, Currency.CHF, "5000.00");
        when(accountRepository.findByIbanForUpdate(ANNA_IBAN)).thenReturn(Optional.of(anna));

        assertThatThrownBy(() -> transferService.transfer(
                new TransferRequest(ANNA_IBAN, ANNA_IBAN,
                        new BigDecimal("100.00"), null),
                "key-transfer-5"))
                .isInstanceOf(ApiException.class)
                .extracting("code").isEqualTo("SAME_ACCOUNT_TRANSFER");

        verify(ledgerEntryRepository, never()).save(any());
    }

    @Test
    void sameKeyAndSamePayloadReplaysOriginalResult() {
        Account anna = account(1L, ANNA_IBAN, Currency.CHF, "3800.00");
        Account lukas = account(2L, LUKAS_IBAN, Currency.CHF, "1200.00");
        Transfer existing = Transfer.transfer(anna, lukas,
                new BigDecimal("1200.00"), "Rent share January", "key-replay");
        when(transferRepository.findByIdempotencyKey("key-replay"))
                .thenReturn(Optional.of(existing));

        TransferResult result = transferService.transfer(
                new TransferRequest(ANNA_IBAN, LUKAS_IBAN,
                        new BigDecimal("1200.00"), "Rent share January"),
                "key-replay");

        assertThat(result.replayed()).isTrue();
        assertThat(result.transfer().reference()).isEqualTo(existing.getReference());
        assertThat(anna.getBalance()).isEqualByComparingTo("3800.00");
        assertThat(lukas.getBalance()).isEqualByComparingTo("1200.00");
        verify(transferRepository, never()).save(any());
        verify(ledgerEntryRepository, never()).save(any());
    }

    @Test
    void sameKeyWithDifferentPayloadIsRejected() {
        Account anna = account(1L, ANNA_IBAN, Currency.CHF, "3800.00");
        Account lukas = account(2L, LUKAS_IBAN, Currency.CHF, "1200.00");
        Transfer existing = Transfer.transfer(anna, lukas,
                new BigDecimal("1200.00"), "Rent share January", "key-reused");
        when(transferRepository.findByIdempotencyKey("key-reused"))
                .thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> transferService.transfer(
                new TransferRequest(ANNA_IBAN, LUKAS_IBAN,
                        new BigDecimal("999.00"), "Rent share January"),
                "key-reused"))
                .isInstanceOf(ApiException.class)
                .extracting("code").isEqualTo("IDEMPOTENCY_KEY_REUSED");

        verify(ledgerEntryRepository, never()).save(any());
    }

    @Test
    void missingIdempotencyKeyIsRejected() {
        assertThatThrownBy(() -> transferService.deposit(
                new DepositRequest(ANNA_IBAN, new BigDecimal("100.00"), null),
                null))
                .isInstanceOf(ApiException.class)
                .extracting("code").isEqualTo("IDEMPOTENCY_KEY_REQUIRED");

        verify(ledgerEntryRepository, never()).save(any());
    }

    @Test
    void fxConversionAppliesRateAndFeeWithSeparateLedgerEntries() {
        Account annaChf = account(1L, ANNA_IBAN, Currency.CHF, "3800.00");
        Account annaEur = account(3L, "CH6699999458605924955", Currency.EUR, "800.00");
        when(accountRepository.findByIbanForUpdate(ANNA_IBAN))
                .thenReturn(Optional.of(annaChf));
        when(accountRepository.findByIbanForUpdate(annaEur.getIban()))
                .thenReturn(Optional.of(annaEur));
        when(exchangeRateRepository.findByBaseCurrencyAndQuoteCurrency(
                Currency.CHF, Currency.EUR))
                .thenReturn(Optional.of(new ExchangeRate(
                        Currency.CHF, Currency.EUR, new BigDecimal("0.94000000"))));
        when(transferRepository.sumOutgoingBetween(any(), any(), any()))
                .thenReturn(BigDecimal.ZERO);
        when(transferRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        TransferResult result = transferService.convert(
                new FxConversionRequest(ANNA_IBAN, annaEur.getIban(),
                        new BigDecimal("1000.00"), "Holiday money"),
                "key-fx-1");

        assertThat(result.transfer().convertedAmount()).isEqualByComparingTo("940.00");
        assertThat(result.transfer().feeAmount()).isEqualByComparingTo("5.00");
        assertThat(annaChf.getBalance()).isEqualByComparingTo("2795.00");
        assertThat(annaEur.getBalance()).isEqualByComparingTo("1740.00");

        ArgumentCaptor<LedgerEntry> captor = ArgumentCaptor.forClass(LedgerEntry.class);
        verify(ledgerEntryRepository, times(3)).save(captor.capture());
        List<LedgerEntry> entries = captor.getAllValues();
        assertThat(entries.get(0).getAmount()).isEqualByComparingTo("-1000.00");
        assertThat(entries.get(1).getAmount()).isEqualByComparingTo("-5.00");
        assertThat(entries.get(2).getAmount()).isEqualByComparingTo("940.00");
    }

    @Test
    void fxConversionWithSameCurrencyIsRejected() {
        Account anna = account(1L, ANNA_IBAN, Currency.CHF, "3800.00");
        Account lukas = account(2L, LUKAS_IBAN, Currency.CHF, "1350.00");
        when(accountRepository.findByIbanForUpdate(ANNA_IBAN))
                .thenReturn(Optional.of(anna));
        when(accountRepository.findByIbanForUpdate(LUKAS_IBAN))
                .thenReturn(Optional.of(lukas));

        assertThatThrownBy(() -> transferService.convert(
                new FxConversionRequest(ANNA_IBAN, LUKAS_IBAN,
                        new BigDecimal("100.00"), null),
                "key-fx-2"))
                .isInstanceOf(ApiException.class)
                .extracting("code").isEqualTo("SAME_CURRENCY");

        verify(ledgerEntryRepository, never()).save(any());
    }

    private Account account(Long id, String iban, Currency currency, String balance) {
        Customer customer = new Customer("Anna", "Muster",
                "anna.muster@example.ch", "hash");
        Account account = new Account(customer, iban, currency, AccountType.CURRENT);
        setId(account, id);
        BigDecimal initial = new BigDecimal(balance);
        if (initial.signum() > 0) {
            account.credit(initial);
        }
        return account;
    }

    private void setId(Account account, Long id) {
        try {
            Field field = Account.class.getDeclaredField("id");
            field.setAccessible(true);
            field.set(account, id);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}