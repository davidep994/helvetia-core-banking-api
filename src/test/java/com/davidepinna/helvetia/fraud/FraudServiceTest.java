package com.davidepinna.helvetia.fraud;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.davidepinna.helvetia.account.Account;
import com.davidepinna.helvetia.account.AccountType;
import com.davidepinna.helvetia.common.ApiException;
import com.davidepinna.helvetia.common.Currency;
import com.davidepinna.helvetia.customer.Customer;
import com.davidepinna.helvetia.transfer.TransferRepository;
import java.lang.reflect.Field;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class FraudServiceTest {

    @Mock
    private TransferRepository transferRepository;

    @Mock
    private FraudAuditService fraudAuditService;

    private FraudService fraudService() {
        return new FraudService(transferRepository, fraudAuditService,
                new BigDecimal("5000"), 5, 60);
    }

    private Account account() throws Exception {
        Customer anna = new Customer("Anna", "Muster", "anna.muster@example.ch", "hash");
        Field customerId = Customer.class.getDeclaredField("id");
        customerId.setAccessible(true);
        customerId.set(anna, 2L);
        Account account = new Account(anna, "CH8299999366556629388",
                Currency.CHF, AccountType.CURRENT);
        Field id = Account.class.getDeclaredField("id");
        id.setAccessible(true);
        id.set(account, 1L);
        return account;
    }

    @Test
    void largeAmountRequiresManualReview() throws Exception {
        Account account = account();

        assertThatThrownBy(() -> fraudService()
                .checkOutgoing(account, new BigDecimal("5000.00")))
                .isInstanceOf(ApiException.class)
                .extracting("code").isEqualTo("FRAUD_REVIEW_REQUIRED");

        verify(fraudAuditService).recordFlag(eq(2L), eq(account.getIban()),
                eq("SINGLE_AMOUNT"), any());
    }

    @Test
    void tooManyRecentMovementsAreBlocked() throws Exception {
        Account account = account();
        when(transferRepository.countBySourceAccountIdAndCreatedAtAfter(eq(1L), any()))
                .thenReturn(5L);

        assertThatThrownBy(() -> fraudService()
                .checkOutgoing(account, new BigDecimal("100.00")))
                .isInstanceOf(ApiException.class)
                .extracting("code").isEqualTo("FRAUD_VELOCITY_LIMIT");

        verify(fraudAuditService).recordFlag(eq(2L), eq(account.getIban()),
                eq("VELOCITY"), any());
    }

    @Test
    void normalMovementPasses() throws Exception {
        Account account = account();
        when(transferRepository.countBySourceAccountIdAndCreatedAtAfter(eq(1L), any()))
                .thenReturn(2L);

        assertThatCode(() -> fraudService()
                .checkOutgoing(account, new BigDecimal("100.00")))
                .doesNotThrowAnyException();
    }
}