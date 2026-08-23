package com.example.ledger.application;

import com.example.ledger.domain.exception.EntryAlreadyReversedException;
import com.example.ledger.domain.exception.EntryNotFoundException;
import com.example.ledger.domain.model.JournalEntry;
import com.example.ledger.domain.model.JournalLine;
import com.example.ledger.domain.model.ReversalCommand;
import com.example.ledger.domain.repository.JournalEntryRepository;
import com.example.ledger.domain.service.JournalEntryIdGenerator;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Service;

/** The second and last door that may write to the ledger. Cancelling means appending, never deleting (BR-12). */
@Service
public class ReversalService {

    private final JournalEntryRepository journalRepository;
    private final JournalEntryIdGenerator idGenerator;
    private final Clock clock;

    public ReversalService(JournalEntryRepository journalRepository,
                           JournalEntryIdGenerator idGenerator,
                           Clock clock) {
        this.journalRepository = journalRepository;
        this.idGenerator = idGenerator;
        this.clock = clock;
    }

    /** Appends a reversal entry for {@code originalEntryId} and tags the original. */
    public synchronized PostingResult reverse(String originalEntryId, ReversalCommand command) {
        // 1. Check the key BEFORE loading the original. After a first reversal the original already
        //    carries a reversedBy tag, so checking it first would make a retry fail with
        //    ENTRY_ALREADY_REVERSED instead of returning the reversal that already exists.
        Optional<JournalEntry> existing =
                journalRepository.findByIdempotencyKey(command.idempotencyKey());
        if (existing.isPresent()) {
            return PostingResult.existing(existing.get());
        }

        // 2. Load the original and refuse a second reversal (BR-13).
        JournalEntry original = journalRepository.findById(originalEntryId)
                .orElseThrow(() -> new EntryNotFoundException(originalEntryId));
        if (original.isReversed()) {
            throw new EntryAlreadyReversedException(originalEntryId);
        }

        // 3. Date it today. A reversal is a new transaction, not an edit of the past, so it must
        //    not be back-dated into an accounting period that is already closed.
        LocalDate today = LocalDate.now(clock);
        String reversalId = idGenerator.next(today);

        // 4. Flip every line. Amounts stay positive, so the reversal balances by construction.
        List<JournalLine> reversedLines = original.lines().stream()
                .map(JournalLine::flip)
                .toList();

        JournalEntry reversal = JournalEntry.posted(
                reversalId,
                original.transactionType().reversalType(),
                today,
                today,
                OffsetDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS),
                reversedLines,
                referenceWithReason(original, command),
                originalEntryId,
                command.createdBy());

        // 5. Append the reversal first, then tag the original. The other order would leave the
        //    original pointing at an entry that does not exist if the append failed.
        journalRepository.save(command.idempotencyKey(), reversal);
        original.markReversedBy(reversalId);

        return PostingResult.created(reversal);
    }

    /** Keeps the cancellation reason inside the ledger, so the audit trail needs no second system. */
    private Map<String, String> referenceWithReason(JournalEntry original, ReversalCommand command) {
        Map<String, String> reference = new LinkedHashMap<>(original.reference());
        if (command.reason() != null && !command.reason().isBlank()) {
            reference.put("reason", command.reason());
        }
        return reference;
    }
}
