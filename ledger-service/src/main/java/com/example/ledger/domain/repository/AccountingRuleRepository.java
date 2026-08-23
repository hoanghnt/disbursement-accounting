package com.example.ledger.domain.repository;

import com.example.ledger.domain.model.AccountingRule;
import com.example.ledger.domain.model.TransactionType;
import java.util.List;

public interface AccountingRuleRepository {

    /** Rule rows for one transaction type. An empty list means that type is not configured. */
    List<AccountingRule> findByTransactionType(TransactionType transactionType);
}
