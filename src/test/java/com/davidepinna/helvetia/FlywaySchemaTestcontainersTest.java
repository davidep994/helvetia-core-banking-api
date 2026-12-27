package com.davidepinna.helvetia;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class FlywaySchemaTestcontainersTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void flywayMigrationsCreateSchemaAndSeedExchangeRates() {
        Integer exchangeRates = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exchange_rates",
                Integer.class);

        Integer ledgerTriggers = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM pg_trigger
                WHERE tgname = 'trg_ledger_entries_immutable'
                  AND NOT tgisinternal
                """,
                Integer.class);

        assertThat(exchangeRates).isEqualTo(2);
        assertThat(ledgerTriggers).isEqualTo(1);
    }
}