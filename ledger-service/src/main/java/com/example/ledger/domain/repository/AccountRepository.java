package com.example.ledger.domain.repository;

import com.example.ledger.domain.model.Account;
import java.util.List;
import java.util.Optional;

/**
 * Interface in the domain layer, implementation in infrastructure. That inversion is what lets the
 * store move from memory to a database without touching a line of business logic.
 */
public interface AccountRepository {

    Optional<Account> findByNo(String accountNo);

    List<Account> findAll();
}
