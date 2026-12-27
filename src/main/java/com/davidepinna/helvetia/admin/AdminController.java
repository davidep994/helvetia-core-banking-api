package com.davidepinna.helvetia.admin;

import com.davidepinna.helvetia.account.AccountResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin")
@Tag(name = "Admin")
public class AdminController {

    private final AdminService adminService;

    public AdminController(AdminService adminService) {
        this.adminService = adminService;
    }

    @PostMapping("/accounts/{iban}/freeze")
    public AccountResponse freeze(@PathVariable String iban) {
        return adminService.freezeAccount(iban);
    }

    @PostMapping("/accounts/{iban}/unfreeze")
    public AccountResponse unfreeze(@PathVariable String iban) {
        return adminService.unfreezeAccount(iban);
    }
}