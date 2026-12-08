package com.mecapro.mes.sig.domain;

/**
 * Dynamically evaluated operational status for {@link SigPpeAssignment}.
 * Includes EXPIRED when an ACTIVE assignment's expiration date has elapsed relative to the evaluation date.
 */
public enum SigPpeEffectiveStatus {
    ACTIVE,
    EXPIRED,
    RETURNED,
    REPLACED
}
