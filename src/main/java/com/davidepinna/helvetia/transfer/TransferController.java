package com.davidepinna.helvetia.transfer;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;

@Tag(name = "Transfers")
@RestController
@RequestMapping("/api")
public class TransferController {

    private final TransferService transferService;

    public TransferController(TransferService transferService) {
        this.transferService = transferService;
    }

    @PostMapping("/deposits")
    public ResponseEntity<TransferResponse> deposit(@Valid @RequestBody DepositRequest request) {
        TransferResponse response = transferService.deposit(request);
        return ResponseEntity
                .created(URI.create("/api/transfers/" + response.reference()))
                .body(response);
    }

    @PostMapping("/withdrawals")
    public ResponseEntity<TransferResponse> withdraw(@Valid @RequestBody WithdrawalRequest request) {
        TransferResponse response = transferService.withdraw(request);
        return ResponseEntity
                .created(URI.create("/api/transfers/" + response.reference()))
                .body(response);
    }

    @PostMapping("/transfers")
    public ResponseEntity<TransferResponse> transfer(@Valid @RequestBody TransferRequest request) {
        TransferResponse response = transferService.transfer(request);
        return ResponseEntity
                .created(URI.create("/api/transfers/" + response.reference()))
                .body(response);
    }

    @GetMapping("/transfers/{reference}")
    public TransferResponse getByReference(@PathVariable String reference) {
        return transferService.getByReference(reference);
    }
}