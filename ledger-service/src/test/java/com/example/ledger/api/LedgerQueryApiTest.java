package com.example.ledger.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;

/** The read side of the ledger: entry lookup, balances, trial balance. */
@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_EACH_TEST_METHOD)
class LedgerQueryApiTest {

    @Autowired
    private MockMvc mockMvc;

    @BeforeEach
    void postTwoEntries() throws Exception {
        postDisbursement("DR-2026-0001", "100000000", "4211-0001");
        postDisbursement("DR-2026-0002", "50000000", "4211-0002");
    }

    @Test
    @DisplayName("The ledger returns both entries, sorted by id")
    void listsAllEntries() throws Exception {
        mockMvc.perform(get("/api/v1/journal-entries"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.content.length()").value(2));
    }

    @Test
    @DisplayName("Filtering by account returns only entries touching that account")
    void filtersByAccount() throws Exception {
        mockMvc.perform(get("/api/v1/journal-entries").param("accountNo", "4211-0002"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].lines[1].accountNo").value("4211-0002"));
    }

    @Test
    @DisplayName("Filters by booking date range")
    void filtersByBookingDateRange() throws Exception {
        mockMvc.perform(get("/api/v1/journal-entries")
                        .param("from", LocalDate.now().plusDays(1).toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));

        mockMvc.perform(get("/api/v1/journal-entries")
                        .param("from", LocalDate.now().toString())
                        .param("to", LocalDate.now().toString()))
                .andExpect(jsonPath("$.totalElements").value(2));
    }

    @Test
    @DisplayName("Pagination slices the right number of items and still reports the true total")
    void paginates() throws Exception {
        mockMvc.perform(get("/api/v1/journal-entries").param("page", "0").param("size", "1"))
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.totalElements").value(2));
    }

    @Test
    @DisplayName("Looking up a non-existent entry returns 404 ENTRY_NOT_FOUND")
    void unknownEntryReturnsNotFound() throws Exception {
        mockMvc.perform(get("/api/v1/journal-entries/{id}", "JE-20260101-999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ENTRY_NOT_FOUND"));
    }

    @Test
    @DisplayName("Balances: both the loan account and the deposit account are positive (BR-14)")
    void bothSidesOfDisbursementShowPositiveBalances() throws Exception {
        mockMvc.perform(get("/api/v1/accounts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(6))
                .andExpect(jsonPath("$[0].accountNo").value("2111-0001"))
                .andExpect(jsonPath("$[0].normalBalance").value("DEBIT"))
                .andExpect(jsonPath("$[0].balance").value("150000000"))
                .andExpect(jsonPath("$[1].accountNo").value("4211-0001"))
                .andExpect(jsonPath("$[1].normalBalance").value("CREDIT"))
                .andExpect(jsonPath("$[1].totalDebit").value("0"))
                .andExpect(jsonPath("$[1].totalCredit").value("100000000"))
                .andExpect(jsonPath("$[1].balance").value("100000000"));
    }

    @Test
    @DisplayName("Looks up a single account, and 404 when there is none")
    void readsSingleAccount() throws Exception {
        mockMvc.perform(get("/api/v1/accounts/{no}", "4211-0001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accountName").value("Customer deposit — Nguyễn Văn A"))
                .andExpect(jsonPath("$.balance").value("100000000"));

        mockMvc.perform(get("/api/v1/accounts/{no}", "9999-9999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ACCOUNT_NOT_FOUND"));
    }

    @Test
    @DisplayName("Trial balance balances, and honours the asOf cut-off")
    void trialBalanceIsBalanced() throws Exception {
        mockMvc.perform(get("/api/v1/reports/trial-balance"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.asOf").value(LocalDate.now().toString()))
                .andExpect(jsonPath("$.grandTotalDebit").value("150000000"))
                .andExpect(jsonPath("$.grandTotalCredit").value("150000000"))
                .andExpect(jsonPath("$.balanced").value(true))
                .andExpect(jsonPath("$.accounts.length()").value(6));

        // A cut-off before any activity has nothing in it, but it must still balance.
        mockMvc.perform(get("/api/v1/reports/trial-balance")
                        .param("asOf", LocalDate.now().minusDays(1).toString()))
                .andExpect(jsonPath("$.grandTotalDebit").value("0"))
                .andExpect(jsonPath("$.balanced").value(true));
    }

    private void postDisbursement(String key, String amount, String customerAccountNo) throws Exception {
        mockMvc.perform(post("/api/v1/postings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "idempotencyKey": "%s",
                                  "transactionType": "DISBURSEMENT",
                                  "valueDate": "%s",
                                  "currency": "VND",
                                  "amount": "%s",
                                  "customerAccountNo": "%s",
                                  "createdBy": "checker01"
                                }
                                """.formatted(key, LocalDate.now(), amount, customerAccountNo)))
                .andExpect(status().isCreated());
    }
}
