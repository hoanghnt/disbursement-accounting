package com.example.ledger.application;

import com.example.ledger.domain.model.Money;
import java.time.LocalDate;
import java.util.List;

/**
 * Trial balance — the ledger's self-check.
 *
 * <p>{@code balanced} must always be true. False means the system has a bug, and this is where it
 * surfaces instead of the books drifting silently.
 */
public record TrialBalance(
        LocalDate asOf,
        List<AccountBalance> accounts,
        Money grandTotalDebit,
        Money grandTotalCredit,
        boolean balanced) {
}
