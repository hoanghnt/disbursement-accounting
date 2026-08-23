package com.example.disbursement.domain.service;

import com.example.disbursement.domain.model.ReceivingAccount;
import java.util.Optional;

/**
 * Outbound port for looking up a receiving account — in practice, a call to the ledger.
 *
 * <p>Declared in the domain layer so the validator can keep all six checks of contract doc 03 §2.3
 * in order while knowing nothing about HTTP. The lookup only runs once the first five checks pass,
 * so a bad contract costs no network call.
 */
public interface ReceivingAccountLookup {

    Optional<ReceivingAccount> find(String accountNo);
}
