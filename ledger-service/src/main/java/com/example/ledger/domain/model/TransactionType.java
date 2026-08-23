package com.example.ledger.domain.model;

public enum TransactionType {

    DISBURSEMENT {
        @Override
        public TransactionType reversalType() {
            return DISBURSEMENT_REVERSAL;
        }
    },

    DISBURSEMENT_REVERSAL {
        @Override
        public TransactionType reversalType() {
            throw new IllegalStateException("Cannot reverse an entry that is already a reversal");
        }
    };

    /** Transaction type of the reversal entry produced from this type. */
    public abstract TransactionType reversalType();
}
