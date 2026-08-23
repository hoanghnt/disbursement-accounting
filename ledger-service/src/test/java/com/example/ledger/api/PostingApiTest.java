package com.example.ledger.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Posting and the duplicate guard, over HTTP.
 *
 * <p>Each test gets a fresh context because the ledger and the entry-id counter live in memory:
 * without that reset, test execution order would decide the results, and such tests cannot be trusted.
 */
@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_EACH_TEST_METHOD)
class PostingApiTest {

    private static final String TODAY = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("LP-01 — the first posting returns 201 and generates id JE-yyyyMMdd-001")
    void LP_01_firstPostingReturnsCreated() throws Exception {
        mockMvc.perform(post("/api/v1/postings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(postingBody("DR-2026-0001", "100000000", "4211-0001")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.journalEntryId").value("JE-" + TODAY + "-001"))
                .andExpect(jsonPath("$.status").value("POSTED"))
                .andExpect(jsonPath("$.lines.length()").value(2))
                .andExpect(jsonPath("$.lines[0].side").value("DEBIT"))
                .andExpect(jsonPath("$.lines[0].accountNo").value("2111-0001"))
                .andExpect(jsonPath("$.lines[0].accountName").value("Customer loans"))
                .andExpect(jsonPath("$.lines[1].side").value("CREDIT"))
                .andExpect(jsonPath("$.lines[1].accountNo").value("4211-0001"))
                .andExpect(jsonPath("$.totalDebit").value("100000000"))
                .andExpect(jsonPath("$.totalCredit").value("100000000"));
    }

    @Test
    @DisplayName("LP-02 — calling again with the same key returns 200 and the existing entry (BR-11)")
    void LP_02_repeatedKeyReturnsExistingEntry() throws Exception {
        MvcResult first = mockMvc.perform(post("/api/v1/postings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(postingBody("DR-2026-0001", "100000000", "4211-0001")))
                .andExpect(status().isCreated())
                .andReturn();
        String firstId = idOf(first);

        mockMvc.perform(post("/api/v1/postings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(postingBody("DR-2026-0001", "100000000", "4211-0001")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.journalEntryId").value(firstId));
    }

    @Test
    @DisplayName("LP-03 — calling again with the same key adds no entry to the ledger (BR-11)")
    void LP_03_repeatedKeyDoesNotAddEntry() throws Exception {
        for (int i = 0; i < 2; i++) {
            mockMvc.perform(post("/api/v1/postings")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(postingBody("DR-2026-0001", "100000000", "4211-0001")));
        }

        mockMvc.perform(get("/api/v1/journal-entries"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    @DisplayName("LP-05 — preview returns all lines, carries no id and writes nothing")
    void LP_05_previewDoesNotWriteToLedger() throws Exception {
        mockMvc.perform(post("/api/v1/postings/preview")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(previewBody("100000000", "4211-0001")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.journalEntryId").doesNotExist())
                .andExpect(jsonPath("$.postedAt").doesNotExist())
                .andExpect(jsonPath("$.status").value("PREVIEW"))
                .andExpect(jsonPath("$.lines.length()").value(2))
                .andExpect(jsonPath("$.totalDebit").value("100000000"))
                .andExpect(jsonPath("$.totalCredit").value("100000000"));

        mockMvc.perform(get("/api/v1/journal-entries"))
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    @DisplayName("LP-06 — three postings on the same day run ids 001, 002, 003")
    void LP_06_sequenceRunsWithinTheSameDay() throws Exception {
        String[] keys = {"DR-2026-0001", "DR-2026-0002", "DR-2026-0003"};
        String[] expected = {"JE-" + TODAY + "-001", "JE-" + TODAY + "-002", "JE-" + TODAY + "-003"};

        for (int i = 0; i < keys.length; i++) {
            mockMvc.perform(post("/api/v1/postings")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(postingBody(keys[i], "10000000", "4211-0001")))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.journalEntryId").value(expected[i]));
        }
    }

    @Test
    @DisplayName("A zero amount returns 400 INVALID_AMOUNT with the field name")
    void zeroAmountReturnsInvalidAmount() throws Exception {
        mockMvc.perform(post("/api/v1/postings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(postingBody("DR-2026-0001", "0", "4211-0001")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_AMOUNT"))
                .andExpect(jsonPath("$.field").value("amount"))
                .andExpect(jsonPath("$.traceId").isNotEmpty());
    }

    @Test
    @DisplayName("A missing receiving account returns 404 ACCOUNT_NOT_FOUND (BR-06)")
    void unknownAccountReturnsNotFound() throws Exception {
        mockMvc.perform(post("/api/v1/postings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(postingBody("DR-2026-0001", "100000000", "9999-9999")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ACCOUNT_NOT_FOUND"));
    }

    @Test
    @DisplayName("A transaction type with no rules returns 404 RULE_NOT_FOUND")
    void missingRuleReturnsNotFound() throws Exception {
        String body = """
                {
                  "idempotencyKey": "DR-2026-0001",
                  "transactionType": "DISBURSEMENT_REVERSAL",
                  "valueDate": "%s",
                  "currency": "VND",
                  "amount": "100000000",
                  "customerAccountNo": "4211-0001",
                  "createdBy": "checker01"
                }
                """.formatted(LocalDate.now());

        mockMvc.perform(post("/api/v1/postings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RULE_NOT_FOUND"));
    }

    @Test
    @DisplayName("A missing idempotency key returns 400 naming the missing field")
    void missingIdempotencyKeyIsRejected() throws Exception {
        String body = """
                {
                  "transactionType": "DISBURSEMENT",
                  "valueDate": "%s",
                  "currency": "VND",
                  "amount": "100000000",
                  "customerAccountNo": "4211-0001",
                  "createdBy": "checker01"
                }
                """.formatted(LocalDate.now());

        mockMvc.perform(post("/api/v1/postings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.field").value("idempotencyKey"));
    }

    @Test
    @DisplayName("A currency other than VND is rejected at the api layer")
    void nonVndCurrencyIsRejected() throws Exception {
        String body = postingBody("DR-2026-0001", "100000000", "4211-0001")
                .replace("\"VND\"", "\"USD\"");

        mockMvc.perform(post("/api/v1/postings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_AMOUNT"))
                .andExpect(jsonPath("$.field").value("currency"));
    }

    private static String idOf(MvcResult result) throws Exception {
        return com.jayway.jsonpath.JsonPath.read(result.getResponse().getContentAsString(),
                "$.journalEntryId");
    }

    private static String postingBody(String key, String amount, String customerAccountNo) {
        return """
                {
                  "idempotencyKey": "%s",
                  "transactionType": "DISBURSEMENT",
                  "valueDate": "%s",
                  "currency": "VND",
                  "amount": "%s",
                  "customerAccountNo": "%s",
                  "reference": { "contractNo": "KU-2026-0007", "disbursementId": "%s" },
                  "createdBy": "checker01"
                }
                """.formatted(key, LocalDate.now(), amount, customerAccountNo, key);
    }

    private static String previewBody(String amount, String customerAccountNo) {
        return """
                {
                  "transactionType": "DISBURSEMENT",
                  "valueDate": "%s",
                  "currency": "VND",
                  "amount": "%s",
                  "customerAccountNo": "%s",
                  "reference": { "contractNo": "KU-2026-0007" },
                  "createdBy": "checker01"
                }
                """.formatted(LocalDate.now(), amount, customerAccountNo);
    }
}
