package com.example.disbursement.infrastructure.memory;

import com.example.disbursement.domain.model.LoanContract;
import com.example.disbursement.domain.repository.LoanContractRepository;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public class InMemoryLoanContractRepository implements LoanContractRepository {

    private final Map<String, LoanContract> byContractNo = new ConcurrentHashMap<>();

    public InMemoryLoanContractRepository(Collection<LoanContract> contracts) {
        contracts.forEach(contract -> byContractNo.put(contract.contractNo(), contract));
    }

    @Override
    public Optional<LoanContract> findByNo(String contractNo) {
        return contractNo == null ? Optional.empty() : Optional.ofNullable(byContractNo.get(contractNo));
    }

    @Override
    public List<LoanContract> findAll() {
        return byContractNo.values().stream()
                .sorted(Comparator.comparing(LoanContract::contractNo))
                .toList();
    }

    @Override
    public void save(LoanContract contract) {
        byContractNo.put(contract.contractNo(), contract);
    }
}
