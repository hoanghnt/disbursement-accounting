package com.example.ledger.domain.service;

import static com.example.ledger.domain.LedgerFixtures.DEPOSIT_A;
import static com.example.ledger.domain.LedgerFixtures.LOAN;
import static org.assertj.core.api.Assertions.assertThat;

import com.example.ledger.domain.model.EntrySide;
import com.example.ledger.domain.model.JournalLine;
import com.example.ledger.domain.model.Money;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class BalanceCalculatorTest {

    private final BalanceCalculator calculator = new BalanceCalculator();

    @Test
    @DisplayName("LD-08 — debit-normal account: balance = total debit minus total credit (BR-14)")
    void LD_08_debitAccountBalanceIsDebitMinusCredit() {
        List<JournalLine> lines = List.of(
                new JournalLine(1, EntrySide.DEBIT, LOAN.accountNo(), Money.vnd(100_000_000L)));

        assertThat(calculator.balanceOf(LOAN, lines)).isEqualTo(Money.vnd(100_000_000L));
    }

    @Test
    @DisplayName("LD-09 — credit-normal account yields a positive balance, not a negative one (BR-14)")
    void LD_09_creditAccountBalanceIsPositive() {
        List<JournalLine> lines = List.of(
                new JournalLine(1, EntrySide.CREDIT, DEPOSIT_A.accountNo(), Money.vnd(100_000_000L)));

        Money balance = calculator.balanceOf(DEPOSIT_A, lines);

        // The bank is holding 100 million of the customer's money. A single debit-minus-credit
        // formula for every account would yield minus 100 million and show a wrong balance.
        assertThat(balance).isEqualTo(Money.vnd(100_000_000L));
        assertThat(balance.isPositive()).isTrue();
    }

    @Test
    @DisplayName("LD-10 — credit-normal account nets both sides in the right direction (BR-14)")
    void LD_10_creditAccountBalanceNetsDebitAgainstCredit() {
        List<JournalLine> lines = List.of(
                new JournalLine(1, EntrySide.DEBIT, DEPOSIT_A.accountNo(), Money.vnd(30_000_000L)),
                new JournalLine(2, EntrySide.CREDIT, DEPOSIT_A.accountNo(), Money.vnd(100_000_000L)));

        assertThat(calculator.balanceOf(DEPOSIT_A, lines)).isEqualTo(Money.vnd(70_000_000L));
    }

    @Test
    @DisplayName("Lines belonging to other accounts are excluded from the balance")
    void ignoresLinesOfOtherAccounts() {
        List<JournalLine> lines = List.of(
                new JournalLine(1, EntrySide.DEBIT, LOAN.accountNo(), Money.vnd(100_000_000L)),
                new JournalLine(2, EntrySide.CREDIT, DEPOSIT_A.accountNo(), Money.vnd(100_000_000L)));

        assertThat(calculator.balanceOf(LOAN, lines)).isEqualTo(Money.vnd(100_000_000L));
        assertThat(calculator.balanceOf(DEPOSIT_A, lines)).isEqualTo(Money.vnd(100_000_000L));
    }
}
