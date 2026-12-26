package com.davidepinna.helvetia.account;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/accounts")
@Tag(name = "Accounts", description = "Account opening and lookup")
public class AccountController {

    private final AccountService accountService;

    public AccountController(AccountService accountService) {
        this.accountService = accountService;
    }

    @PostMapping
    public ResponseEntity<AccountResponse> openAccount(
            @Valid @RequestBody OpenAccountRequest request) {
        AccountResponse created = accountService.openAccount(request);
        return ResponseEntity
                .created(URI.create("/api/accounts/" + created.iban()))
                .body(created);
    }

    @GetMapping
    public List<AccountResponse> listByCustomer(@RequestParam Long customerId) {
        return accountService.listByCustomer(customerId);
    }

    @GetMapping("/{iban}")
    public AccountResponse getByIban(@PathVariable String iban) {
        return accountService.getByIban(iban);
    }
}