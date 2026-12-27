package com.davidepinna.helvetia.fx;

import com.davidepinna.helvetia.admin.AuditLog;
import com.davidepinna.helvetia.admin.AuditLogRepository;
import com.davidepinna.helvetia.auth.CurrentCustomer;
import com.davidepinna.helvetia.common.ApiException;
import com.davidepinna.helvetia.common.Currency;
import com.davidepinna.helvetia.transfer.TransferResponse;
import com.davidepinna.helvetia.transfer.TransferResult;
import com.davidepinna.helvetia.transfer.TransferService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.net.URI;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "FX")
public class FxController {

    private final ExchangeRateRepository exchangeRateRepository;
    private final TransferService transferService;
    private final AuditLogRepository auditLogRepository;
    private final CurrentCustomer currentCustomer;

    public FxController(ExchangeRateRepository exchangeRateRepository,
                        TransferService transferService,
                        AuditLogRepository auditLogRepository,
                        CurrentCustomer currentCustomer) {
        this.exchangeRateRepository = exchangeRateRepository;
        this.transferService = transferService;
        this.auditLogRepository = auditLogRepository;
        this.currentCustomer = currentCustomer;
    }

    @GetMapping("/api/fx/rates")
    public List<ExchangeRateResponse> rates() {
        return exchangeRateRepository.findAll().stream()
                .map(ExchangeRateResponse::from)
                .toList();
    }

    @PostMapping("/api/fx/conversions")
    public ResponseEntity<TransferResponse> convert(
            @Valid @RequestBody FxConversionRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        TransferResult result = transferService.convert(request, idempotencyKey);
        TransferResponse body = result.transfer();
        if (result.replayed()) {
            return ResponseEntity.ok()
                    .header("Idempotency-Replayed", "true")
                    .body(body);
        }
        return ResponseEntity.status(HttpStatus.CREATED)
                .location(URI.create("/api/transfers/" + body.reference()))
                .body(body);
    }

    @PutMapping("/api/admin/fx/rates/{base}/{quote}")
    @Transactional
    public ExchangeRateResponse updateRate(
            @PathVariable Currency base,
            @PathVariable Currency quote,
            @Valid @RequestBody UpdateRateRequest request) {
        ExchangeRate exchangeRate = exchangeRateRepository
                .findByBaseCurrencyAndQuoteCurrency(base, quote)
                .orElseThrow(() -> ApiException.notFound("FX_RATE_NOT_FOUND",
                        "No exchange rate for " + base + " to " + quote));
        exchangeRate.updateRate(request.rate());
        auditLogRepository.save(new AuditLog(currentCustomer.id(),
                "FX_RATE_UPDATED", base + "/" + quote,
                "Rate set to " + request.rate() + " by admin " + currentCustomer.id()));
        return ExchangeRateResponse.from(exchangeRate);
    }

    public record UpdateRateRequest(
            @NotNull @DecimalMin("0.00000001") BigDecimal rate) {
    }
}