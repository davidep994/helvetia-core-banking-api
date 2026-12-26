package com.davidepinna.helvetia.transfer;

import com.davidepinna.helvetia.account.Account;
import com.davidepinna.helvetia.account.AccountRepository;
import com.davidepinna.helvetia.account.AccountType;
import com.davidepinna.helvetia.common.ApiException;
import com.davidepinna.helvetia.common.Currency;
import com.davidepinna.helvetia.customer.Customer;
import com.davidepinna.helvetia.ledger.LedgerDirection;
import com.davidepinna.helvetia.ledger.LedgerEntry;
import com.davidepinna.helvetia.ledger.LedgerEntryRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.quality.Strictness;
import org.mockito.junit.jupiter.MockitoSettings;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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

    @InjectMocks
    private TransferService transferService;

    @Test
    void depositCreditsAccountAndWritesLedgerEntry() {
        Account anna = account(1L, ANNA_IBAN, Currency.CHF, "0.00");
        when(accountRepository.findByIban(ANNA_IBAN)).thenReturn(Optional.of(anna));
        when(transferRepository.save(any(Transfer.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        TransferResponse response = transferService.deposit(
                new DepositRequest(ANNA_IBAN, new BigDecimal("5000.00"), "Salary December"));

        assertEquals(TransferType.DEPOSIT, response.type());
        assertEquals(new BigDecimal("5000.00"), anna.getBalance());
        ArgumentCaptor<LedgerEntry> captor = ArgumentCaptor.forClass(LedgerEntry.class);
        verify(ledgerEntryRepository).save(captor.capture());
        assertEquals(LedgerDirection.CREDIT, captor.getValue().getDirection());
        assertEquals(new BigDecimal("5000.00"), captor.getValue().getAmount());
        assertEquals(new BigDecimal("5000.00"), captor.getValue().getBalanceAfter());
    }

    @Test
    void withdrawalWithInsufficientFundsIsRejected() {
        Account anna = account(1L, ANNA_IBAN, Currency.CHF, "3800.00");
        when(accountRepository.findByIban(ANNA_IBAN)).thenReturn(Optional.of(anna));

        ApiException ex = assertThrows(ApiException.class, () -> transferService.withdraw(
                new WithdrawalRequest(ANNA_IBAN, new BigDecimal("9999.00"), "ATM withdrawal")));

        assertEquals("INSUFFICIENT_FUNDS", ex.getCode());
        assertEquals(new BigDecimal("3800.00"), anna.getBalance());
        verify(transferRepository, never()).save(any());
        verify(ledgerEntryRepository, never()).save(any());
    }

    @Test
    void transferMovesMoneyAndWritesTwoLedgerEntriesSummingToZero() {
        Account anna = account(1L, ANNA_IBAN, Currency.CHF, "5000.00");
        Account lukas = account(2L, LUKAS_IBAN, Currency.CHF, "0.00");
        when(accountRepository.findByIban(ANNA_IBAN)).thenReturn(Optional.of(anna));
        when(accountRepository.findByIban(LUKAS_IBAN)).thenReturn(Optional.of(lukas));
        when(transferRepository.sumOutgoingBetween(eq(1L), any(), any()))
                .thenReturn(BigDecimal.ZERO);
        when(transferRepository.save(any(Transfer.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        TransferResponse response = transferService.transfer(new TransferRequest(
                ANNA_IBAN, LUKAS_IBAN, new BigDecimal("1200.00"), "Rent share January"));

        assertEquals(TransferType.TRANSFER, response.type());
        assertEquals(new BigDecimal("3800.00"), anna.getBalance());
        assertEquals(new BigDecimal("1200.00"), lukas.getBalance());
        ArgumentCaptor<LedgerEntry> captor = ArgumentCaptor.forClass(LedgerEntry.class);
        verify(ledgerEntryRepository, times(2)).save(captor.capture());
        List<LedgerEntry> entries = captor.getAllValues();
        assertEquals(new BigDecimal("-1200.00"), entries.get(0).getAmount());
        assertEquals(new BigDecimal("1200.00"), entries.get(1).getAmount());
        assertEquals(0, entries.get(0).getAmount().add(entries.get(1).getAmount())
                .compareTo(BigDecimal.ZERO));
    }

    @Test
    void transferExceedingDailyLimitIsRejected() {
        Account anna = account(1L, ANNA_IBAN, Currency.CHF, "20000.00");
        Account lukas = account(2L, LUKAS_IBAN, Currency.CHF, "0.00");
        when(accountRepository.findByIban(ANNA_IBAN)).thenReturn(Optional.of(anna));
        when(accountRepository.findByIban(LUKAS_IBAN)).thenReturn(Optional.of(lukas));
        when(transferRepository.sumOutgoingBetween(eq(1L), any(), any()))
                .thenReturn(new BigDecimal("9500.00"));

        ApiException ex = assertThrows(ApiException.class, () -> transferService.transfer(
                new TransferRequest(ANNA_IBAN, LUKAS_IBAN,
                        new BigDecimal("1000.00"), "Too much today")));

        assertEquals("DAILY_LIMIT_EXCEEDED", ex.getCode());
        assertEquals(new BigDecimal("20000.00"), anna.getBalance());
        verify(ledgerEntryRepository, never()).save(any());
    }

    @Test
    void transferBetweenDifferentCurrenciesIsRejected() {
        Account anna = account(1L, ANNA_IBAN, Currency.CHF, "5000.00");
        Account lukasEur = account(2L, LUKAS_IBAN, Currency.EUR, "0.00");
        when(accountRepository.findByIban(ANNA_IBAN)).thenReturn(Optional.of(anna));
        when(accountRepository.findByIban(LUKAS_IBAN)).thenReturn(Optional.of(lukasEur));

        ApiException ex = assertThrows(ApiException.class, () -> transferService.transfer(
                new TransferRequest(ANNA_IBAN, LUKAS_IBAN,
                        new BigDecimal("100.00"), "Wrong currency")));

        assertEquals("CURRENCY_MISMATCH", ex.getCode());
        verify(ledgerEntryRepository, never()).save(any());
    }

    @Test
    void frozenAccountCannotSendMoney() {
        Account anna = account(1L, ANNA_IBAN, Currency.CHF, "5000.00");
        anna.freeze();
        Account lukas = account(2L, LUKAS_IBAN, Currency.CHF, "0.00");
        when(accountRepository.findByIban(ANNA_IBAN)).thenReturn(Optional.of(anna));
        when(accountRepository.findByIban(LUKAS_IBAN)).thenReturn(Optional.of(lukas));

        ApiException ex = assertThrows(ApiException.class, () -> transferService.transfer(
                new TransferRequest(ANNA_IBAN, LUKAS_IBAN,
                        new BigDecimal("100.00"), "Frozen")));

        assertEquals("ACCOUNT_FROZEN", ex.getCode());
        verify(ledgerEntryRepository, never()).save(any());
    }

    @Test
    void transferToSameAccountIsRejected() {
        Account anna = account(1L, ANNA_IBAN, Currency.CHF, "5000.00");
        when(accountRepository.findByIban(ANNA_IBAN)).thenReturn(Optional.of(anna));

        ApiException ex = assertThrows(ApiException.class, () -> transferService.transfer(
                new TransferRequest(ANNA_IBAN, ANNA_IBAN,
                        new BigDecimal("100.00"), "To myself")));

        assertEquals("SAME_ACCOUNT_TRANSFER", ex.getCode());
        verify(ledgerEntryRepository, never()).save(any());
    }

    private Account account(Long id, String iban, Currency currency, String initialBalance) {
        Customer customer = new Customer("Test", "Customer",
                "test" + id + "@example.ch", "hashed-password");
        Account account = new Account(customer, iban, currency, AccountType.CURRENT);
        setId(account, id);
        BigDecimal balance = new BigDecimal(initialBalance);
        if (balance.signum() > 0) {
            account.credit(balance);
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