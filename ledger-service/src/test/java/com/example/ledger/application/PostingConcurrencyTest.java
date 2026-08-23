package com.example.ledger.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.ledger.domain.model.Money;
import com.example.ledger.domain.model.PostingCommand;
import com.example.ledger.domain.model.TransactionType;
import com.example.ledger.domain.service.JournalBuilder;
import com.example.ledger.infrastructure.id.DailySequenceJournalEntryIdGenerator;
import com.example.ledger.infrastructure.memory.InMemoryAccountRepository;
import com.example.ledger.infrastructure.memory.InMemoryAccountingRuleRepository;
import com.example.ledger.infrastructure.memory.InMemoryJournalEntryRepository;
import com.example.ledger.infrastructure.seed.SeedDataLoader;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** The duplicate guard under thread pressure — real components wired directly, no Spring needed. */
class PostingConcurrencyTest {

    private static final int THREADS = 10;

    @Test
    @DisplayName("LP-04 — 10 threads calling with the same key write exactly 1 entry (BR-11)")
    void LP_04_concurrentPostingsWithSameKeyWriteOneEntry() throws Exception {
        InMemoryJournalEntryRepository journalRepository = new InMemoryJournalEntryRepository();
        PostingService postingService = new PostingService(
                journalRepository,
                new JournalBuilder(
                        new InMemoryAccountingRuleRepository(SeedDataLoader.SEED_RULES),
                        new InMemoryAccountRepository(SeedDataLoader.SEED_ACCOUNTS),
                        Clock.systemDefaultZone()),
                new DailySequenceJournalEntryIdGenerator());

        PostingCommand command = new PostingCommand(
                "DR-2026-0001", TransactionType.DISBURSEMENT, LocalDate.now(), LocalDate.now(),
                Money.vnd(100_000_000L), "4211-0001",
                Map.of("contractNo", "KU-2026-0007"), "checker01");

        // All threads wait on one latch and start together, so they genuinely collide instead of
        // running back to back because later threads were slow to spin up.
        CountDownLatch startSignal = new CountDownLatch(1);
        List<Future<PostingResult>> futures = new ArrayList<>();

        try (ExecutorService pool = Executors.newFixedThreadPool(THREADS)) {
            for (int i = 0; i < THREADS; i++) {
                futures.add(pool.submit(() -> {
                    startSignal.await();
                    return postingService.post(command);
                }));
            }
            startSignal.countDown();
        }

        List<PostingResult> results = new ArrayList<>();
        for (Future<PostingResult> future : futures) {
            results.add(future.get());
        }

        assertThat(journalRepository.findAll()).hasSize(1);
        assertThat(results).filteredOn(PostingResult::created).hasSize(1);
        assertThat(results).extracting(result -> result.entry().journalEntryId())
                .containsOnly(journalRepository.findAll().getFirst().journalEntryId());
    }
}
