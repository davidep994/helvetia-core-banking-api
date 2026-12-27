package com.davidepinna.helvetia.common;

import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HomeController {

    @GetMapping("/")
    public Map<String, String> home() {
        return Map.of(
                "name", "Helvetia Core Banking API",
                "description", "Fictional Swiss core banking API: CHF/EUR accounts, "
                        + "atomic idempotent transfers, immutable double-entry ledger.",
                "documentation", "/swagger-ui/index.html",
                "health", "/actuator/health",
                "demoLogin", "anna.muster@example.ch / anna-demo-2026");
    }
}