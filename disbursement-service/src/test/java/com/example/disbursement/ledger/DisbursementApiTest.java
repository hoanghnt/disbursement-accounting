package com.example.disbursement.ledger;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.RequestBuilder;

/** DV-01 to DV-08 at the api layer: business error codes map to the HTTP status in the contract. */
class DisbursementApiTest extends LedgerBackedTest {

    @Test
    @DisplayName("DV-01 — creating a valid request returns 201 and status PENDING (UC-01)")
    void DV_01_createValidRequest() throws Exception {
        mockMvc.perform(create(CONTRACT_NO, "100000000", CUSTOMER_ACCOUNT, MAKER))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.disbursementId").value("DR-2026-0001"))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.customerName").value("Nguyễn Văn A"))
                .andExpect(jsonPath("$.amount").value("100000000"))
                .andExpect(jsonPath("$.createdBy").value(MAKER))
                .andExpect(jsonPath("$.createdAt").isNotEmpty())
                .andExpect(jsonPath("$.approvedBy").doesNotExist())
                .andExpect(jsonPath("$.journalEntryId").doesNotExist());
    }

    @Test
    @DisplayName("DV-02 — a missing contract returns 404 CONTRACT_NOT_FOUND (BR-01)")
    void DV_02_unknownContract() throws Exception {
        mockMvc.perform(create("KU-KHONG-CO", "100000000", CUSTOMER_ACCOUNT, MAKER))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("CONTRACT_NOT_FOUND"))
                .andExpect(jsonPath("$.field").value("contractNo"));
    }

    @Test
    @DisplayName("DV-03 — a DRAFT contract returns 409 CONTRACT_NOT_APPROVED (BR-02)")
    void DV_03_contractNotApproved() throws Exception {
        mockMvc.perform(create("KU-2026-0009", "50000000", "4211-0003", MAKER))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONTRACT_NOT_APPROVED"));
    }

    @Test
    @DisplayName("DV-05 — a zero amount returns 400 INVALID_AMOUNT (BR-04)")
    void DV_05_zeroAmount() throws Exception {
        mockMvc.perform(create(CONTRACT_NO, "0", CUSTOMER_ACCOUNT, MAKER))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_AMOUNT"))
                .andExpect(jsonPath("$.field").value("amount"));
    }

    @Test
    @DisplayName("DV-06 — 200m against a 150m limit returns 422 AMOUNT_EXCEEDS_LIMIT (BR-05)")
    void DV_06_amountExceedsLimit() throws Exception {
        mockMvc.perform(create(CONTRACT_NO, "200000000", CUSTOMER_ACCOUNT, MAKER))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("AMOUNT_EXCEEDS_LIMIT"));
    }

    @Test
    @DisplayName("DV-07 — a missing receiving account returns 404 ACCOUNT_NOT_FOUND (BR-06)")
    void DV_07_receivingAccountNotFound() throws Exception {
        LedgerStubs.accountNotFound(ledger, "9999-9999");

        mockMvc.perform(create(CONTRACT_NO, "100000000", "9999-9999", MAKER))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ACCOUNT_NOT_FOUND"))
                .andExpect(jsonPath("$.field").value("customerAccountNo"));
    }

    @Test
    @DisplayName("DV-08 — an amount exactly at the limit stays valid; the boundary is not rejected (BR-05)")
    void DV_08_amountEqualToLimit() throws Exception {
        mockMvc.perform(create(CONTRACT_NO, "150000000", CUSTOMER_ACCOUNT, MAKER))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"));
    }

    @Test
    @DisplayName("A missing X-User-Id header returns 400 MISSING_USER_ID, not 401")
    void missingUserHeaderIsRejected() throws Exception {
        mockMvc.perform(post("/api/v1/disbursements")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(CONTRACT_NO, "100000000", CUSTOMER_ACCOUNT)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MISSING_USER_ID"));
    }

    @Test
    @DisplayName("A dead ledger during creation returns 503 LEDGER_UNAVAILABLE and stores nothing")
    void ledgerDownDuringCreationReturnsServiceUnavailable() throws Exception {
        LedgerStubs.ledgerIsDownForAccountLookup(ledger);

        mockMvc.perform(create(CONTRACT_NO, "100000000", CUSTOMER_ACCOUNT, MAKER))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("LEDGER_UNAVAILABLE"));

        mockMvc.perform(get("/api/v1/disbursements"))
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    @DisplayName("PENDING request detail carries the preview entry fetched from the ledger (UC-02)")
    void detailShowsPreviewWhilePending() throws Exception {
        LedgerStubs.previewAvailable(ledger);
        String id = createPendingDisbursement();

        mockMvc.perform(get("/api/v1/disbursements/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.preview.lines.length()").value(2))
                .andExpect(jsonPath("$.preview.lines[0].side").value("DEBIT"))
                .andExpect(jsonPath("$.preview.lines[0].accountNo").value("2111-0001"))
                .andExpect(jsonPath("$.preview.totalDebit").value("100000000"))
                .andExpect(jsonPath("$.preview.totalCredit").value("100000000"));
    }

    @Test
    @DisplayName("A silent ledger costs only the preview; the detail screen still renders")
    void detailStillWorksWhenPreviewUnavailable() throws Exception {
        LedgerStubs.previewUnavailable(ledger);
        String id = createPendingDisbursement();

        mockMvc.perform(get("/api/v1/disbursements/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.amount").value("100000000"))
                .andExpect(jsonPath("$.preview").doesNotExist());
    }

    @Test
    @DisplayName("The request list filters by status and by contract")
    void listFiltersByStatusAndContract() throws Exception {
        LedgerStubs.previewAvailable(ledger);
        createPendingDisbursement();

        mockMvc.perform(get("/api/v1/disbursements").param("status", "PENDING"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].contractNo").value(CONTRACT_NO))
                // The list keeps the §2.3 schema exactly: no preview block.
                .andExpect(jsonPath("$.content[0].preview").doesNotExist());

        mockMvc.perform(get("/api/v1/disbursements").param("status", "POSTED"))
                .andExpect(jsonPath("$.totalElements").value(0));

        mockMvc.perform(get("/api/v1/disbursements").param("contractNo", "KU-2026-0008"))
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    @DisplayName("The seed contract list has all four records from contract doc 03 §2.10")
    void listsSeededContracts() throws Exception {
        mockMvc.perform(get("/api/v1/contracts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(4))
                .andExpect(jsonPath("$[0].contractNo").value("KU-2026-0007"))
                .andExpect(jsonPath("$[0].limitAmount").value("150000000"))
                .andExpect(jsonPath("$[2].status").value("DRAFT"))
                .andExpect(jsonPath("$[3].status").value("CLOSED"));
    }

    @Test
    @DisplayName("Looking up a non-existent request returns 404 DISBURSEMENT_NOT_FOUND")
    void unknownDisbursementReturnsNotFound() throws Exception {
        mockMvc.perform(get("/api/v1/disbursements/{id}", "DR-2026-9999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("DISBURSEMENT_NOT_FOUND"));
    }

    private RequestBuilder create(String contractNo, String amount, String accountNo, String userId) {
        return post("/api/v1/disbursements")
                .header("X-User-Id", userId)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body(contractNo, amount, accountNo));
    }

    private static String body(String contractNo, String amount, String accountNo) {
        return """
                {
                  "contractNo": "%s",
                  "amount": "%s",
                  "customerAccountNo": "%s",
                  "valueDate": "%s",
                  "note": "Disbursement for contract %s"
                }
                """.formatted(contractNo, amount, accountNo, LocalDate.now(), contractNo);
    }
}
