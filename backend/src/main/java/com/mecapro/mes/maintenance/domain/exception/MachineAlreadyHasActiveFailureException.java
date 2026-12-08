package com.mecapro.mes.maintenance.domain.exception;

public class MachineAlreadyHasActiveFailureException extends MaintenanceDomainException {

    public MachineAlreadyHasActiveFailureException(String message) {
        super(message);
    }
}
