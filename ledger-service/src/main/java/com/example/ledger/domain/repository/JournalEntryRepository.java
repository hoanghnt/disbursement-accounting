package com.example.ledger.domain.repository;

import com.example.ledger.domain.model.JournalEntry;
import java.util.List;
import java.util.Optional;

/**
 * The ledger is append-only, so this interface deliberately has <b>no</b> update or delete. A wrong
 * entry is corrected by appending a reversal, never by editing the original (BR-12).
 *
 * <p>Only {@code PostingService} and {@code ReversalService} may call {@link #save}.
 */
public interface JournalEntryRepository {

    /**
     * Appends an entry together with the key that produced it.
     *
     * @param idempotencyKey the key a later retry uses to find this same entry again (BR-11)
     */
    void save(String idempotencyKey, JournalEntry entry);

    Optional<JournalEntry> findById(String journalEntryId);

    Optional<JournalEntry> findByIdempotencyKey(String idempotencyKey);

    List<JournalEntry> findAll();
}
