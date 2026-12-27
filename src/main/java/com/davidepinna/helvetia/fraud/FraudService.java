package com.davidepinna.helvetia.fraud;

import com.davidepinna.helvetia.account.Account;
import com.davidepinna.helvetia.common.ApiException;
import com.davidepinna.helvetia.transfer.TransferRepository;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class FraudService {

    private static final Logger log = LoggerFactory.getLogger(FraudService.class);

    private final TransferRepository transferRepository;
    private final FraudAuditService fraudAuditService;
    private final BigDecimal singleAmountThreshold;
    private final int velocityMaxTransfers;
    private final int velocityWindowMinutes;

    public FraudService(TransferRepository transferRepository,
                        FraudAuditService fraudAuditService,
                        @Value("${fraud.single-amount-threshold}") BigDecimal singleAmountThreshold,
                        @Value("${fraud.velocity-max-transfers}") int velocityMaxTransfers,
                        @Value("${fraud.velocity-window-minutes}") int velocityWindowMinutes) {
        this.transferRepository = transferRepository;
        this.fraudAuditService = fraudAuditService;
        this.singleAmountThreshold = singleAmountThreshold;
        this.velocityMaxTransfers = velocityMaxTransfers;
        this.velocityWindowMinutes = velocityWindowMinutes;
    }

    public void checkOutgoing(Account source, BigDecimal amount) {
        if (amount.compareTo(singleAmountThreshold) >= 0) {
            flag(source, "SINGLE_AMOUNT",
                    "Amount " + amount + " " + source.getCurrency()
                            + " reached the review threshold " + singleAmountThreshold);
            throw new ApiException(HttpStatus.FORBIDDEN, "FRAUD_REVIEW_REQUIRED",
                    "This amount requires manual review before it can be sent");
        }
        Instant windowStart = Instant.now().minus(Duration.ofMinutes(velocityWindowMinutes));
        long recent = transferRepository
                .countBySourceAccountIdAndCreatedAtAfter(source.getId(), windowStart);
        if (recent >= velocityMaxTransfers) {
            flag(source, "VELOCITY",
                    recent + " outgoing movements in the last "
                            + velocityWindowMinutes + " minutes");
            throw new ApiException(HttpStatus.FORBIDDEN, "FRAUD_VELOCITY_LIMIT",
                    "Too many outgoing movements in a short time; please wait and retry");
        }
    }

    private void flag(Account source, String rule, String details) {
        log.warn("Fraud rule {} triggered for account {}: {}",
                rule, source.getIban(), details);
        fraudAuditService.recordFlag(source.getCustomer().getId(),
                source.getIban(), rule, details);
    }
}