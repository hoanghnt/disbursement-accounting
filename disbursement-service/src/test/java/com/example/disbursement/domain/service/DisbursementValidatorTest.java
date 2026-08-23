package com.example.disbursement.domain.service;

import static com.example.disbursement.domain.DisbursementFixtures.commandOf;
import static com.example.disbursement.domain.DisbursementFixtures.ledgerAccounts;
import static com.example.disbursement.domain.DisbursementFixtures.seedContracts;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.disbursement.domain.exception.AccountInactiveException;
import com.example.disbursement.domain.exception.AccountNotFoundException;
import com.example.disbursement.domain.exception.AmountExceedsLimitException;
import com.example.disbursement.domain.exception.ContractAlreadyDisbursedException;
import com.example.disbursement.domain.exception.ContractNotApprovedException;
import com.example.disbursement.domain.exception.ContractNotFoundException;
import com.example.disbursement.domain.exception.InvalidAmountException;
import com.example.disbursement.domain.model.LoanContract;
import com.example.disbursement.domain.model.Money;
import com.example.disbursement.domain.model.ReceivingAccount;
import com.example.disbursement.domain.repository.LoanContractRepository;
import com.example.disbursement.infrastructure.memory.InMemoryLoanContractRepository;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * DV-01 to DV-08 at the domain layer: verifies the exception type and error code. Which HTTP status
 * each code maps to is an api-layer concern, verified in P4.
 */
class DisbursementValidatorTest {

    private LoanContractRepository contracts;
    private DisbursementValidator validator;
    private Map<String, ReceivingAccount> accounts;
    private AtomicInteger accountLookupCount;

    @BeforeEach
    void setUp() {
        contracts = new InMemoryLoanContractRepository(seedContracts());
        accounts = ledgerAccounts();
        accountLookupCount = new AtomicInteger();
        validator = new DisbursementValidator(contracts, accountNo -> {
            accountLookupCount.incrementAndGet();
            return Optional.ofNullable(accounts.get(accountNo));
        });
    }

    @Test
    @DisplayName("DV-01 — a valid request on KU-2026-0007 passes every check (UC-01)")
    void DV_01_validCommandPasses() {
        LoanContract contract = validator.validate(commandOf("KU-2026-0007", 100_000_000L, "4211-0001"));

        assertThat(contract.contractNo()).isEqualTo("KU-2026-0007");
        assertThat(contract.customerName()).isEqualTo("Nguyễn Văn A");
    }

    @Test
    @DisplayName("DV-02 — a missing contract raises CONTRACT_NOT_FOUND (BR-01)")
    void DV_02_unknownContract() {
        assertThatThrownBy(() -> validator.validate(commandOf("KU-KHONG-CO", 100_000_000L, "4211-0001")))
                .isInstanceOf(ContractNotFoundException.class)
                .satisfies(e -> assertThat(((ContractNotFoundException) e).code())
                        .isEqualTo("CONTRACT_NOT_FOUND"));
    }

    @Test
    @DisplayName("DV-03 — a DRAFT or CLOSED contract raises CONTRACT_NOT_APPROVED (BR-02)")
    void DV_03_contractNotApproved() {
        assertThatThrownBy(() -> validator.validate(commandOf("KU-2026-0009", 50_000_000L, "4211-0003")))
                .isInstanceOf(ContractNotApprovedException.class)
                .hasMessageContaining("DRAFT");

        assertThatThrownBy(() -> validator.validate(commandOf("KU-2026-0010", 50_000_000L, "4211-0001")))
                .isInstanceOf(ContractNotApprovedException.class)
                .hasMessageContaining("CLOSED");
    }

    @Test
    @DisplayName("DV-04 — an already disbursed contract raises CONTRACT_ALREADY_DISBURSED (BR-03)")
    void DV_04_contractAlreadyDisbursed() {
        LoanContract contract = contracts.findByNo("KU-2026-0007").orElseThrow();
        contract.markDisbursed();
        contracts.save(contract);

        assertThatThrownBy(() -> validator.validate(commandOf("KU-2026-0007", 100_000_000L, "4211-0001")))
                .isInstanceOf(ContractAlreadyDisbursedException.class);
    }

    @Test
    @DisplayName("DV-05 — a zero or negative amount raises INVALID_AMOUNT (BR-04)")
    void DV_05_invalidAmount() {
        assertThatThrownBy(() -> validator.validate(commandOf("KU-2026-0007", 0L, "4211-0001")))
                .isInstanceOf(InvalidAmountException.class);

        assertThatThrownBy(() -> validator.validate(commandOf("KU-2026-0007", -1L, "4211-0001")))
                .isInstanceOf(InvalidAmountException.class);
    }

    @Test
    @DisplayName("DV-06 — 200m against a 150m limit raises AMOUNT_EXCEEDS_LIMIT (BR-05)")
    void DV_06_amountExceedsLimit() {
        assertThatThrownBy(() -> validator.validate(commandOf("KU-2026-0007", 200_000_000L, "4211-0001")))
                .isInstanceOf(AmountExceedsLimitException.class)
                .satisfies(e -> assertThat(((AmountExceedsLimitException) e).code())
                        .isEqualTo("AMOUNT_EXCEEDS_LIMIT"));
    }

    @Test
    @DisplayName("DV-07 — the receiving account is missing or closed (BR-06)")
    void DV_07_receivingAccountProblems() {
        assertThatThrownBy(() -> validator.validate(commandOf("KU-2026-0007", 100_000_000L, "9999-9999")))
                .isInstanceOf(AccountNotFoundException.class);

        assertThatThrownBy(() -> validator.validate(commandOf("KU-2026-0007", 100_000_000L, "4211-0099")))
                .isInstanceOf(AccountInactiveException.class);
    }

    @Test
    @DisplayName("DV-08 — an amount exactly at the limit is valid; the boundary is not rejected (BR-05)")
    void DV_08_amountEqualToLimitIsAccepted() {
        LoanContract contract = validator.validate(commandOf("KU-2026-0007", 150_000_000L, "4211-0001"));

        assertThat(contract.limitAmount()).isEqualTo(Money.vnd(150_000_000L));
        assertThat(accountLookupCount).hasValue(1);
    }

    @Test
    @DisplayName("An invalid contract costs no call to the ledger")
    void doesNotAskLedgerWhenContractIsAlreadyInvalid() {
        assertThatThrownBy(() -> validator.validate(commandOf("KU-2026-0009", 50_000_000L, "4211-0003")))
                .isInstanceOf(ContractNotApprovedException.class);

        assertThat(accountLookupCount).hasValue(0);
    }

    @Test
    @DisplayName("When several checks fail, the earlier one is reported, per the contract order")
    void reportsTheFirstViolatedRule() {
        // KU-2026-0009 is both unapproved and over its 80m limit. The contract mandates checking
        // contract status first, so the reported error must be CONTRACT_NOT_APPROVED.
        assertThatThrownBy(() -> validator.validate(commandOf("KU-2026-0009", 999_000_000L, "4211-0003")))
                .isInstanceOf(ContractNotApprovedException.class);
    }
}
