package com.example.disbursement.infrastructure.memory;

import com.example.disbursement.domain.model.DisbursementRequest;
import com.example.disbursement.domain.repository.DisbursementRepository;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public class InMemoryDisbursementRepository implements DisbursementRepository {

    private final Map<String, DisbursementRequest> byId = new ConcurrentHashMap<>();

    @Override
    public void save(DisbursementRequest request) {
        byId.put(request.disbursementId(), request);
    }

    @Override
    public Optional<DisbursementRequest> findById(String disbursementId) {
        return disbursementId == null ? Optional.empty() : Optional.ofNullable(byId.get(disbursementId));
    }

    /** Ids look like DR-yyyy-nnnn, so sorting by id is also sorting by creation order. */
    @Override
    public List<DisbursementRequest> findAll() {
        return byId.values().stream()
                .sorted(Comparator.comparing(DisbursementRequest::disbursementId))
                .toList();
    }
}
