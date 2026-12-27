package com.davidepinna.helvetia.admin;

import com.davidepinna.helvetia.account.AccountResponse;
import com.davidepinna.helvetia.account.InterestService;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestParam;
import java.time.YearMonth;


@RestController
@RequestMapping("/api/admin")
@Tag(name = "Admin")
public class AdminController {

    private final AdminService adminService;
    private final InterestService interestService;

    public AdminController(AdminService adminService, InterestService interestService) {
        this.adminService = adminService;
        this.interestService = interestService;
    }

    @PostMapping("/accounts/{iban}/freeze")
    public AccountResponse freeze(@PathVariable String iban) {
        return adminService.freezeAccount(iban);
    }

    @PostMapping("/accounts/{iban}/unfreeze")
    public AccountResponse unfreeze(@PathVariable String iban) {
        return adminService.unfreezeAccount(iban);
    }

    @PostMapping("/interest/run")
    public InterestService.InterestSummary runInterest(
            @RequestParam(required = false) String period) {
        YearMonth yearMonth = period == null
                ? YearMonth.now(java.time.ZoneId.of("Europe/Zurich")).minusMonths(1)
                : YearMonth.parse(period);
        return interestService.runMonthlyInterest(yearMonth);
    }
}