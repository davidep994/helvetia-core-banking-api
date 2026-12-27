package com.davidepinna.helvetia.account;

import com.davidepinna.helvetia.auth.CurrentCustomer;
import com.davidepinna.helvetia.common.ApiException;
import com.davidepinna.helvetia.customer.Customer;
import com.davidepinna.helvetia.customer.CustomerRepository;
import com.davidepinna.helvetia.customer.CustomerStatus;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccountService {

    private final AccountRepository accountRepository;
    private final CustomerRepository customerRepository;
    private final CurrentCustomer currentCustomer;

    public AccountService(AccountRepository accountRepository,
                          CustomerRepository customerRepository,
                          CurrentCustomer currentCustomer) {
        this.accountRepository = accountRepository;
        this.customerRepository = customerRepository;
        this.currentCustomer = currentCustomer;
    }

    @Transactional
    public AccountResponse openAccount(OpenAccountRequest request) {
        currentCustomer.requireSelfOrAdmin(request.customerId());
        Customer customer = customerRepository.findById(request.customerId())
                .orElseThrow(() -> ApiException.notFound("CUSTOMER_NOT_FOUND",
                        "Customer " + request.customerId() + " does not exist"));
        if (customer.getStatus() == CustomerStatus.BLOCKED) {
            throw ApiException.conflict("CUSTOMER_BLOCKED",
                    "Customer " + request.customerId() + " is blocked");
        }
        String iban = generateUniqueIban();
        Account account = new Account(customer, iban, request.currency(), request.type());
        return AccountResponse.from(accountRepository.save(account));
    }

    @Transactional(readOnly = true)
    public List<AccountResponse> listByCustomer(Long customerId) {
        currentCustomer.requireSelfOrAdmin(customerId);
        if (!customerRepository.existsById(customerId)) {
            throw ApiException.notFound("CUSTOMER_NOT_FOUND",
                    "Customer " + customerId + " does not exist");
        }
        return accountRepository.findByCustomerIdOrderByOpenedAtAsc(customerId)
                .stream()
                .map(AccountResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public AccountResponse getByIban(String iban) {
        String normalized = iban.replace(" ", "").toUpperCase(Locale.ROOT);
        Account account = accountRepository.findByIban(normalized)
                .orElseThrow(() -> ApiException.notFound("ACCOUNT_NOT_FOUND",
                        "Account " + normalized + " does not exist"));
        currentCustomer.requireOwnerOrAdmin(account);
        return AccountResponse.from(account);
    }

    private String generateUniqueIban() {
        for (int attempt = 0; attempt < 10; attempt++) {
            String iban = IbanGenerator.generate();
            if (!accountRepository.existsByIban(iban)) {
                return iban;
            }
        }
        throw new IllegalStateException("Could not generate a unique IBAN");
    }
}