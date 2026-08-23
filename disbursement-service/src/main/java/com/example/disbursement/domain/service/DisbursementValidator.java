package com.example.disbursement.domain.service;

import com.example.disbursement.domain.exception.AccountInactiveException;
import com.example.disbursement.domain.exception.AccountNotFoundException;
import com.example.disbursement.domain.exception.AmountExceedsLimitException;
import com.example.disbursement.domain.exception.ContractAlreadyDisbursedException;
import com.example.disbursement.domain.exception.ContractNotApprovedException;
import com.example.disbursement.domain.exception.ContractNotFoundException;
import com.example.disbursement.domain.exception.InvalidAmountException;
import com.example.disbursement.domain.model.LoanContract;
import com.example.disbursement.domain.model.NewDisbursementCommand;
import com.example.disbursement.domain.model.ReceivingAccount;
import com.example.disbursement.domain.repository.LoanContractRepository;
import java.util.Objects;

/** The six checks a new disbursement request must pass, BR-01 through BR-06. */
public class DisbursementValidator {

    private final LoanContractRepository contractRepository;
    private final ReceivingAccountLookup accountLookup;

    public DisbursementValidator(LoanContractRepository contractRepository,
                                 ReceivingAccountLookup accountLookup) {
        this.contractRepository = Objects.requireNonNull(contractRepository);
        this.accountLookup = Objects.requireNonNull(accountLookup);
    }

    /**
     * Runs the six checks and returns the valid contract for the caller to build a request from.
     *
     * <p>The order of the steps is part of the API contract (contract doc 03 §2.3), not arbitrary.
     *
     * @throws com.example.disbursement.domain.exception.DisbursementDomainException when one of
     *         BR-01 through BR-06 is violated
     */
    public LoanContract validate(NewDisbursementCommand command) {
        // 1. The contract must exist (BR-01).
        LoanContract contract = contractRepository.findByNo(command.contractNo())
                .orElseThrow(() -> new ContractNotFoundException(command.contractNo()));

        // 2. The contract must be approved (BR-02).
        if (!contract.isApproved()) {
            throw new ContractNotApprovedException(contract.contractNo(), contract.status());
        }

        // 3. A contract may be disbursed only once (BR-03).
        if (contract.isDisbursed()) {
            throw new ContractAlreadyDisbursedException(contract.contractNo());
        }

        // 4. The amount must be positive (BR-04).
        if (!command.amount().isPositive()) {
            throw new InvalidAmountException(
                    "Disbursement amount must be greater than 0, got " + command.amount());
        }

        // 5. The amount must not exceed the contract limit (BR-05).
        if (command.amount().isGreaterThan(contract.limitAmount())) {
            throw new AmountExceedsLimitException(command.amount(), contract.limitAmount());
        }

        // 6. The receiving account must exist and be active (BR-06). This is the only step that
        //    calls the network, so it goes last; the ledger re-checks it again at posting time.
        ReceivingAccount account = accountLookup.find(command.customerAccountNo())
                .orElseThrow(() -> new AccountNotFoundException(command.customerAccountNo()));
        if (!account.active()) {
            throw new AccountInactiveException(command.customerAccountNo());
        }

        return contract;
    }
}
