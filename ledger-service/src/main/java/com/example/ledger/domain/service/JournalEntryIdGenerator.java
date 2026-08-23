package com.example.ledger.domain.service;

import java.time.LocalDate;

/**
 * Generates journal entry ids. The <b>ledger</b> owns them; they are never taken from a request.
 *
 * <p>An interface in the domain layer for the same reason as the repositories: application code may
 * only depend inwards. The daily-sequence implementation lives in infrastructure.
 */
public interface JournalEntryIdGenerator {

    /** Next id for the given booking date, formatted {@code JE-yyyyMMdd-nnn}. */
    String next(LocalDate bookingDate);
}
