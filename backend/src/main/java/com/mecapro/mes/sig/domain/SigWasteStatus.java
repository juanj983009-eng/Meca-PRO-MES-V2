package com.mecapro.mes.sig.domain;

/**
 * Lifecycle status for {@link SigWasteRecord}.
 * Invariants:
 * - Records start in GENERATED upon weighing/recording.
 * - Records transition to DISPOSED upon final disposal/treatment.
 * - Records transition to CANCELLED upon error correction with mandatory reason (ADR-003).
 * - Both DISPOSED and CANCELLED are terminal states.
 */
public enum SigWasteStatus {
    GENERATED,
    DISPOSED,
    CANCELLED
}
