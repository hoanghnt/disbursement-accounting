package com.example.ledger.domain.exception;

public class EntryNotFoundException extends LedgerDomainException {

    private final String journalEntryId;

    public EntryNotFoundException(String journalEntryId) {
        super("Journal entry not found: " + journalEntryId);
        this.journalEntryId = journalEntryId;
    }

    public String journalEntryId() {
        return journalEntryId;
    }

    @Override
    public String code() {
        return "ENTRY_NOT_FOUND";
    }
}
