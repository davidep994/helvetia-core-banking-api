package com.davidepinna.helvetia.standingorder;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Standing orders")
public class StandingOrderController {

    private final StandingOrderService standingOrderService;

    public StandingOrderController(StandingOrderService standingOrderService) {
        this.standingOrderService = standingOrderService;
    }

    @PostMapping("/api/standing-orders")
    public ResponseEntity<StandingOrderResponse> create(
            @Valid @RequestBody CreateStandingOrderRequest request) {
        StandingOrderResponse created = standingOrderService.create(request);
        return ResponseEntity
                .created(URI.create("/api/standing-orders/" + created.id()))
                .body(created);
    }

    @GetMapping("/api/standing-orders")
    public List<StandingOrderResponse> listMine() {
        return standingOrderService.listMine();
    }

    @DeleteMapping("/api/standing-orders/{id}")
    public StandingOrderResponse cancel(@PathVariable Long id) {
        return standingOrderService.cancel(id);
    }

    @PostMapping("/api/admin/standing-orders/run-due")
    public StandingOrderService.ExecutionSummary runDue() {
        return standingOrderService.executeDue();
    }
}