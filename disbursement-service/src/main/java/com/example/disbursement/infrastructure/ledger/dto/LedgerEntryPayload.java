package com.example.disbursement.infrastructure.ledger.dto;

import java.util.List;

/**
 * A journal entry as received from the ledger. Declares only the fields disbursement actually uses;
 * everything else in the response is ignored during deserialisation.
 */
public record LedgerEntryPayload(
        String journalEntryId,
        List<LedgerLinePayload> lines,
        String totalDebit,
        String totalCredit) {
}
