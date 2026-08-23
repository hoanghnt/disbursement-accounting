package com.example.disbursement.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestClient;

/**
 * IT-01 to IT-08 — both services running for real, driven from outside over HTTP.
 *
 * <p>ledger-service runs as its own process from its jar; disbursement-service runs on a random
 * port. Nothing is shared between them: they know each other only through JSON, exactly as in a
 * real deployment. That is why this suite catches what WireMock cannot — WireMock only ever returns
 * what was written into the stub.
 *
 * <p>The tests run in order and <b>carry state forward</b>, because test doc 04 §8 describes them
 * as one scenario chain ("After IT-01...").
 *
 * <p>Requires the ledger jar to be built first. See the "Chạy test" section of the README.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class TwoServiceIT {

    private static final int LEDGER_PORT = 18082;
    private static final String LEDGER_URL = "http://localhost:" + LEDGER_PORT;
    private static final String MAKER = "maker01";
    private static final String CHECKER = "checker01";

    private static Process ledgerProcess;

    @Value("${local.server.port}")
    private int disbursementPort;

    private RestClient disbursement;
    private RestClient ledger;

    private static String firstDisbursementId;
    private static String firstJournalEntryId;

    @DynamicPropertySource
    static void ledgerLocation(DynamicPropertyRegistry registry) {
        registry.add("ledger.base-url", () -> LEDGER_URL);
    }

    @BeforeAll
    static void startLedgerService() throws Exception {
        Path jar = Path.of("..", "ledger-service", "target", "ledger-service-1.0.0.jar")
                .toAbsolutePath().normalize();

        if (!Files.exists(jar)) {
            throw new IllegalStateException("""
                    ledger-service jar not found at %s.
                    Build it before running the integration tests:
                        mvn -f ../ledger-service/pom.xml package -DskipTests
                    """.formatted(jar));
        }

        Path log = Path.of("target", "ledger-service-it.log").toAbsolutePath();
        ledgerProcess = new ProcessBuilder(
                Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "-jar", jar.toString(), "--server.port=" + LEDGER_PORT)
                .redirectErrorStream(true)
                .redirectOutput(log.toFile())
                .start();

        awaitLedgerReady(log);
    }

    @AfterAll
    static void stopLedgerService() {
        if (ledgerProcess != null) {
            ledgerProcess.destroy();
        }
    }

    @BeforeAll
    void createClients() {
        // Runs after Spring has assigned the port, thanks to TestInstance.Lifecycle.PER_CLASS.
        disbursement = RestClient.create("http://localhost:" + disbursementPort);
        ledger = RestClient.create(LEDGER_URL);
    }

    @Test
    @Order(1)
    @DisplayName("IT-01 — create, approve, and a balanced two-line entry appears in the ledger")
    void IT_01_postedEntryAppearsInLedger() {
        firstDisbursementId = createDisbursement("KU-2026-0007", "100000000", "4211-0001");

        Response approved = post(disbursement,
                "/api/v1/disbursements/" + firstDisbursementId + "/approve", CHECKER,
                "{\"comment\":\"Documents checked\"}");

        assertThat(approved.status()).isEqualTo(200);
        assertThat(approved.<String>read("$.status")).isEqualTo("POSTED");

        firstJournalEntryId = approved.read("$.journalEntryId");
        assertThat(firstJournalEntryId).startsWith("JE-");

        Response entry = get(ledger, "/api/v1/journal-entries/" + firstJournalEntryId);
        assertThat(entry.status()).isEqualTo(200);
        assertThat(entry.<java.util.List<?>>read("$.lines")).hasSize(2);
        assertThat(entry.<String>read("$.totalDebit"))
                .isEqualTo(entry.<String>read("$.totalCredit"));
        assertThat(entry.<String>read("$.reference.disbursementId")).isEqualTo(firstDisbursementId);
    }

    @Test
    @Order(2)
    @DisplayName("IT-02 — both account balances are positive, neither goes negative (BR-14)")
    void IT_02_bothBalancesArePositive() {
        assertThat(balanceOf("2111-0001")).isEqualTo("100000000");
        assertThat(balanceOf("4211-0001")).isEqualTo("100000000");
    }

    @Test
    @Order(3)
    @DisplayName("IT-03 — the trial balance still balances after posting")
    void IT_03_trialBalanceIsBalanced() {
        Response report = get(ledger, "/api/v1/reports/trial-balance");

        assertThat(report.<Boolean>read("$.balanced")).isTrue();
        assertThat(report.<String>read("$.grandTotalDebit"))
                .isEqualTo(report.<String>read("$.grandTotalCredit"));
    }

    @Test
    @Order(4)
    @DisplayName("IT-04 — re-posting with the same key returns 200 and the ledger does not grow")
    void IT_04_repeatedPostingCreatesNoDuplicate() {
        long before = entryCount();

        // Re-approving a POSTED request is refused by the state machine (DA-03), so the duplicate
        // guard is proven where it actually lives: the ledger posting API, called with the same
        // idempotencyKey disbursement used — the request id.
        Response reapprove = post(disbursement,
                "/api/v1/disbursements/" + firstDisbursementId + "/approve", CHECKER, "{}");
        assertThat(reapprove.status()).isEqualTo(409);
        assertThat(reapprove.<String>read("$.code")).isEqualTo("INVALID_STATE_TRANSITION");

        Response repost = post(ledger, "/api/v1/postings", null, """
                {
                  "idempotencyKey": "%s",
                  "transactionType": "DISBURSEMENT",
                  "valueDate": "%s",
                  "currency": "VND",
                  "amount": "100000000",
                  "customerAccountNo": "4211-0001",
                  "createdBy": "checker01"
                }
                """.formatted(firstDisbursementId, LocalDate.now()));

        assertThat(repost.status()).isEqualTo(200);
        assertThat(repost.<String>read("$.journalEntryId")).isEqualTo(firstJournalEntryId);
        assertThat(entryCount()).isEqualTo(before);
    }

    @Test
    @Order(5)
    @DisplayName("IT-05 — reversing a POSTED request writes a reversal entry and yields REVERSED")
    void IT_05_reversalIsWritten() {
        Response reversed = post(disbursement,
                "/api/v1/disbursements/" + firstDisbursementId + "/reverse", CHECKER,
                "{\"reason\":\"Customer requested cancellation\"}");

        assertThat(reversed.status()).isEqualTo(200);
        assertThat(reversed.<String>read("$.status")).isEqualTo("REVERSED");

        Response original = get(ledger, "/api/v1/journal-entries/" + firstJournalEntryId);
        assertThat(original.<String>read("$.reversedBy")).isNotNull();
        // The original is untouched: still two lines, still status POSTED (BR-12).
        assertThat(original.<java.util.List<?>>read("$.lines")).hasSize(2);
        assertThat(original.<String>read("$.status")).isEqualTo("POSTED");
    }

    @Test
    @Order(6)
    @DisplayName("IT-06 — after the reversal both balances return to 0 and the books still balance")
    void IT_06_balancesReturnToZero() {
        assertThat(balanceOf("2111-0001")).isEqualTo("0");
        assertThat(balanceOf("4211-0001")).isEqualTo("0");

        assertThat(get(ledger, "/api/v1/reports/trial-balance").<Boolean>read("$.balanced")).isTrue();
    }

    @Test
    @Order(7)
    @DisplayName("IT-07 — the contract reopens after the reversal and accepts a new request")
    void IT_07_contractIsReopened() {
        String secondId = createDisbursement("KU-2026-0007", "50000000", "4211-0001");

        assertThat(secondId).isNotEqualTo(firstDisbursementId);
        assertThat(get(disbursement, "/api/v1/disbursements/" + secondId).<String>read("$.status"))
                .isEqualTo("PENDING");
    }

    @Test
    @Order(8)
    @DisplayName("IT-08 — the full demo script runs end to end and the books still balance")
    void IT_08_fullDemoScenarioKeepsLedgerBalanced() {
        // KU-2026-0008 is still untouched, so all eight steps of contract doc 03 §4 can run.
        String id = createDisbursement("KU-2026-0008", "200000000", "4211-0002");

        // Step 2 — the creator approving their own request is blocked.
        Response selfApproval =
                post(disbursement, "/api/v1/disbursements/" + id + "/approve", MAKER, "{}");
        assertThat(selfApproval.status()).isEqualTo(403);
        assertThat(selfApproval.<String>read("$.code")).isEqualTo("SELF_APPROVAL_NOT_ALLOWED");

        // Step 3 — inspect the preview entry, then approve.
        Response detail = get(disbursement, "/api/v1/disbursements/" + id);
        assertThat(detail.<java.util.List<?>>read("$.preview.lines")).hasSize(2);
        assertThat(detail.<String>read("$.preview.totalDebit"))
                .isEqualTo(detail.<String>read("$.preview.totalCredit"));

        Response approved =
                post(disbursement, "/api/v1/disbursements/" + id + "/approve", CHECKER, "{}");
        assertThat(approved.<String>read("$.status")).isEqualTo("POSTED");
        String journalEntryId = approved.read("$.journalEntryId");

        // Steps 4 and 5 — ledger and balances, both accounts positive.
        assertThat(balanceOf("2111-0001")).isEqualTo("200000000");
        assertThat(balanceOf("4211-0002")).isEqualTo("200000000");

        // Step 6 — duplicate guard: post again with the same key, the ledger grows by nothing.
        long before = entryCount();
        Response repost = post(ledger, "/api/v1/postings", null, """
                {
                  "idempotencyKey": "%s",
                  "transactionType": "DISBURSEMENT",
                  "valueDate": "%s",
                  "currency": "VND",
                  "amount": "200000000",
                  "customerAccountNo": "4211-0002",
                  "createdBy": "checker01"
                }
                """.formatted(id, LocalDate.now()));
        assertThat(repost.status()).isEqualTo(200);
        assertThat(repost.<String>read("$.journalEntryId")).isEqualTo(journalEntryId);
        assertThat(entryCount()).isEqualTo(before);

        // Step 7 — reverse the request, balances return to zero.
        post(disbursement, "/api/v1/disbursements/" + id + "/reverse", CHECKER,
                "{\"reason\":\"Customer requested cancellation\"}");
        assertThat(balanceOf("2111-0001")).isEqualTo("0");
        assertThat(balanceOf("4211-0002")).isEqualTo("0");

        // Step 8 — an unapproved contract cannot be disbursed.
        Response draft = post(disbursement, "/api/v1/disbursements", MAKER, """
                {"contractNo":"KU-2026-0009","amount":"50000000",
                 "customerAccountNo":"4211-0003","valueDate":"%s"}
                """.formatted(LocalDate.now()));
        assertThat(draft.status()).isEqualTo(409);
        assertThat(draft.<String>read("$.code")).isEqualTo("CONTRACT_NOT_APPROVED");

        // Final assertion: however many steps were taken, the books must still balance.
        Response report = get(ledger, "/api/v1/reports/trial-balance");
        assertThat(report.<Boolean>read("$.balanced")).isTrue();
        assertThat(report.<String>read("$.grandTotalDebit"))
                .isEqualTo(report.<String>read("$.grandTotalCredit"));
    }

    // ---------- helpers ----------

    private String createDisbursement(String contractNo, String amount, String accountNo) {
        Response created = post(disbursement, "/api/v1/disbursements", MAKER, """
                {
                  "contractNo": "%s",
                  "amount": "%s",
                  "customerAccountNo": "%s",
                  "valueDate": "%s",
                  "note": "Disbursement for contract %s"
                }
                """.formatted(contractNo, amount, accountNo, LocalDate.now(), contractNo));

        assertThat(created.status()).isEqualTo(201);
        return created.read("$.disbursementId");
    }

    private String balanceOf(String accountNo) {
        return get(ledger, "/api/v1/accounts/" + accountNo).read("$.balance");
    }

    private long entryCount() {
        Integer total = get(ledger, "/api/v1/journal-entries").read("$.totalElements");
        return total;
    }

    private Response get(RestClient client, String path) {
        return client.get().uri(path).exchange((request, response) -> toResponse(response), false);
    }

    private Response post(RestClient client, String path, String userId, String body) {
        RestClient.RequestBodySpec spec = client.post().uri(path)
                .contentType(MediaType.APPLICATION_JSON);
        if (userId != null) {
            spec = spec.header("X-User-Id", userId);
        }
        return spec.body(body).exchange((request, response) -> toResponse(response), false);
    }

    private static Response toResponse(org.springframework.http.client.ClientHttpResponse response)
            throws IOException {
        try (InputStream in = response.getBody()) {
            return new Response(response.getStatusCode().value(),
                    new String(in.readAllBytes(), StandardCharsets.UTF_8));
        }
    }

    /** Raw HTTP result, so an error body can be read without the client throwing. */
    private record Response(int status, String body) {

        <T> T read(String jsonPath) {
            return JsonPath.read(body, jsonPath);
        }
    }

    private static void awaitLedgerReady(Path log) throws Exception {
        RestClient probe = RestClient.create();
        Instant deadline = Instant.now().plus(Duration.ofSeconds(60));

        while (Instant.now().isBefore(deadline)) {
            if (!ledgerProcess.isAlive()) {
                throw new IllegalStateException(
                        "ledger-service exited right after startup, see the log at " + log);
            }
            try {
                int status = probe.get().uri(URI.create(LEDGER_URL + "/api/v1/accounts"))
                        .exchange((request, response) -> response.getStatusCode().value(), false);
                if (status == 200) {
                    return;
                }
            } catch (RuntimeException ignored) {
                // Port not open yet, retry.
            }
            Thread.sleep(200);
        }
        throw new IllegalStateException("ledger-service was not ready after 60 seconds, see the log at " + log);
    }
}
