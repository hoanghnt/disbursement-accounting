package com.example.ledger.infrastructure.memory;

import com.example.ledger.domain.model.JournalEntry;
import com.example.ledger.domain.repository.JournalEntryRepository;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The ledger, in memory.
 *
 * <p>Append and read only. There is no {@code update} and no {@code delete} — not an omission, but
 * because a ledger is not allowed to have them (BR-12).
 */
public class InMemoryJournalEntryRepository implements JournalEntryRepository {

    private final Map<String, JournalEntry> byId = new ConcurrentHashMap<>();
    private final Map<String, JournalEntry> byIdempotencyKey = new ConcurrentHashMap<>();

    @Override
    public void save(String idempotencyKey, JournalEntry entry) {
        Objects.requireNonNull(idempotencyKey, "Posting requires an idempotency key");
        Objects.requireNonNull(entry, "Journal entry must not be null");
        if (entry.isPreview()) {
            throw new IllegalArgumentException("A preview entry must not be written to the ledger");
        }
        byId.put(entry.journalEntryId(), entry);
        byIdempotencyKey.put(idempotencyKey, entry);
    }

    @Override
    public Optional<JournalEntry> findById(String journalEntryId) {
        return journalEntryId == null ? Optional.empty() : Optional.ofNullable(byId.get(journalEntryId));
    }

    @Override
    public Optional<JournalEntry> findByIdempotencyKey(String idempotencyKey) {
        return idempotencyKey == null
                ? Optional.empty()
                : Optional.ofNullable(byIdempotencyKey.get(idempotencyKey));
    }

    /** Ids look like {@code JE-yyyyMMdd-nnn}, so sorting by id is also sorting by time. */
    @Override
    public List<JournalEntry> findAll() {
        return byId.values().stream()
                .sorted(Comparator.comparing(JournalEntry::journalEntryId))
                .toList();
    }
}
