package com.example.ledger.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.ledger.domain.model.Account;
import com.example.ledger.domain.model.AccountStatus;
import com.example.ledger.domain.model.AccountType;
import com.example.ledger.domain.model.Money;
import com.example.ledger.domain.model.NormalBalance;
import com.example.ledger.domain.repository.AccountRepository;
import com.example.ledger.infrastructure.memory.InMemoryAccountRepository;
import com.example.ledger.infrastructure.seed.SeedDataLoader;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/**
 * The seed chart of accounts has no closed account, so {@code ACCOUNT_INACTIVE} can only be
 * reproduced by swapping in a different chart for this test alone.
 */
@SpringBootTest(properties = "spring.main.allow-bean-definition-overriding=true")
@AutoConfigureMockMvc
class AccountInactiveApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("Posting to a closed account returns 409 ACCOUNT_INACTIVE (BR-06)")
    void closedAccountReturnsConflict() throws Exception {
        mockMvc.perform(post("/api/v1/postings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "idempotencyKey": "DR-2026-0001",
                                  "transactionType": "DISBURSEMENT",
                                  "valueDate": "%s",
                                  "currency": "VND",
                                  "amount": "100000000",
                                  "customerAccountNo": "4211-0099",
                                  "createdBy": "checker01"
                                }
                                """.formatted(LocalDate.now())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ACCOUNT_INACTIVE"))
                .andExpect(jsonPath("$.message").value(
                        org.hamcrest.Matchers.containsString("4211-0099")));
    }

    @TestConfiguration
    static class ClosedAccountConfiguration {

        @Bean
        AccountRepository accountRepository() {
            List<Account> accounts = new ArrayList<>(SeedDataLoader.SEED_ACCOUNTS);
            accounts.add(new Account("4211-0099", "Customer deposit — closed",
                    AccountType.LIABILITY, NormalBalance.CREDIT, AccountStatus.CLOSED, Money.VND));
            return new InMemoryAccountRepository(accounts);
        }
    }
}
