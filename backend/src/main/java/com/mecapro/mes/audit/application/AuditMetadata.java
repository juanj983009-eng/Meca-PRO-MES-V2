package com.mecapro.mes.audit.application;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

public final class AuditMetadata {

    private static final int MAX_TOKEN_LENGTH = 100;

    private final Map<String, Object> values;

    private AuditMetadata(Map<String, Object> values) {
        this.values = Collections.unmodifiableMap(new LinkedHashMap<>(values));
    }

    public static AuditMetadata forMachineTransfer(
            UUID assignmentId,
            String machineCode,
            String sourceWorkstationCode,
            String targetWorkstationCode
    ) {
        Objects.requireNonNull(assignmentId, "assignmentId must not be null");
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("assignmentId", assignmentId.toString());
        map.put("machineCode", requireToken(machineCode, "machineCode"));
        map.put("sourceWorkstationCode", sourceWorkstationCode != null && !sourceWorkstationCode.isBlank()
                ? sourceWorkstationCode.trim()
                : "SIN_ASIGNACION");
        map.put("targetWorkstationCode", requireToken(targetWorkstationCode, "targetWorkstationCode"));
        return new AuditMetadata(map);
    }

    public static AuditMetadata forUserCreated(String targetUsername, List<String> assignedRoles) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("targetUsername", requireToken(targetUsername, "targetUsername"));
        map.put("assignedRoles", normalizeList(assignedRoles));
        return new AuditMetadata(map);
    }

    public static AuditMetadata forUserRolesUpdated(String targetUsername, List<String> assignedRoles) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("targetUsername", requireToken(targetUsername, "targetUsername"));
        map.put("assignedRoles", normalizeList(assignedRoles));
        return new AuditMetadata(map);
    }

    public static AuditMetadata forUserScopesUpdated(String targetUsername, List<String> scopeSummaries) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("targetUsername", requireToken(targetUsername, "targetUsername"));
        map.put("scopeSummaries", normalizeList(scopeSummaries));
        return new AuditMetadata(map);
    }

    public static AuditMetadata forUserStatusUpdated(String targetUsername, String status) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("targetUsername", requireToken(targetUsername, "targetUsername"));
        map.put("status", requireToken(status, "status"));
        return new AuditMetadata(map);
    }

    public static AuditMetadata forDeviceCredential(String deviceCode) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("deviceCode", requireToken(deviceCode, "deviceCode"));
        return new AuditMetadata(map);
    }

    public static AuditMetadata forDeviceAssigned(String deviceCode, String workstationCode) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("deviceCode", requireToken(deviceCode, "deviceCode"));
        map.put("workstationCode", requireToken(workstationCode, "workstationCode"));
        return new AuditMetadata(map);
    }

    public static AuditMetadata forResourceCode(String resourceCode) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("resourceCode", requireToken(resourceCode, "resourceCode"));
        return new AuditMetadata(map);
    }

    public static AuditMetadata forShiftStatus(String shiftCode, boolean active) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("shiftCode", requireToken(shiftCode, "shiftCode"));
        map.put("active", active);
        return new AuditMetadata(map);
    }

    public static AuditMetadata forCapabilityAssigned(
            String targetType,
            String targetCode,
            List<String> capabilityCodes
    ) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("targetType", requireToken(targetType, "targetType"));
        map.put("targetCode", requireToken(targetCode, "targetCode"));
        map.put("capabilityCodes", normalizeList(capabilityCodes));
        return new AuditMetadata(map);
    }

    public Map<String, Object> toMap() {
        return values;
    }

    public String getString(String key) {
        Object val = values.get(key);
        return val != null ? String.valueOf(val) : "";
    }

    /**
     * Validates structured token fields (codes, usernames, statuses) sourced from
     * persisted domain entities/catalogs. Rejects control characters and oversized strings.
     * Note: structural token checks do not claim to detect arbitrary secrets by content.
     */
    private static String requireToken(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(fieldName + " must not be blank");
        }
        String trimmed = value.trim();
        if (trimmed.length() > MAX_TOKEN_LENGTH) {
            throw new IllegalArgumentException(fieldName + " exceeds maximum token length of " + MAX_TOKEN_LENGTH);
        }
        for (int i = 0; i < trimmed.length(); i++) {
            if (Character.isISOControl(trimmed.charAt(i))) {
                throw new IllegalArgumentException(fieldName + " must not contain control characters");
            }
        }
        return trimmed;
    }

    private static List<String> normalizeList(List<String> items) {
        if (items == null) {
            return List.of();
        }
        return items.stream()
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }
}
