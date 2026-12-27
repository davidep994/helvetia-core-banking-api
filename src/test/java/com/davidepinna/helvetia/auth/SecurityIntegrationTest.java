package com.davidepinna.helvetia.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.davidepinna.helvetia.TestcontainersConfiguration;
import com.davidepinna.helvetia.account.Account;
import com.davidepinna.helvetia.account.AccountRepository;
import com.davidepinna.helvetia.account.AccountType;
import com.davidepinna.helvetia.account.IbanGenerator;
import com.davidepinna.helvetia.common.Currency;
import com.davidepinna.helvetia.customer.Customer;
import com.davidepinna.helvetia.customer.CustomerRepository;
import org.springframework.context.annotation.Import;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.security.crypto.password.PasswordEncoder;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class SecurityIntegrationTest {

    @LocalServerPort
    private int port;

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private final HttpClient http = HttpClient.newHttpClient();
    private final JsonMapper mapper = JsonMapper.builder().build();

    private String email;
    private String password;
    private Account ownAccount;
    private Account otherAccount;

    @BeforeEach
    void setUp() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        email = "security-" + suffix + "@example.ch";
        password = "security-demo-2026";
        Customer customer = customerRepository.save(new Customer(
                "Security", "Test", email, passwordEncoder.encode(password)));
        Customer other = customerRepository.save(new Customer(
                "Other", "Person", "other-" + suffix + "@example.ch",
                passwordEncoder.encode("other-demo-2026")));
        ownAccount = accountRepository.save(new Account(
                customer, IbanGenerator.generate(), Currency.CHF, AccountType.CURRENT));
        otherAccount = accountRepository.save(new Account(
                other, IbanGenerator.generate(), Currency.CHF, AccountType.CURRENT));
    }

    @Test
    void unauthenticatedRequestIsRejected() throws Exception {
        HttpResponse<String> response = get("/api/accounts/" + ownAccount.getIban(), null);
        assertThat(response.statusCode()).isEqualTo(401);
        assertThat(response.body()).contains("UNAUTHORIZED");
    }

    @Test
    void wrongPasswordIsRejected() throws Exception {
        HttpResponse<String> response = post("/api/auth/login",
                "{\"email\":\"" + email + "\",\"password\":\"wrong-password\"}", null);
        assertThat(response.statusCode()).isEqualTo(401);
        assertThat(response.body()).contains("INVALID_CREDENTIALS");
    }

    @Test
    void customerCanAccessOwnAccountButNotOthers() throws Exception {
        String token = login();

        HttpResponse<String> own = get("/api/accounts/" + ownAccount.getIban(), token);
        assertThat(own.statusCode()).isEqualTo(200);
        assertThat(own.body()).contains(ownAccount.getIban());

        HttpResponse<String> other = get("/api/accounts/" + otherAccount.getIban(), token);
        assertThat(other.statusCode()).isEqualTo(403);
        assertThat(other.body()).contains("FORBIDDEN");
    }

    @Test
    void customerCannotDeposit() throws Exception {
        String token = login();
        HttpResponse<String> response = post("/api/deposits",
                "{\"iban\":\"" + ownAccount.getIban() + "\",\"amount\":100.00}",
                token, "Idempotency-Key", "security-deposit-" + UUID.randomUUID());
        assertThat(response.statusCode()).isEqualTo(403);
    }

    private String login() throws Exception {
        HttpResponse<String> response = post("/api/auth/login",
                "{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}", null);
        assertThat(response.statusCode()).isEqualTo(200);
        JsonNode json = mapper.readTree(response.body());
        return json.get("accessToken").asText();
    }

    private HttpResponse<String> get(String path, String token) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + path))
                .GET();
        if (token != null) {
            builder.header("Authorization", "Bearer " + token);
        }
        return http.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> post(String path, String json, String token,
                                      String... extraHeaders) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json));
        if (token != null) {
            builder.header("Authorization", "Bearer " + token);
        }
        for (int i = 0; i + 1 < extraHeaders.length; i += 2) {
            builder.header(extraHeaders[i], extraHeaders[i + 1]);
        }
        return http.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }
}