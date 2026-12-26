package com.davidepinna.helvetia.account;

import com.davidepinna.helvetia.common.ApiException;
import com.davidepinna.helvetia.customer.Customer;
import com.davidepinna.helvetia.customer.CustomerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
public class AccountService {

    private static final int MAX_IBAN_ATTEMPTS = 10;

    private final AccountRepository accountRepository;
    private final CustomerRepository customerRepository;

    public AccountService(AccountRepository accountRepository,
                          CustomerRepository customerRepository) {
        this.accountRepository = accountRepository;
        this.customerRepository = customerRepository;
    }

    @Transactional
    public AccountResponse openAccount(OpenAccountRequest request) {
        Customer customer = customerRepository.findById(request.customerId())
                .orElseThrow(() -> ApiException.notFound(
                        "CUSTOMER_NOT_FOUND",
                        "Customer " + request.customerId() + " not found"));

        if (!customer.isActive()) {
            throw ApiException.conflict(
                    "CUSTOMER_BLOCKED",
                    "A blocked customer cannot open accounts");
        }

        Account account = new Account(
                customer,
                generateUniqueIban(),
                request.currency(),
                request.type()
        );

        return AccountResponse.from(accountRepository.save(account));
    }

    @Transactional(readOnly = true)
    public List<AccountResponse> listByCustomer(Long customerId) {
        if (!customerRepository.existsById(customerId)) {
            throw ApiException.notFound(
                    "CUSTOMER_NOT_FOUND",
                    "Customer " + customerId + " not found");
        }
        return accountRepository.findByCustomerIdOrderByOpenedAtAsc(customerId)
                .stream()
                .map(AccountResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public AccountResponse getByIban(String iban) {
        String normalized = iban.replace(" ", "").toUpperCase(Locale.ROOT);
        return accountRepository.findByIban(normalized)
                .map(AccountResponse::from)
                .orElseThrow(() -> ApiException.notFound(
                        "ACCOUNT_NOT_FOUND",
                        "Account " + IbanGenerator.format(normalized) + " not found"));
    }

    private String generateUniqueIban() {
        for (int attempt = 0; attempt < MAX_IBAN_ATTEMPTS; attempt++) {
            String iban = IbanGenerator.generate();
            if (!accountRepository.existsByIban(iban)) {
                return iban;
            }
        }
        throw new IllegalStateException("Could not generate a unique IBAN");
    }
}