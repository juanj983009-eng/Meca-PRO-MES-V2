package com.mecapro.mes.downtime.domain.exception;

import com.mecapro.mes.execution.domain.exception.ExecutionDomainException;

public class ActiveDowntimeAlreadyExistsException extends ExecutionDomainException {

    public ActiveDowntimeAlreadyExistsException(String message) {
        super(message);
    }
}
