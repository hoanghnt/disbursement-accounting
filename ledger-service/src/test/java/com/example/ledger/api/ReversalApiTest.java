package com.example.ledger.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_EACH_TEST_METHOD)
class ReversalApiTest {

    private static final String TODAY = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);
    private static final String ORIGINAL_ID = "JE-" + TODAY + "-001";
    private static final String REVERSAL_ID = "JE-" + TODAY + "-002";

    @Autowired
    private MockMvc mockMvc;

    @BeforeEach
    void postOriginalEntry() throws Exception {
        mockMvc.perform(post("/api/v1/postings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "idempotencyKey": "DR-2026-0001",
                                  "transactionType": "DISBURSEMENT",
                                  "valueDate": "%s",
                                  "currency": "VND",
                                  "amount": "100000000",
                                  "customerAccountNo": "4211-0001",
                                  "reference": { "contractNo": "KU-2026-0007" },
                                  "createdBy": "checker01"
                                }
                                """.formatted(LocalDate.now())))
                .andExpect(status().isCreated());
    }

    @Test
    @DisplayName("LR-01 — the reversal entry has flipped lines and points back at the original")
    void LR_01_reversalFlipsLinesAndPointsToOriginal() throws Exception {
        mockMvc.perform(reversal("REV-DR-2026-0001"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.journalEntryId").value(REVERSAL_ID))
                .andExpect(jsonPath("$.transactionType").value("DISBURSEMENT_REVERSAL"))
                .andExpect(jsonPath("$.reversalOf").value(ORIGINAL_ID))
                .andExpect(jsonPath("$.lines[0].side").value("CREDIT"))
                .andExpect(jsonPath("$.lines[0].accountNo").value("2111-0001"))
                .andExpect(jsonPath("$.lines[1].side").value("DEBIT"))
                .andExpect(jsonPath("$.lines[1].accountNo").value("4211-0001"))
                .andExpect(jsonPath("$.totalDebit").value("100000000"))
                .andExpect(jsonPath("$.totalCredit").value("100000000"));
    }

    @Test
    @DisplayName("LR-02 — the original keeps its lines and only gains a reversedBy tag (BR-12)")
    void LR_02_originalEntryKeepsItsLines() throws Exception {
        mockMvc.perform(reversal("REV-DR-2026-0001")).andExpect(status().isCreated());

        mockMvc.perform(get("/api/v1/journal-entries/{id}", ORIGINAL_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lines.length()").value(2))
                .andExpect(jsonPath("$.lines[0].side").value("DEBIT"))
                .andExpect(jsonPath("$.lines[0].accountNo").value("2111-0001"))
                .andExpect(jsonPath("$.lines[1].side").value("CREDIT"))
                .andExpect(jsonPath("$.lines[1].accountNo").value("4211-0001"))
                // Append-only ledger: a record never changes state after it is written.
                .andExpect(jsonPath("$.status").value("POSTED"))
                .andExpect(jsonPath("$.reversedBy").value(REVERSAL_ID));
    }

    @Test
    @DisplayName("LR-03 — a second reversal returns 409 ENTRY_ALREADY_REVERSED (BR-13)")
    void LR_03_secondReversalIsRejected() throws Exception {
        mockMvc.perform(reversal("REV-DR-2026-0001")).andExpect(status().isCreated());

        mockMvc.perform(reversal("REV-DR-2026-0001-LAN-HAI"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ENTRY_ALREADY_REVERSED"));
    }

    @Test
    @DisplayName("LR-04 — reversing again with the same key returns 200 and writes no third entry (BR-11)")
    void LR_04_sameIdempotencyKeyReturnsExistingReversal() throws Exception {
        mockMvc.perform(reversal("REV-DR-2026-0001")).andExpect(status().isCreated());

        mockMvc.perform(reversal("REV-DR-2026-0001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.journalEntryId").value(REVERSAL_ID));

        mockMvc.perform(get("/api/v1/journal-entries"))
                .andExpect(jsonPath("$.totalElements").value(2));
    }

    @Test
    @DisplayName("LR-05 — after the reversal both balances return to 0 and the books still balance")
    void LR_05_balancesReturnToZero() throws Exception {
        mockMvc.perform(reversal("REV-DR-2026-0001")).andExpect(status().isCreated());

        mockMvc.perform(get("/api/v1/accounts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].accountNo").value("2111-0001"))
                .andExpect(jsonPath("$[0].balance").value("0"))
                .andExpect(jsonPath("$[1].accountNo").value("4211-0001"))
                .andExpect(jsonPath("$[1].balance").value("0"));

        mockMvc.perform(get("/api/v1/reports/trial-balance"))
                .andExpect(jsonPath("$.balanced").value(true));
    }

    @Test
    @DisplayName("LR-06 — reversing a non-existent entry returns 404 ENTRY_NOT_FOUND")
    void LR_06_reversingUnknownEntryReturnsNotFound() throws Exception {
        mockMvc.perform(post("/api/v1/journal-entries/{id}/reversal", "JE-20260101-999")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reversalBody("REV-KHONG-CO")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ENTRY_NOT_FOUND"));
    }

    @Test
    @DisplayName("The reversal reason is kept in the ledger for the audit trail")
    void reversalKeepsReasonInReference() throws Exception {
        mockMvc.perform(reversal("REV-DR-2026-0001"))
                .andExpect(jsonPath("$.reference.reason")
                        .value("Disbursement cancelled at the customer request"));
    }

    private org.springframework.test.web.servlet.RequestBuilder reversal(String idempotencyKey) {
        return post("/api/v1/journal-entries/{id}/reversal", ORIGINAL_ID)
                .contentType(MediaType.APPLICATION_JSON)
                .content(reversalBody(idempotencyKey));
    }

    private static String reversalBody(String idempotencyKey) {
        return """
                {
                  "idempotencyKey": "%s",
                  "reason": "Disbursement cancelled at the customer request",
                  "createdBy": "checker01"
                }
                """.formatted(idempotencyKey);
    }
}
