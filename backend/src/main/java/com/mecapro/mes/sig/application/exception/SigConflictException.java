package com.mecapro.mes.sig.application.exception;

public class SigConflictException extends RuntimeException {
    public SigConflictException(String message) {
        super(message);
    }

    public SigConflictException(String message, Throwable cause) {
        super(message, cause);
    }
}
