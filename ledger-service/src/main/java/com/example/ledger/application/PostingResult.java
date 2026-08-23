package com.example.ledger.application;

import com.example.ledger.domain.model.JournalEntry;

/**
 * Result of one posting, saying whether the entry was just created or already existed.
 *
 * <p>{@code created} is what the api layer turns into 201 versus 200. Telling those apart is how the
 * duplicate guard proves it actually ran instead of quietly swallowing the call.
 */
public record PostingResult(JournalEntry entry, boolean created) {

    public static PostingResult created(JournalEntry entry) {
        return new PostingResult(entry, true);
    }

    public static PostingResult existing(JournalEntry entry) {
        return new PostingResult(entry, false);
    }
}
