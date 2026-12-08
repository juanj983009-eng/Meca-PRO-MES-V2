package com.mecapro.mes.downtime.domain.exception;

import com.mecapro.mes.execution.domain.exception.ExecutionDomainException;

public class NoActiveDowntimeException extends ExecutionDomainException {

    public NoActiveDowntimeException(String message) {
        super(message);
    }
}
