package com.mecapro.mes.sig.application.exception;

public class SigValidationException extends RuntimeException {
    public SigValidationException(String message) {
        super(message);
    }
}
