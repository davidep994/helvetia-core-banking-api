package com.davidepinna.helvetia.transfer;

import static org.assertj.core.api.Assertions.assertThat;

import com.davidepinna.helvetia.account.Account;
import com.davidepinna.helvetia.account.AccountRepository;
import com.davidepinna.helvetia.account.AccountType;
import com.davidepinna.helvetia.account.IbanGenerator;
import com.davidepinna.helvetia.common.ApiException;
import com.davidepinna.helvetia.common.Currency;
import com.davidepinna.helvetia.customer.Customer;
import com.davidepinna.helvetia.customer.CustomerRepository;
import com.davidepinna.helvetia.ledger.LedgerEntryRepository;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class TransferConcurrencyTest {

    @Autowired
    private TransferService transferService;

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private LedgerEntryRepository ledgerEntryRepository;

    @Test
    void parallelTransfersNeverOverdrawTheAccount() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        Customer customer = customerRepository.save(new Customer(
                "Concurrency", "Test", "concurrency-" + suffix + "@example.ch", "hash"));
        Account source = accountRepository.save(new Account(
                customer, IbanGenerator.generate(), Currency.CHF, AccountType.CURRENT));
        Account destination = accountRepository.save(new Account(
                customer, IbanGenerator.generate(), Currency.CHF, AccountType.CURRENT));

        transferService.deposit(new DepositRequest(
                        source.getIban(), new BigDecimal("1000.00"), "Concurrency seed"),
                "concurrency-seed-" + suffix);

        int attempts = 20;
        ExecutorService pool = Executors.newFixedThreadPool(10);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<String>> futures = new ArrayList<>();

        for (int i = 0; i < attempts; i++) {
            int index = i;
            futures.add(pool.submit(() -> {
                start.await();
                try {
                    transferService.transfer(new TransferRequest(
                                    source.getIban(), destination.getIban(),
                                    new BigDecimal("100.00"), "Parallel transfer"),
                            "concurrency-" + suffix + "-" + index);
                    return "OK";
                } catch (ApiException e) {
                    return e.getCode();
                }
            }));
        }

        start.countDown();
        List<String> outcomes = new ArrayList<>();
        for (Future<String> future : futures) {
            outcomes.add(future.get(60, TimeUnit.SECONDS));
        }
        pool.shutdown();

        assertThat(outcomes.stream().filter("OK"::equals).count()).isEqualTo(10);
        assertThat(outcomes.stream().filter("INSUFFICIENT_FUNDS"::equals).count())
                .isEqualTo(10);

        Account sourceAfter = accountRepository.findByIban(source.getIban()).orElseThrow();
        Account destinationAfter = accountRepository.findByIban(destination.getIban())
                .orElseThrow();
        assertThat(sourceAfter.getBalance()).isEqualByComparingTo("0.00");
        assertThat(destinationAfter.getBalance()).isEqualByComparingTo("1000.00");

        // The cached balance must always match the immutable ledger.
        assertThat(ledgerEntryRepository.sumAmountByAccountId(sourceAfter.getId()))
                .isEqualByComparingTo(sourceAfter.getBalance());
        assertThat(ledgerEntryRepository.sumAmountByAccountId(destinationAfter.getId()))
                .isEqualByComparingTo(destinationAfter.getBalance());
    }
}