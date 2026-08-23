package com.example.ledger.domain.service;

import static com.example.ledger.domain.LedgerFixtures.ALL_ACCOUNTS;
import static com.example.ledger.domain.LedgerFixtures.CLOSED_DEPOSIT;
import static com.example.ledger.domain.LedgerFixtures.DEPOSIT_A;
import static com.example.ledger.domain.LedgerFixtures.DEPOSIT_B;
import static com.example.ledger.domain.LedgerFixtures.DISBURSEMENT_RULES;
import static com.example.ledger.domain.LedgerFixtures.TODAY;
import static com.example.ledger.domain.LedgerFixtures.disbursementOf;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.ledger.domain.exception.AccountInactiveException;
import com.example.ledger.domain.exception.AccountNotFoundException;
import com.example.ledger.domain.exception.RuleNotFoundException;
import com.example.ledger.domain.model.AccountSource;
import com.example.ledger.domain.model.AccountingRule;
import com.example.ledger.domain.model.AmountSource;
import com.example.ledger.domain.model.EntrySide;
import com.example.ledger.domain.model.JournalEntry;
import com.example.ledger.domain.model.JournalLine;
import com.example.ledger.domain.model.Money;
import com.example.ledger.domain.model.PostingCommand;
import com.example.ledger.domain.model.TransactionType;
import com.example.ledger.domain.repository.AccountRepository;
import com.example.ledger.domain.repository.AccountingRuleRepository;
import com.example.ledger.infrastructure.memory.InMemoryAccountRepository;
import com.example.ledger.infrastructure.memory.InMemoryAccountingRuleRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class JournalBuilderTest {

    private static final long ONE_HUNDRED_MILLION = 100_000_000L;
    private static final Clock FIXED_CLOCK =
            Clock.fixed(Instant.parse("2026-08-18T06:45:12Z"), ZoneOffset.ofHours(7));

    private final AccountRepository accounts = new InMemoryAccountRepository(ALL_ACCOUNTS);
    private final AccountingRuleRepository rules =
            new InMemoryAccountingRuleRepository(DISBURSEMENT_RULES);
    private final JournalBuilder builder = new JournalBuilder(rules, accounts, FIXED_CLOCK);

    @Test
    @DisplayName("LB-01 — builds exactly one debit and one credit line from the rule table")
    void LB_01_buildsTwoLegsFromRuleTable() {
        JournalEntry entry = builder.build(
                disbursementOf(ONE_HUNDRED_MILLION, DEPOSIT_A.accountNo()), "JE-20260818-001");

        assertThat(entry.lines()).hasSize(2);

        JournalLine debit = entry.lines().get(0);
        assertThat(debit.lineNo()).isEqualTo(1);
        assertThat(debit.side()).isEqualTo(EntrySide.DEBIT);
        assertThat(debit.accountNo()).isEqualTo("2111-0001");
        assertThat(debit.amount()).isEqualTo(Money.vnd(ONE_HUNDRED_MILLION));

        JournalLine credit = entry.lines().get(1);
        assertThat(credit.lineNo()).isEqualTo(2);
        assertThat(credit.side()).isEqualTo(EntrySide.CREDIT);
        assertThat(credit.accountNo()).isEqualTo("4211-0001");
        assertThat(credit.amount()).isEqualTo(Money.vnd(ONE_HUNDRED_MILLION));

        assertThat(entry.totalDebit()).isEqualTo(entry.totalCredit());
    }

    @Test
    @DisplayName("LB-02 — a FROM_REQUEST line takes the account from the command, not a fixed value")
    void LB_02_fromRequestUsesCustomerAccountFromCommand() {
        JournalEntry entry = builder.build(
                disbursementOf(ONE_HUNDRED_MILLION, DEPOSIT_B.accountNo()), "JE-20260818-001");

        assertThat(entry.lines().get(1).accountNo()).isEqualTo("4211-0002");
        // The debit line stays the account fixed in the rule; it does not follow the command.
        assertThat(entry.lines().get(0).accountNo()).isEqualTo("2111-0001");
    }

    @Test
    @DisplayName("LB-03 — a transaction type with no rules throws RuleNotFoundException")
    void LB_03_missingRuleThrows() {
        PostingCommand withoutRules = new PostingCommand(
                "REV-DR-2026-0001", TransactionType.DISBURSEMENT_REVERSAL, TODAY, TODAY,
                Money.vnd(ONE_HUNDRED_MILLION), DEPOSIT_A.accountNo(), Map.of(), "checker01");

        assertThatThrownBy(() -> builder.build(withoutRules, "JE-20260818-002"))
                .isInstanceOf(RuleNotFoundException.class)
                .hasMessageContaining("DISBURSEMENT_REVERSAL");
    }

    @Test
    @DisplayName("LB-04 — an account named by a rule that does not exist throws AccountNotFoundException (BR-06)")
    void LB_04_accountInRuleNotFoundThrows() {
        AccountingRuleRepository brokenRules = new InMemoryAccountingRuleRepository(List.of(
                new AccountingRule(TransactionType.DISBURSEMENT, 1, EntrySide.DEBIT,
                        AccountSource.FIXED, "9999-9999", AmountSource.AMOUNT),
                new AccountingRule(TransactionType.DISBURSEMENT, 2, EntrySide.CREDIT,
                        AccountSource.FROM_REQUEST, "customerAccountNo", AmountSource.AMOUNT)));
        JournalBuilder brokenBuilder = new JournalBuilder(brokenRules, accounts, FIXED_CLOCK);

        assertThatThrownBy(() -> brokenBuilder.build(
                disbursementOf(ONE_HUNDRED_MILLION, DEPOSIT_A.accountNo()), "JE-20260818-001"))
                .isInstanceOf(AccountNotFoundException.class)
                .hasMessageContaining("9999-9999");
    }

    @Test
    @DisplayName("LB-05 — a closed receiving account throws AccountInactiveException (BR-06)")
    void LB_05_closedAccountThrows() {
        assertThatThrownBy(() -> builder.build(
                disbursementOf(ONE_HUNDRED_MILLION, CLOSED_DEPOSIT.accountNo()), "JE-20260818-001"))
                .isInstanceOf(AccountInactiveException.class)
                .hasMessageContaining("4211-0099");
    }

    @Test
    @DisplayName("LB-06 — a four-line rule set yields a four-line entry with no code change")
    void LB_06_ruleSetWithFourLegsProducesFourLines() {
        // The fixture rule set is injected through the repository constructor, completely separate
        // from the production seed. Line count comes from data, not code, so the JournalBuilder
        // exercised here is the real production class with no extra branch.
        //
        // Rules must balance in pairs: every line carries the same amount (AmountSource has only
        // AMOUNT), so the number of debit lines must equal the number of credit lines. An odd rule
        // set throws UnbalancedEntryException — correct behaviour, not a defect.
        AccountingRuleRepository fourLegRules = new InMemoryAccountingRuleRepository(List.of(
                new AccountingRule(TransactionType.DISBURSEMENT, 1, EntrySide.DEBIT,
                        AccountSource.FIXED, "2111-0001", AmountSource.AMOUNT),
                new AccountingRule(TransactionType.DISBURSEMENT, 2, EntrySide.CREDIT,
                        AccountSource.FROM_REQUEST, "customerAccountNo", AmountSource.AMOUNT),
                new AccountingRule(TransactionType.DISBURSEMENT, 3, EntrySide.DEBIT,
                        AccountSource.FROM_REQUEST, "customerAccountNo", AmountSource.AMOUNT),
                new AccountingRule(TransactionType.DISBURSEMENT, 4, EntrySide.CREDIT,
                        AccountSource.FIXED, "7010-0001", AmountSource.AMOUNT)));

        JournalEntry entry = new JournalBuilder(fourLegRules, accounts, FIXED_CLOCK)
                .build(disbursementOf(ONE_HUNDRED_MILLION, DEPOSIT_A.accountNo()), "JE-20260818-001");

        assertThat(entry.lines()).hasSize(4);
        assertThat(entry.lines()).extracting(JournalLine::lineNo).containsExactly(1, 2, 3, 4);
        assertThat(entry.lines()).extracting(JournalLine::accountNo)
                .containsExactly("2111-0001", "4211-0001", "4211-0001", "7010-0001");
        assertThat(entry.totalDebit()).isEqualTo(entry.totalCredit());
    }

    @Test
    @DisplayName("Lines are built in lineNo order even when the rules arrive unsorted")
    void linesFollowRuleLineNoOrder() {
        AccountingRuleRepository shuffled = new InMemoryAccountingRuleRepository(List.of(
                DISBURSEMENT_RULES.get(1), DISBURSEMENT_RULES.get(0)));

        JournalEntry entry = new JournalBuilder(shuffled, accounts, FIXED_CLOCK)
                .build(disbursementOf(ONE_HUNDRED_MILLION, DEPOSIT_A.accountNo()), "JE-20260818-001");

        assertThat(entry.lines()).extracting(JournalLine::lineNo).containsExactly(1, 2);
    }

    @Test
    @DisplayName("A preview builds the same lines as a real entry but has no id")
    void previewBuildsSameLinesWithoutId() {
        PostingCommand command = disbursementOf(ONE_HUNDRED_MILLION, DEPOSIT_A.accountNo());

        JournalEntry preview = builder.buildPreview(command);
        JournalEntry posted = builder.build(command, "JE-20260818-001");

        assertThat(preview.isPreview()).isTrue();
        assertThat(preview.journalEntryId()).isNull();
        assertThat(preview.lines()).isEqualTo(posted.lines());
    }
}
