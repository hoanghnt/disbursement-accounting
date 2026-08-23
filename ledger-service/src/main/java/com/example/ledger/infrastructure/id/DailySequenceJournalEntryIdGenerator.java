package com.example.ledger.infrastructure.id;

import com.example.ledger.domain.service.JournalEntryIdGenerator;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.stereotype.Component;

/** Generates {@code JE-yyyyMMdd-nnn}; the sequence restarts on each booking date. */
@Component
public class DailySequenceJournalEntryIdGenerator implements JournalEntryIdGenerator {

    private static final DateTimeFormatter DATE_PART = DateTimeFormatter.BASIC_ISO_DATE;

    private final Map<LocalDate, AtomicInteger> sequenceByDate = new ConcurrentHashMap<>();

    @Override
    public String next(LocalDate bookingDate) {
        int sequence = sequenceByDate
                .computeIfAbsent(bookingDate, date -> new AtomicInteger())
                .incrementAndGet();
        return "JE-%s-%03d".formatted(bookingDate.format(DATE_PART), sequence);
    }
}
