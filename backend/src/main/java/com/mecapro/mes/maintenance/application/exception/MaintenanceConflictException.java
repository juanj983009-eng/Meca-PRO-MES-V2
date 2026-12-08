package com.mecapro.mes.maintenance.application.exception;

public class MaintenanceConflictException extends RuntimeException {

    public MaintenanceConflictException(String message) {
        super(message);
    }

    public MaintenanceConflictException(String message, Throwable cause) {
        super(message, cause);
    }
}
