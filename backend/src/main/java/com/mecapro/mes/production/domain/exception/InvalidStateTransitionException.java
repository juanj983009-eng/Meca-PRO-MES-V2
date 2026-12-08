package com.mecapro.mes.production.domain.exception;

public class InvalidStateTransitionException extends ProductionDomainException {

    public InvalidStateTransitionException(String message) {
        super(message);
    }
}
