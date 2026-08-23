package com.example.disbursement.ledger;

import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * DL-01 to DL-07: cross-service failure handling.
 *
 * <p>The most important group in the exercise. It proves one thing: on a ledger timeout we do
 * <b>not</b> know whether the entry was written, so marking the request failed is wrong. DL-03 and
 * DL-05 sitting next to each other are the evidence.
 */
class LedgerFailureApiTest extends LedgerBackedTest {

    @Test
    @DisplayName("DL-01 — ledger returns 201, request becomes POSTED and stores the entry id (BR-10)")
    void DL_01_ledgerCreatedMovesToPosted() throws Exception {
        LedgerStubs.postingCreated(ledger);
        String id = createPendingDisbursement();

        mockMvc.perform(approve(id, CHECKER))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("POSTED"))
                .andExpect(jsonPath("$.journalEntryId").value(LedgerStubs.JOURNAL_ENTRY_ID))
                .andExpect(jsonPath("$.errorCode").doesNotExist());
    }

    @Test
    @DisplayName("DL-02 — ledger returns 409 ACCOUNT_INACTIVE, request becomes FAILED with the code (BR-10)")
    void DL_02_businessErrorMovesToFailed() throws Exception {
        LedgerStubs.postingRejected(ledger, 409, "ACCOUNT_INACTIVE");
        String id = createPendingDisbursement();

        mockMvc.perform(approve(id, CHECKER))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("FAILED"))
                .andExpect(jsonPath("$.errorCode").value("ACCOUNT_INACTIVE"))
                .andExpect(jsonPath("$.journalEntryId").doesNotExist());
    }

    @Test
    @DisplayName("DL-02b — ledger returns 400; every 4xx leads to FAILED, not just 400")
    void DL_02b_anyClientErrorMovesToFailed() throws Exception {
        LedgerStubs.postingRejected(ledger, 400, "INVALID_AMOUNT");
        String id = createPendingDisbursement();

        mockMvc.perform(approve(id, CHECKER))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("FAILED"))
                .andExpect(jsonPath("$.errorCode").value("INVALID_AMOUNT"));
    }

    @Test
    @DisplayName("DL-03 — ledger times out, request STAYS at POSTING, not FAILED (BR-10)")
    void DL_03_timeoutKeepsPosting() throws Exception {
        LedgerStubs.postingTimesOut(ledger, 2_000);
        String id = createPendingDisbursement();

        // The ledger may have posted successfully while this side never received the response.
        // Marking FAILED here would report failure for money that could be on the books.
        mockMvc.perform(approve(id, CHECKER))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("POSTING"))
                .andExpect(jsonPath("$.errorCode").doesNotExist())
                .andExpect(jsonPath("$.journalEntryId").doesNotExist());
    }

    @Test
    @DisplayName("DL-04 — ledger returns 503, request also stays at POSTING (BR-10)")
    void DL_04_serverErrorKeepsPosting() throws Exception {
        LedgerStubs.postingServerError(ledger);
        String id = createPendingDisbursement();

        mockMvc.perform(approve(id, CHECKER))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("POSTING"))
                .andExpect(jsonPath("$.errorCode").doesNotExist());
    }

    @Test
    @DisplayName("DL-05 — retry after timeout, ledger returns 200 with the existing entry, request becomes POSTED (BR-11)")
    void DL_05_retryReturnsExistingEntry() throws Exception {
        LedgerStubs.postingTimesOut(ledger, 2_000);
        String id = createPendingDisbursement();
        mockMvc.perform(approve(id, CHECKER)).andExpect(jsonPath("$.status").value("POSTING"));

        // The first call did reach the ledger and did post; only the response was lost. Calling
        // again with the same idempotency key returns that very entry.
        LedgerStubs.postingAlreadyExists(ledger, "JE-20260818-077");

        mockMvc.perform(retry(id, CHECKER))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("POSTED"))
                .andExpect(jsonPath("$.journalEntryId").value("JE-20260818-077"));

        // Both calls carried the same key, so no duplicate entry was ever created.
        ledger.verify(2, postRequestedFor(urlEqualTo(LedgerStubs.POSTINGS)));
    }

    @Test
    @DisplayName("DL-06 — retry after timeout, ledger returns 201, request becomes POSTED (BR-11)")
    void DL_06_retryCreatesEntryWhenLedgerHadNotWritten() throws Exception {
        LedgerStubs.postingTimesOut(ledger, 2_000);
        String id = createPendingDisbursement();
        mockMvc.perform(approve(id, CHECKER)).andExpect(jsonPath("$.status").value("POSTING"));

        LedgerStubs.postingCreated(ledger);

        mockMvc.perform(retry(id, CHECKER))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("POSTED"))
                .andExpect(jsonPath("$.journalEntryId").value(LedgerStubs.JOURNAL_ENTRY_ID));
    }

    @Test
    @DisplayName("DL-07 — retrying a still-PENDING request returns 409 INVALID_STATE_TRANSITION (BR-08)")
    void DL_07_retryOnPendingIsRejected() throws Exception {
        String id = createPendingDisbursement();

        mockMvc.perform(retry(id, CHECKER))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_STATE_TRANSITION"));

        ledger.verify(0, postRequestedFor(urlEqualTo(LedgerStubs.POSTINGS)));
    }

    @Test
    @DisplayName("Repeated retries stay safe: a request held at POSTING never turns into FAILED")
    void repeatedRetriesNeverTurnIntoFailed() throws Exception {
        LedgerStubs.postingServerError(ledger);
        String id = createPendingDisbursement();
        mockMvc.perform(approve(id, CHECKER)).andExpect(jsonPath("$.status").value("POSTING"));

        for (int attempt = 0; attempt < 3; attempt++) {
            mockMvc.perform(retry(id, CHECKER))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("POSTING"));
        }
    }
}
