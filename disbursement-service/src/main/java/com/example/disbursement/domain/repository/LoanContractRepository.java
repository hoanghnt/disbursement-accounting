package com.example.disbursement.domain.repository;

import com.example.disbursement.domain.model.LoanContract;
import java.util.List;
import java.util.Optional;

/** Interface in the domain layer, in-memory implementation in infrastructure. */
public interface LoanContractRepository {

    Optional<LoanContract> findByNo(String contractNo);

    List<LoanContract> findAll();

    /**
     * Persists a contract after its disbursed flag changed.
     *
     * <p>Nearly a no-op for the in-memory implementation, since the object is already in the map,
     * but kept as an explicit step so a move to a database does not have to hunt for mutations that
     * were never written back.
     */
    void save(LoanContract contract);
}
