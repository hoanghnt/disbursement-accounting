package com.example.ledger.domain.model;

import static com.example.ledger.domain.LedgerFixtures.TODAY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.ledger.domain.exception.UnbalancedEntryException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class JournalEntryTest {

    private static final long ONE_HUNDRED_MILLION = 100_000_000L;

    @Test
    @DisplayName("LD-01 — a balanced two-line entry is created successfully (BR-09)")
    void LD_01_balancedEntryIsCreated() {
        JournalEntry entry = entryOf(
                debit("2111-0001", ONE_HUNDRED_MILLION),
                credit("4211-0001", ONE_HUNDRED_MILLION));

        assertThat(entry.lines()).hasSize(2);
        assertThat(entry.totalDebit()).isEqualTo(Money.vnd(ONE_HUNDRED_MILLION));
        assertThat(entry.totalDebit()).isEqualTo(entry.totalCredit());
    }

    @Test
    @DisplayName("LD-02 — even a one-dong difference is rejected (BR-09)")
    void LD_02_unbalancedEntryIsRejected() {
        assertThatThrownBy(() -> entryOf(
                debit("2111-0001", 100_000_000L),
                credit("4211-0001", 99_999_999L)))
                .isInstanceOf(UnbalancedEntryException.class)
                .hasMessageContaining("Total debit");
    }

    @Test
    @DisplayName("LD-03 — a single-line entry is rejected (BR-09)")
    void LD_03_singleLineEntryIsRejected() {
        assertThatThrownBy(() -> entryOf(debit("2111-0001", ONE_HUNDRED_MILLION)))
                .isInstanceOf(UnbalancedEntryException.class)
                .hasMessageContaining("at least 2 lines");
    }

    @Test
    @DisplayName("LD-04 — a line with amount 0 is rejected (BR-09)")
    void LD_04_zeroAmountLineIsRejected() {
        // Two zero lines still make the debit and credit totals match. This test only passes if
        // there is a separate per-line check, not just a comparison of the two sides.
        assertThatThrownBy(() -> entryOf(
                debit("2111-0001", 0L),
                credit("4211-0001", 0L)))
                .isInstanceOf(UnbalancedEntryException.class)
                .hasMessageContaining("must be positive");
    }

    @Test
    @DisplayName("LD-05 — the line list of a created entry cannot be modified (BR-12)")
    void LD_05_linesAreImmutable() {
        JournalEntry entry = entryOf(
                debit("2111-0001", ONE_HUNDRED_MILLION),
                credit("4211-0001", ONE_HUNDRED_MILLION));

        List<JournalLine> lines = entry.lines();
        JournalLine extra = debit("5191-0001", 1L);

        assertThatThrownBy(() -> lines.add(extra))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    @DisplayName("LD-05 — mutating the source list after creation does not affect the entry (BR-12)")
    void LD_05_callerCannotMutateEntryThroughOriginalList() {
        List<JournalLine> mutable = new java.util.ArrayList<>(List.of(
                debit("2111-0001", ONE_HUNDRED_MILLION),
                credit("4211-0001", ONE_HUNDRED_MILLION)));

        JournalEntry entry = JournalEntry.posted("JE-20260818-001", TransactionType.DISBURSEMENT,
                TODAY, TODAY, OffsetDateTime.now(), mutable, Map.of(), null, "checker01");

        mutable.clear();

        assertThat(entry.lines()).hasSize(2);
    }

    @Test
    @DisplayName("A preview has no id and no posting timestamp, but must still balance")
    void previewIsStillValidatedButHasNoId() {
        JournalEntry preview = JournalEntry.preview(TransactionType.DISBURSEMENT, TODAY, TODAY,
                List.of(debit("2111-0001", ONE_HUNDRED_MILLION),
                        credit("4211-0001", ONE_HUNDRED_MILLION)),
                Map.of(), "checker01");

        assertThat(preview.isPreview()).isTrue();
        assertThat(preview.journalEntryId()).isNull();
        assertThat(preview.postedAt()).isNull();
        assertThat(preview.totalDebit()).isEqualTo(preview.totalCredit());
    }

    private static JournalEntry entryOf(JournalLine... lines) {
        return JournalEntry.posted("JE-20260818-001", TransactionType.DISBURSEMENT, TODAY, TODAY,
                OffsetDateTime.now(), List.of(lines),
                Map.of("contractNo", "KU-2026-0007"), null, "checker01");
    }

    private static JournalLine debit(String accountNo, long amount) {
        return new JournalLine(1, EntrySide.DEBIT, accountNo, Money.vnd(amount));
    }

    private static JournalLine credit(String accountNo, long amount) {
        return new JournalLine(2, EntrySide.CREDIT, accountNo, Money.vnd(amount));
    }
}
