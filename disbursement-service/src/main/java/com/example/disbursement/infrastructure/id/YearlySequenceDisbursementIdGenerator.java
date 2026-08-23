package com.example.disbursement.infrastructure.id;

import com.example.disbursement.domain.service.DisbursementIdGenerator;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.stereotype.Component;

/** Generates {@code DR-yyyy-nnnn}; the sequence restarts each year. */
@Component
public class YearlySequenceDisbursementIdGenerator implements DisbursementIdGenerator {

    private final Map<Integer, AtomicInteger> sequenceByYear = new ConcurrentHashMap<>();
    private final Clock clock;

    public YearlySequenceDisbursementIdGenerator(Clock clock) {
        this.clock = clock;
    }

    @Override
    public String next() {
        int year = LocalDate.now(clock).getYear();
        int sequence = sequenceByYear
                .computeIfAbsent(year, ignored -> new AtomicInteger())
                .incrementAndGet();
        return "DR-%d-%04d".formatted(year, sequence);
    }
}
