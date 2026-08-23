package com.example.ledger.domain.exception;

/** An entry may be reversed exactly once (BR-13). */
public class EntryAlreadyReversedException extends LedgerDomainException {

    private final String journalEntryId;

    public EntryAlreadyReversedException(String journalEntryId) {
        super("Journal entry " + journalEntryId + " has already been reversed");
        this.journalEntryId = journalEntryId;
    }

    public String journalEntryId() {
        return journalEntryId;
    }

    @Override
    public String code() {
        return "ENTRY_ALREADY_REVERSED";
    }
}
