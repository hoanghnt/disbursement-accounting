package com.example.ledger.infrastructure.memory;

import com.example.ledger.domain.model.Account;
import com.example.ledger.domain.repository.AccountRepository;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Chart of accounts in memory, reloaded on every start.
 *
 * <p>Carries no Spring annotation on purpose: it is registered as a bean in the config layer, so
 * domain tests can reuse the real implementation without starting a Spring context.
 */
public class InMemoryAccountRepository implements AccountRepository {

    private final Map<String, Account> byAccountNo = new ConcurrentHashMap<>();

    public InMemoryAccountRepository(Collection<Account> accounts) {
        accounts.forEach(account -> byAccountNo.put(account.accountNo(), account));
    }

    @Override
    public Optional<Account> findByNo(String accountNo) {
        return Optional.ofNullable(byAccountNo.get(accountNo));
    }

    @Override
    public List<Account> findAll() {
        return byAccountNo.values().stream()
                .sorted(Comparator.comparing(Account::accountNo))
                .toList();
    }
}
