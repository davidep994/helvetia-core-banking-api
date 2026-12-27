package com.davidepinna.helvetia.ledger;

import com.davidepinna.helvetia.transfer.TransferService;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/accounts")
@Tag(name = "Statements")
public class StatementController {

    private final TransferService transferService;

    public StatementController(TransferService transferService) {
        this.transferService = transferService;
    }

    @GetMapping("/{iban}/statement")
    public Page<StatementEntryResponse> statement(
            @PathVariable String iban,
            @PageableDefault(size = 20) Pageable pageable) {
        return transferService.statement(iban, pageable);
    }

    @GetMapping("/{iban}/reconciliation")
    public ReconciliationResponse reconciliation(@PathVariable String iban) {
        return transferService.reconciliation(iban);
    }
}