package com.example.ledger.infrastructure.memory;

import static java.util.stream.Collectors.groupingBy;

import com.example.ledger.domain.model.AccountingRule;
import com.example.ledger.domain.model.TransactionType;
import com.example.ledger.domain.repository.AccountingRuleRepository;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Accounting rule table in memory.
 *
 * <p>Rules arrive through the constructor rather than being hard-coded here, so a test can build a
 * completely different rule set without touching production code.
 */
public class InMemoryAccountingRuleRepository implements AccountingRuleRepository {

    private final Map<TransactionType, List<AccountingRule>> byTransactionType;

    public InMemoryAccountingRuleRepository(Collection<AccountingRule> rules) {
        this.byTransactionType = Map.copyOf(
                rules.stream().collect(groupingBy(AccountingRule::transactionType)));
    }

    @Override
    public List<AccountingRule> findByTransactionType(TransactionType transactionType) {
        return byTransactionType.getOrDefault(transactionType, List.of());
    }
}
