package com.mecapro.mes.downtime.domain.exception;

import com.mecapro.mes.execution.domain.exception.ExecutionDomainException;

public class DowntimeReasonNotActiveException extends ExecutionDomainException {

    public DowntimeReasonNotActiveException(String message) {
        super(message);
    }
}
