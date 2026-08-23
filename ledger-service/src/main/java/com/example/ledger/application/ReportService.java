package com.example.ledger.application;

import com.example.ledger.domain.exception.AccountNotFoundException;
import com.example.ledger.domain.exception.EntryNotFoundException;
import com.example.ledger.domain.model.Account;
import com.example.ledger.domain.model.JournalEntry;
import com.example.ledger.domain.model.JournalLine;
import com.example.ledger.domain.model.Money;
import com.example.ledger.domain.repository.AccountRepository;
import com.example.ledger.domain.repository.JournalEntryRepository;
import com.example.ledger.domain.service.BalanceCalculator;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Service;

/** The entire read side of the ledger: lookups, balances, trial balance. Contains no {@code save} call. */
@Service
public class ReportService {

    private final JournalEntryRepository journalRepository;
    private final AccountRepository accountRepository;
    private final BalanceCalculator balanceCalculator;
    private final Clock clock;

    public ReportService(JournalEntryRepository journalRepository,
                         AccountRepository accountRepository,
                         BalanceCalculator balanceCalculator,
                         Clock clock) {
        this.journalRepository = journalRepository;
        this.accountRepository = accountRepository;
        this.balanceCalculator = balanceCalculator;
        this.clock = clock;
    }

    /**
     * Journal entries filtered by date range and account.
     *
     * <p>The range applies to <b>booking date</b>, not value date: someone reading the ledger asks
     * "what did the books record that day", not "what took effect that day".
     */
    public PageResult<JournalEntry> findEntries(
            LocalDate from, LocalDate to, String accountNo, int page, int size) {

        // 1. Filter, then sort by id — ids are JE-yyyyMMdd-nnn, so that is also time order.
        List<JournalEntry> matched = journalRepository.findAll().stream()
                .filter(entry -> from == null || !entry.bookingDate().isBefore(from))
                .filter(entry -> to == null || !entry.bookingDate().isAfter(to))
                .filter(entry -> accountNo == null || touchesAccount(entry, accountNo))
                .sorted(Comparator.comparing(JournalEntry::journalEntryId))
                .toList();

        // 2. Take the requested page, but report the full match count.
        List<JournalEntry> content = matched.stream()
                .skip((long) page * size)
                .limit(size)
                .toList();

        return new PageResult<>(content, page, size, matched.size());
    }

    public JournalEntry findEntry(String journalEntryId) {
        return journalRepository.findById(journalEntryId)
                .orElseThrow(() -> new EntryNotFoundException(journalEntryId));
    }

    public List<AccountBalance> accountBalances() {
        List<JournalLine> allLines = linesOf(journalRepository.findAll());
        return accountRepository.findAll().stream()
                .map(account -> balanceOf(account, allLines))
                .toList();
    }

    public AccountBalance accountBalance(String accountNo) {
        Account account = accountRepository.findByNo(accountNo)
                .orElseThrow(() -> new AccountNotFoundException(accountNo));
        return balanceOf(account, linesOf(journalRepository.findAll()));
    }

    /** Trial balance as of a date. {@code balanced} coming back false means the system has a bug. */
    public TrialBalance trialBalance(LocalDate asOf) {
        LocalDate effectiveAsOf = asOf == null ? LocalDate.now(clock) : asOf;

        // 1. Take every entry booked on or before the cut-off date.
        List<JournalEntry> entries = journalRepository.findAll().stream()
                .filter(entry -> !entry.bookingDate().isAfter(effectiveAsOf))
                .toList();
        List<JournalLine> lines = linesOf(entries);

        // 2. Compute per-account totals over exactly those lines.
        List<AccountBalance> balances = accountRepository.findAll().stream()
                .map(account -> balanceOf(account, lines))
                .toList();

        // 3. The two grand totals must match, since every entry balances individually.
        Money grandTotalDebit = sum(balances, AccountBalance::totalDebit);
        Money grandTotalCredit = sum(balances, AccountBalance::totalCredit);

        return new TrialBalance(effectiveAsOf, balances, grandTotalDebit, grandTotalCredit,
                grandTotalDebit.equals(grandTotalCredit));
    }

    private AccountBalance balanceOf(Account account, List<JournalLine> lines) {
        return new AccountBalance(
                account,
                balanceCalculator.totalDebit(account, lines),
                balanceCalculator.totalCredit(account, lines),
                balanceCalculator.balanceOf(account, lines));
    }

    private static boolean touchesAccount(JournalEntry entry, String accountNo) {
        return entry.lines().stream().anyMatch(line -> line.accountNo().equals(accountNo));
    }

    private static List<JournalLine> linesOf(List<JournalEntry> entries) {
        return entries.stream().flatMap(entry -> entry.lines().stream()).toList();
    }

    private static Money sum(List<AccountBalance> balances,
                             java.util.function.Function<AccountBalance, Money> part) {
        return balances.stream()
                .map(part)
                .reduce(Money.zero(Money.VND), Money::plus);
    }
}
