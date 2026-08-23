package com.example.ledger.api.dto;

import com.example.ledger.domain.model.TransactionType;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

/**
 * A journal entry as returned to the client (contract doc 03 §1.1).
 *
 * @param status derived in this layer, not a field of the entry: {@code PREVIEW} while unposted,
 *               {@code POSTED} once written. A reversed entry is <b>still</b> {@code POSTED},
 *               because an append-only ledger never changes a record's state — check
 *               {@code reversedBy} to see whether it was reversed
 */
public record JournalEntryResponse(
        String journalEntryId,
        TransactionType transactionType,
        LocalDate valueDate,
        LocalDate bookingDate,
        OffsetDateTime postedAt,
        String status,
        Map<String, String> reference,
        List<JournalLineResponse> lines,
        String totalDebit,
        String totalCredit,
        String reversalOf,
        String reversedBy,
        String createdBy) {
}
