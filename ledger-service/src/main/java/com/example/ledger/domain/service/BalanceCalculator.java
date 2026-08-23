package com.example.ledger.domain.service;

import com.example.ledger.domain.model.Account;
import com.example.ledger.domain.model.EntrySide;
import com.example.ledger.domain.model.JournalLine;
import com.example.ledger.domain.model.Money;
import java.util.List;

/**
 * Computes account balances from journal lines.
 *
 * <p>Balances are always recomputed, never stored: with no second source of truth there is nothing
 * for the ledger to disagree with.
 */
public class BalanceCalculator {

    /** Balance of one account, signed according to its normal balance side (BR-14). */
    public Money balanceOf(Account account, List<JournalLine> lines) {
        Money totalDebit = totalDebit(account, lines);
        Money totalCredit = totalCredit(account, lines);

        // Branching on normalBalance is not optional. A single shared debit-minus-credit formula
        // would show a customer deposit account as negative while the bank really holds the money.
        return switch (account.normalBalance()) {
            case DEBIT -> totalDebit.minus(totalCredit);
            case CREDIT -> totalCredit.minus(totalDebit);
        };
    }

    public Money totalDebit(Account account, List<JournalLine> lines) {
        return sumOf(account, lines, EntrySide.DEBIT);
    }

    public Money totalCredit(Account account, List<JournalLine> lines) {
        return sumOf(account, lines, EntrySide.CREDIT);
    }

    /**
     * Filters by account number here rather than trusting the caller to have done it: passing the
     * whole ledger in would produce a silently wrong number, and a silently wrong number is the
     * worst outcome in accounting.
     */
    private Money sumOf(Account account, List<JournalLine> lines, EntrySide side) {
        return lines.stream()
                .filter(line -> line.accountNo().equals(account.accountNo()))
                .filter(line -> line.side() == side)
                .map(JournalLine::amount)
                .reduce(Money.zero(account.currency()), Money::plus);
    }
}
