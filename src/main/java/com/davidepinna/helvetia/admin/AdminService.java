package com.davidepinna.helvetia.admin;

import com.davidepinna.helvetia.account.Account;
import com.davidepinna.helvetia.account.AccountRepository;
import com.davidepinna.helvetia.account.AccountResponse;
import com.davidepinna.helvetia.account.AccountStatus;
import com.davidepinna.helvetia.auth.CurrentCustomer;
import com.davidepinna.helvetia.common.ApiException;
import java.util.Locale;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminService {

    private final AccountRepository accountRepository;
    private final AuditLogRepository auditLogRepository;
    private final CurrentCustomer currentCustomer;

    public AdminService(AccountRepository accountRepository,
                        AuditLogRepository auditLogRepository,
                        CurrentCustomer currentCustomer) {
        this.accountRepository = accountRepository;
        this.auditLogRepository = auditLogRepository;
        this.currentCustomer = currentCustomer;
    }

    @Transactional
    public AccountResponse freezeAccount(String iban) {
        Account account = loadAccount(iban);
        if (account.getStatus() == AccountStatus.CLOSED) {
            throw ApiException.conflict("ACCOUNT_CLOSED",
                    "Account " + account.getIban() + " is closed");
        }
        account.freeze();
        audit("ACCOUNT_FROZEN", account.getIban(),
                "Account frozen by admin " + currentCustomer.id());
        return AccountResponse.from(account);
    }

    @Transactional
    public AccountResponse unfreezeAccount(String iban) {
        Account account = loadAccount(iban);
        if (account.getStatus() == AccountStatus.CLOSED) {
            throw ApiException.conflict("ACCOUNT_CLOSED",
                    "Account " + account.getIban() + " is closed");
        }
        account.unfreeze();
        audit("ACCOUNT_UNFROZEN", account.getIban(),
                "Account unfrozen by admin " + currentCustomer.id());
        return AccountResponse.from(account);
    }

    private Account loadAccount(String iban) {
        String normalized = iban.replace(" ", "").toUpperCase(Locale.ROOT);
        return accountRepository.findByIban(normalized)
                .orElseThrow(() -> ApiException.notFound("ACCOUNT_NOT_FOUND",
                        "Account " + normalized + " does not exist"));
    }

    private void audit(String action, String target, String details) {
        auditLogRepository.save(new AuditLog(currentCustomer.id(), action, target, details));
    }
}