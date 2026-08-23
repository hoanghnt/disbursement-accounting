package com.example.ledger.infrastructure.seed;

import com.example.ledger.domain.model.Account;
import com.example.ledger.domain.model.AccountSource;
import com.example.ledger.domain.model.AccountStatus;
import com.example.ledger.domain.model.AccountType;
import com.example.ledger.domain.model.AccountingRule;
import com.example.ledger.domain.model.AmountSource;
import com.example.ledger.domain.model.EntrySide;
import com.example.ledger.domain.model.Money;
import com.example.ledger.domain.model.NormalBalance;
import com.example.ledger.domain.model.TransactionType;
import com.example.ledger.domain.repository.AccountRepository;
import com.example.ledger.domain.repository.AccountingRuleRepository;
import com.example.ledger.domain.repository.JournalEntryRepository;
import com.example.ledger.domain.service.BalanceCalculator;
import com.example.ledger.domain.service.JournalBuilder;
import com.example.ledger.infrastructure.memory.InMemoryAccountRepository;
import com.example.ledger.infrastructure.memory.InMemoryAccountingRuleRepository;
import com.example.ledger.infrastructure.memory.InMemoryJournalEntryRepository;
import java.time.Clock;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Seed data and bean wiring for the ledger.
 *
 * <p>The only place that knows the data lives in memory. Business classes take repository
 * interfaces, so moving to a database means a new implementation plus a few {@code @Bean} edits here.
 */
@Configuration
public class SeedDataLoader {

    /** Chart of accounts per contract doc 03 §1.9. */
    public static final List<Account> SEED_ACCOUNTS = List.of(
            new Account("2111-0001", "Customer loans",
                    AccountType.ASSET, NormalBalance.DEBIT, AccountStatus.ACTIVE, Money.VND),
            new Account("4211-0001", "Customer deposit — Nguyễn Văn A",
                    AccountType.LIABILITY, NormalBalance.CREDIT, AccountStatus.ACTIVE, Money.VND),
            new Account("4211-0002", "Customer deposit — Trần Thị B",
                    AccountType.LIABILITY, NormalBalance.CREDIT, AccountStatus.ACTIVE, Money.VND),
            new Account("4211-0003", "Customer deposit — Lê Văn C",
                    AccountType.LIABILITY, NormalBalance.CREDIT, AccountStatus.ACTIVE, Money.VND),
            new Account("7010-0001", "Service fee income",
                    AccountType.REVENUE, NormalBalance.CREDIT, AccountStatus.ACTIVE, Money.VND),
            new Account("5191-0001", "Suspense account",
                    AccountType.ASSET, NormalBalance.DEBIT, AccountStatus.ACTIVE, Money.VND));

    /** Accounting rule table per contract doc 03 §1.10. Adding a transaction type means adding rows here. */
    public static final List<AccountingRule> SEED_RULES = List.of(
            new AccountingRule(TransactionType.DISBURSEMENT, 1, EntrySide.DEBIT,
                    AccountSource.FIXED, "2111-0001", AmountSource.AMOUNT),
            new AccountingRule(TransactionType.DISBURSEMENT, 2, EntrySide.CREDIT,
                    AccountSource.FROM_REQUEST, "customerAccountNo", AmountSource.AMOUNT));

    @Bean
    public Clock clock() {
        return Clock.systemDefaultZone();
    }

    @Bean
    public AccountRepository accountRepository() {
        return new InMemoryAccountRepository(SEED_ACCOUNTS);
    }

    @Bean
    public AccountingRuleRepository accountingRuleRepository() {
        return new InMemoryAccountingRuleRepository(SEED_RULES);
    }

    @Bean
    public JournalEntryRepository journalEntryRepository() {
        return new InMemoryJournalEntryRepository();
    }

    @Bean
    public JournalBuilder journalBuilder(AccountingRuleRepository ruleRepository,
                                         AccountRepository accountRepository,
                                         Clock clock) {
        return new JournalBuilder(ruleRepository, accountRepository, clock);
    }

    @Bean
    public BalanceCalculator balanceCalculator() {
        return new BalanceCalculator();
    }
}
