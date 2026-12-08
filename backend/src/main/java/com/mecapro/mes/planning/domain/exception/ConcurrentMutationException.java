package com.mecapro.mes.planning.domain.exception;

public class ConcurrentMutationException extends PlanningDomainException {
    public ConcurrentMutationException(String message) {
        super(message);
    }

    public ConcurrentMutationException(String message, Throwable cause) {
        super(message, cause);
    }
}
