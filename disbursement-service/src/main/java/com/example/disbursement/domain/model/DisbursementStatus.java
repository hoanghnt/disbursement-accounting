package com.example.disbursement.domain.model;

import com.example.disbursement.domain.exception.InvalidStateTransitionException;
import java.util.Set;

/**
 * State machine of a disbursement request — each state knows where it may go next.
 *
 * <p>There is no {@code DRAFT}: requests are created straight into {@code PENDING}.
 */
public enum DisbursementStatus {

    PENDING {
        @Override
        public Set<DisbursementStatus> next() {
            return Set.of(APPROVED, REJECTED);
        }
    },

    APPROVED {
        @Override
        public Set<DisbursementStatus> next() {
            return Set.of(POSTING);
        }
    },

    POSTING {
        @Override
        public Set<DisbursementStatus> next() {
            // POSTING can move to itself, and that is deliberate. Disbursement and ledger are
            // separate processes: on a timeout the ledger MAY already have posted. Retrying is
            // therefore a legal transition, while marking FAILED would report failure for money
            // that could be on the books (BR-10).
            return Set.of(POSTED, FAILED, POSTING);
        }
    },

    POSTED {
        @Override
        public Set<DisbursementStatus> next() {
            return Set.of(REVERSED);
        }
    },

    FAILED {
        @Override
        public Set<DisbursementStatus> next() {
            return Set.of();
        }
    },

    REJECTED {
        @Override
        public Set<DisbursementStatus> next() {
            return Set.of();
        }
    },

    REVERSED {
        @Override
        public Set<DisbursementStatus> next() {
            return Set.of();
        }
    };

    public abstract Set<DisbursementStatus> next();

    public void assertCanMoveTo(DisbursementStatus target) {
        if (!next().contains(target)) {
            throw new InvalidStateTransitionException(this, target);
        }
    }

    public boolean isTerminal() {
        return next().isEmpty();
    }
}
