package com.example.disbursement.ledger;

import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** DA-01 to DA-07: maker-checker and the state machine, seen from outside over HTTP. */
class ApprovalApiTest extends LedgerBackedTest {

    @Test
    @DisplayName("DA-01 — maker creates, checker approves, request becomes POSTED (UC-03)")
    void DA_01_checkerApprovesMakerRequest() throws Exception {
        LedgerStubs.postingCreated(ledger);
        String id = createPendingDisbursement();

        mockMvc.perform(approve(id, CHECKER))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("POSTED"))
                .andExpect(jsonPath("$.journalEntryId").value(LedgerStubs.JOURNAL_ENTRY_ID));
    }

    @Test
    @DisplayName("DA-02 — self-approval is blocked with 403 SELF_APPROVAL_NOT_ALLOWED (BR-07)")
    void DA_02_makerCannotApproveOwnRequest() throws Exception {
        LedgerStubs.postingCreated(ledger);
        String id = createPendingDisbursement();

        mockMvc.perform(approve(id, MAKER))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("SELF_APPROVAL_NOT_ALLOWED"));

        // When blocked, no posting call may reach the ledger at all.
        ledger.verify(0, postRequestedFor(urlEqualTo(LedgerStubs.POSTINGS)));

        mockMvc.perform(get("/api/v1/disbursements/{id}", id))
                .andExpect(jsonPath("$.status").value("PENDING"));
    }

    @Test
    @DisplayName("DA-03 — approving a POSTED request returns 409 INVALID_STATE_TRANSITION (BR-08)")
    void DA_03_cannotApproveAlreadyPostedRequest() throws Exception {
        LedgerStubs.postingCreated(ledger);
        String id = createPendingDisbursement();
        mockMvc.perform(approve(id, CHECKER)).andExpect(status().isOk());

        mockMvc.perform(approve(id, CHECKER))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_STATE_TRANSITION"));
    }

    @Test
    @DisplayName("DA-04 — rejecting a PENDING request yields REJECTED and writes no entry (UC-04)")
    void DA_04_rejectDoesNotTouchLedger() throws Exception {
        String id = createPendingDisbursement();

        mockMvc.perform(reject(id, CHECKER))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"))
                .andExpect(jsonPath("$.journalEntryId").doesNotExist());

        ledger.verify(0, postRequestedFor(urlEqualTo(LedgerStubs.POSTINGS)));
    }

    @Test
    @DisplayName("DA-05 — approving a REJECTED request returns 409 INVALID_STATE_TRANSITION (BR-08)")
    void DA_05_cannotApproveRejectedRequest() throws Exception {
        String id = createPendingDisbursement();
        mockMvc.perform(reject(id, CHECKER)).andExpect(status().isOk());

        mockMvc.perform(approve(id, CHECKER))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_STATE_TRANSITION"));
    }

    @Test
    @DisplayName("DA-06 — approval stores the approver, the approval time and the entry id")
    void DA_06_approvalKeepsAuditTrail() throws Exception {
        LedgerStubs.postingCreated(ledger);
        String id = createPendingDisbursement();

        mockMvc.perform(approve(id, CHECKER)).andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/disbursements/{id}", id))
                .andExpect(jsonPath("$.createdBy").value(MAKER))
                .andExpect(jsonPath("$.approvedBy").value(CHECKER))
                .andExpect(jsonPath("$.approvedAt").isNotEmpty())
                .andExpect(jsonPath("$.journalEntryId").value(LedgerStubs.JOURNAL_ENTRY_ID));
    }

    @Test
    @DisplayName("DA-07 — approval marks the contract as disbursed (BR-03)")
    void DA_07_contractIsMarkedDisbursed() throws Exception {
        LedgerStubs.postingCreated(ledger);
        String id = createPendingDisbursement();

        mockMvc.perform(get("/api/v1/contracts"))
                .andExpect(jsonPath("$[0].contractNo").value(CONTRACT_NO))
                .andExpect(jsonPath("$[0].disbursed").value(false));

        mockMvc.perform(approve(id, CHECKER)).andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/contracts"))
                .andExpect(jsonPath("$[0].disbursed").value(true));
    }

    @Test
    @DisplayName("A disbursed contract cannot take a second request (BR-03)")
    void cannotCreateSecondDisbursementOnSameContract() throws Exception {
        LedgerStubs.postingCreated(ledger);
        String id = createPendingDisbursement();
        mockMvc.perform(approve(id, CHECKER)).andExpect(status().isOk());

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .post("/api/v1/disbursements")
                        .header("X-User-Id", MAKER)
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content("""
                                {"contractNo":"%s","amount":"10000000","customerAccountNo":"%s","valueDate":"%s"}
                                """.formatted(CONTRACT_NO, CUSTOMER_ACCOUNT, java.time.LocalDate.now())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONTRACT_ALREADY_DISBURSED"));
    }

    @Test
    @DisplayName("Reversing a POSTED request writes a reversal entry and reopens the contract (UC-06)")
    void reverseCreatesReversalAndReopensContract() throws Exception {
        LedgerStubs.postingCreated(ledger);
        LedgerStubs.reversalCreated(ledger, LedgerStubs.JOURNAL_ENTRY_ID);
        String id = createPendingDisbursement();
        mockMvc.perform(approve(id, CHECKER)).andExpect(status().isOk());

        mockMvc.perform(reverse(id, CHECKER))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REVERSED"));

        mockMvc.perform(get("/api/v1/contracts"))
                .andExpect(jsonPath("$[0].disbursed").value(false));
    }

    @Test
    @DisplayName("Only a POSTED request can be reversed (BR-08)")
    void cannotReversePendingRequest() throws Exception {
        String id = createPendingDisbursement();

        mockMvc.perform(reverse(id, CHECKER))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_STATE_TRANSITION"));
    }
}
