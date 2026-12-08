package com.mecapro.mes.planning.domain.exception;

public class PlanningDomainException extends RuntimeException {
    public PlanningDomainException(String message) {
        super(message);
    }

    public PlanningDomainException(String message, Throwable cause) {
        super(message, cause);
    }
}
