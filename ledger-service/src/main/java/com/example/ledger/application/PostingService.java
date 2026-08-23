package com.example.ledger.application;

import com.example.ledger.domain.model.JournalEntry;
import com.example.ledger.domain.model.PostingCommand;
import com.example.ledger.domain.repository.JournalEntryRepository;
import com.example.ledger.domain.service.JournalBuilder;
import com.example.ledger.domain.service.JournalEntryIdGenerator;
import java.util.Objects;
import java.util.Optional;
import org.springframework.stereotype.Service;

/** The only door through which a disbursement entry reaches the ledger. */
@Service
public class PostingService {

    private final JournalEntryRepository journalRepository;
    private final JournalBuilder journalBuilder;
    private final JournalEntryIdGenerator idGenerator;

    public PostingService(JournalEntryRepository journalRepository,
                          JournalBuilder journalBuilder,
                          JournalEntryIdGenerator idGenerator) {
        this.journalRepository = journalRepository;
        this.journalBuilder = journalBuilder;
        this.idGenerator = idGenerator;
    }

    /**
     * Posts one command to the ledger, guarding against duplicates by {@code idempotencyKey} (BR-11).
     *
     * <p>{@code synchronized} because the whole ledger lives in one process — and because it can be
     * explained in ten seconds during review, which a finer-grained lock cannot.
     */
    public synchronized PostingResult post(PostingCommand command) {
        Objects.requireNonNull(command.idempotencyKey(), "Posting requires an idempotency key");

        // 1. Key already used: return the entry that was written then, write nothing new.
        Optional<JournalEntry> existing =
                journalRepository.findByIdempotencyKey(command.idempotencyKey());
        if (existing.isPresent()) {
            return PostingResult.existing(existing.get());
        }

        // 2. Generate the id only now. Doing it before step 1 would burn a sequence number on
        //    every repeat call and leave gaps in the entry id series.
        String journalEntryId = idGenerator.next(command.bookingDate());

        // 3. Build from the rule table. Throws if the entry would not balance.
        JournalEntry entry = journalBuilder.build(command, journalEntryId);

        // 4. Append, keyed for future retries.
        journalRepository.save(command.idempotencyKey(), entry);
        return PostingResult.created(entry);
    }

    /**
     * Builds an entry for the approver to inspect. Touches no repository, so it writes nothing —
     * that is the entire difference from {@link #post}.
     */
    public JournalEntry preview(PostingCommand command) {
        return journalBuilder.buildPreview(command);
    }
}
