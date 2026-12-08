package com.mecapro.mes.maintenance.domain;

final class MaintenanceDomainPreconditions {

    private MaintenanceDomainPreconditions() {
    }

    static String requireNonBlankMax(String value, String fieldName, int maxLength) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(fieldName + " must not be blank");
        }
        String trimmed = value.trim();
        if (trimmed.length() > maxLength) {
            throw new IllegalArgumentException(fieldName + " cannot exceed " + maxLength + " characters");
        }
        return trimmed;
    }

    static String requireTrimmedBetween(String value, String fieldName, int minLength, int maxLength) {
        String trimmed = requireNonBlankMax(value, fieldName, maxLength);
        if (trimmed.length() < minLength) {
            throw new IllegalArgumentException(
                    fieldName + " must be at least " + minLength + " characters"
            );
        }
        return trimmed;
    }

    static String normalizeOptionalMax(String value, String fieldName, int maxLength) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.length() > maxLength) {
            throw new IllegalArgumentException(fieldName + " cannot exceed " + maxLength + " characters");
        }
        return trimmed;
    }
}
