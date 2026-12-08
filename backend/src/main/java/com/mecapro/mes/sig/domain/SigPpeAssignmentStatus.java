package com.mecapro.mes.sig.domain;

/**
 * Persisted lifecycle status for {@link SigPpeAssignment}.
 * Note: EXPIRED is not a persisted status; it is evaluated dynamically via effectiveStatus.
 */
public enum SigPpeAssignmentStatus {
    ACTIVE,
    RETURNED,
    REPLACED
}
