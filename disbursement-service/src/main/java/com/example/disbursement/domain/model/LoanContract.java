package com.example.disbursement.domain.model;

import java.util.Objects;

/**
 * A loan contract — the signed credit agreement, carrying the customer's borrowing limit.
 *
 * <p>Seed data: this system neither creates nor approves contracts. The only mutable field is
 * {@code disbursed}, because a contract is disbursed once — and reopened if the entry is reversed.
 */
public final class LoanContract {

    private final String contractNo;
    private final String customerName;
    private final String customerAccountNo;
    private final Money limitAmount;
    private final ContractStatus status;

    private volatile boolean disbursed;

    public LoanContract(String contractNo, String customerName, String customerAccountNo,
                        Money limitAmount, ContractStatus status, boolean disbursed) {
        this.contractNo = Objects.requireNonNull(contractNo, "Contract number must not be null");
        this.customerName = Objects.requireNonNull(customerName, "Customer name must not be null");
        this.customerAccountNo =
                Objects.requireNonNull(customerAccountNo, "Receiving account must not be null");
        this.limitAmount = Objects.requireNonNull(limitAmount, "Limit amount must not be null");
        this.status = Objects.requireNonNull(status, "Contract status must not be null");
        this.disbursed = disbursed;
    }

    public boolean isApproved() {
        return status == ContractStatus.APPROVED;
    }

    public void markDisbursed() {
        this.disbursed = true;
    }

    /** Reopens the contract after its entry was reversed, allowing a new request. */
    public void reopen() {
        this.disbursed = false;
    }

    public String contractNo() {
        return contractNo;
    }

    public String customerName() {
        return customerName;
    }

    public String customerAccountNo() {
        return customerAccountNo;
    }

    public Money limitAmount() {
        return limitAmount;
    }

    public ContractStatus status() {
        return status;
    }

    public boolean isDisbursed() {
        return disbursed;
    }

    @Override
    public String toString() {
        return "LoanContract[%s %s limit %s %s%s]".formatted(
                contractNo, customerName, limitAmount, status, disbursed ? " disbursed" : "");
    }
}
