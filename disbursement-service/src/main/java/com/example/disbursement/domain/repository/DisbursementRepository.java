package com.example.disbursement.domain.repository;

import com.example.disbursement.domain.model.DisbursementRequest;
import java.util.List;
import java.util.Optional;

public interface DisbursementRepository {

    void save(DisbursementRequest request);

    Optional<DisbursementRequest> findById(String disbursementId);

    List<DisbursementRequest> findAll();
}
