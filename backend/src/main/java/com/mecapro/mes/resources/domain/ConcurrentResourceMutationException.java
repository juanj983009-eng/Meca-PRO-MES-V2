package com.mecapro.mes.resources.domain;

public class ConcurrentResourceMutationException extends ResourceDomainException {

    public ConcurrentResourceMutationException(String message) {
        super(message);
    }
}

