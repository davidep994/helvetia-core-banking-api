package com.davidepinna.helvetia.common;

import com.davidepinna.helvetia.account.Account;
import com.davidepinna.helvetia.account.AccountRepository;
import com.davidepinna.helvetia.account.AccountType;
import com.davidepinna.helvetia.account.IbanGenerator;
import com.davidepinna.helvetia.customer.Customer;
import com.davidepinna.helvetia.customer.CustomerRepository;
import com.davidepinna.helvetia.ledger.LedgerEntry;
import com.davidepinna.helvetia.ledger.LedgerEntryRepository;
import com.davidepinna.helvetia.transfer.Transfer;
import com.davidepinna.helvetia.transfer.TransferRepository;
import java.math.BigDecimal;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@ConditionalOnProperty(name = "demo.seed.enabled", havingValue = "true")
public class DemoDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);

    private final CustomerRepository customerRepository;
    private final AccountRepository accountRepository;
    private final TransferRepository transferRepository;
    private final LedgerEntryRepository ledgerEntryRepository;
    private final PasswordEncoder passwordEncoder;

    public DemoDataSeeder(CustomerRepository customerRepository,
                          AccountRepository accountRepository,
                          TransferRepository transferRepository,
                          LedgerEntryRepository ledgerEntryRepository,
                          PasswordEncoder passwordEncoder) {
        this.customerRepository = customerRepository;
        this.accountRepository = accountRepository;
        this.transferRepository = transferRepository;
        this.ledgerEntryRepository = ledgerEntryRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (customerRepository.existsByEmail("admin@helvetia.example")) {
            log.info("Demo data already present, skipping seed");
            return;
        }

        Customer admin = new Customer("Helvetia", "Admin",
                "admin@helvetia.example", passwordEncoder.encode("admin-demo-2026"));
        admin.promoteToAdmin();
        customerRepository.save(admin);

        Customer anna = customerRepository.save(new Customer("Anna", "Muster",
                "anna.muster@example.ch", passwordEncoder.encode("anna-demo-2026")));
        Customer lukas = customerRepository.save(new Customer("Lukas", "Frei",
                "lukas.frei@example.ch", passwordEncoder.encode("lukas-demo-2026")));

        Account annaChf = accountRepository.save(new Account(
                anna, IbanGenerator.generate(), Currency.CHF, AccountType.CURRENT));
        Account annaEur = accountRepository.save(new Account(
                anna, IbanGenerator.generate(), Currency.EUR, AccountType.SAVINGS));
        Account lukasChf = accountRepository.save(new Account(
                lukas, IbanGenerator.generate(), Currency.CHF, AccountType.CURRENT));

        deposit(annaChf, "5000.00", "Salary December", "demo-seed-salary-anna");
        transfer(annaChf, lukasChf, "1200.00", "Rent share January", "demo-seed-rent");
        deposit(lukasChf, "2500.00", "Salary December", "demo-seed-salary-lukas");
        deposit(annaEur, "800.00", "Holiday savings", "demo-seed-eur-anna");

        log.info("Demo data seeded: admin, Anna Muster and Lukas Frei with accounts");
    }

    private void deposit(Account account, String amount, String description, String key) {
        BigDecimal value = new BigDecimal(amount);
        account.credit(value);
        Transfer transfer = transferRepository.save(
                Transfer.deposit(account, value, description, key));
        ledgerEntryRepository.save(
                LedgerEntry.credit(account, transfer, value, account.getBalance()));
    }

    private void transfer(Account source, Account destination, String amount,
                          String description, String key) {
        BigDecimal value = new BigDecimal(amount);
        source.debit(value);
        destination.credit(value);
        Transfer transfer = transferRepository.save(
                Transfer.transfer(source, destination, value, description, key));
        ledgerEntryRepository.save(
                LedgerEntry.debit(source, transfer, value, source.getBalance()));
        ledgerEntryRepository.save(
                LedgerEntry.credit(destination, transfer, value, destination.getBalance()));
    }
}