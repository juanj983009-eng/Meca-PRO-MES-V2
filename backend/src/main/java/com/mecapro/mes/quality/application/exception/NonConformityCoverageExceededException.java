package com.mecapro.mes.quality.application.exception;

public class NonConformityCoverageExceededException extends RuntimeException {
    public NonConformityCoverageExceededException(String message) {
        super(message);
    }
}
