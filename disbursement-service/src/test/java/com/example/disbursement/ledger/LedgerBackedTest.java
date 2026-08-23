package com.example.disbursement.ledger;

import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.github.tomakehurst.wiremock.WireMockServer;
import java.time.LocalDate;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.RequestBuilder;

/**
 * Base class for tests that talk to a WireMock-stubbed ledger.
 *
 * <p>Read timeout is cut to 500ms so the timeout scenario runs in half a second instead of three:
 * the behaviour under test is "what happens on timeout", not "how long until timeout".
 *
 * <p>Each test gets a fresh context because the request store and the contract disbursed flags live
 * in memory.
 */
@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_EACH_TEST_METHOD)
public abstract class LedgerBackedTest {

    protected static final String MAKER = "maker01";
    protected static final String CHECKER = "checker01";
    protected static final String CONTRACT_NO = "KU-2026-0007";
    protected static final String CUSTOMER_ACCOUNT = "4211-0001";

    protected static WireMockServer ledger;

    @Autowired
    protected MockMvc mockMvc;

    @BeforeAll
    static void startLedger() {
        ledger = new WireMockServer(options().dynamicPort());
        ledger.start();
    }

    @AfterAll
    static void stopLedger() {
        ledger.stop();
    }

    @BeforeEach
    void resetLedger() {
        ledger.resetAll();
        LedgerStubs.accountIsActive(ledger, CUSTOMER_ACCOUNT);
    }

    @DynamicPropertySource
    static void ledgerProperties(DynamicPropertyRegistry registry) {
        registry.add("ledger.base-url", () -> ledger.baseUrl());
        registry.add("ledger.connect-timeout", () -> "500ms");
        registry.add("ledger.read-timeout", () -> "500ms");
    }

    /** Creates a PENDING request and returns its id. */
    protected String createPendingDisbursement() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/disbursements")
                        .header("X-User-Id", MAKER)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "contractNo": "%s",
                                  "amount": "100000000",
                                  "customerAccountNo": "%s",
                                  "valueDate": "%s",
                                  "note": "Disbursement for contract %s"
                                }
                                """.formatted(CONTRACT_NO, CUSTOMER_ACCOUNT, LocalDate.now(), CONTRACT_NO)))
                .andReturn();

        return com.jayway.jsonpath.JsonPath.read(
                result.getResponse().getContentAsString(), "$.disbursementId");
    }

    protected RequestBuilder approve(String disbursementId, String userId) {
        return post("/api/v1/disbursements/{id}/approve", disbursementId)
                .header("X-User-Id", userId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"comment\":\"Documents checked\"}");
    }

    protected RequestBuilder retry(String disbursementId, String userId) {
        return post("/api/v1/disbursements/{id}/retry", disbursementId)
                .header("X-User-Id", userId);
    }

    protected RequestBuilder reject(String disbursementId, String userId) {
        return post("/api/v1/disbursements/{id}/reject", disbursementId)
                .header("X-User-Id", userId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"reason\":\"Wrong beneficiary account\"}");
    }

    protected RequestBuilder reverse(String disbursementId, String userId) {
        return post("/api/v1/disbursements/{id}/reverse", disbursementId)
                .header("X-User-Id", userId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"reason\":\"Customer requested cancellation\"}");
    }
}
