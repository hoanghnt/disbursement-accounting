package com.example.disbursement.application;

import java.util.List;

/**
 * An entry as returned by the ledger.
 *
 * <p>Amounts and sides stay strings: disbursement does not own accounting semantics, it only relays
 * what the ledger computed. Parsing here would invite a second, unnecessary rounding step.
 */
public record LedgerEntry(
        String journalEntryId,
        List<LedgerLine> lines,
        String totalDebit,
        String totalCredit) {
}
