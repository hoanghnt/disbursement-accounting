package com.example.disbursement.domain.model;

/** Contract status. Only an {@code APPROVED} contract may be disbursed (BR-02). */
public enum ContractStatus {
    DRAFT,
    APPROVED,
    CLOSED
}
