package com.mecapro.mes.audit.application;

import com.mecapro.mes.audit.domain.AuditAction;

import java.util.Objects;

public final class AuditSummaryFormatter {

    private static final int MAX_SUMMARY_LENGTH = 300;

    private AuditSummaryFormatter() {
    }

    public static String format(AuditAction action, AuditMetadata metadata) {
        Objects.requireNonNull(action, "action must not be null");
        Objects.requireNonNull(metadata, "metadata must not be null");

        String raw = switch (action) {
            case MACHINE_TRANSFERRED -> String.format(
                    "Traslado de máquina %s de %s a %s",
                    metadata.getString("machineCode"),
                    metadata.getString("sourceWorkstationCode"),
                    metadata.getString("targetWorkstationCode")
            );
            case MACHINE_CREATED -> String.format("Creación de máquina %s", metadata.getString("resourceCode"));
            case MACHINE_CAPABILITIES_UPDATED -> String.format(
                    "Actualización de capacidades de máquina %s",
                    metadata.getString("targetCode")
            );
            case WORKSTATION_CREATED -> String.format("Creación de estación %s", metadata.getString("resourceCode"));
            case WORKSTATION_CAPABILITIES_UPDATED -> String.format(
                    "Actualización de capacidades de estación %s",
                    metadata.getString("targetCode")
            );
            case PLANT_CREATED -> String.format("Creación de planta %s", metadata.getString("resourceCode"));
            case AREA_CREATED -> String.format("Creación de área %s", metadata.getString("resourceCode"));
            case SHIFT_CREATED -> String.format("Creación de turno %s", metadata.getString("resourceCode"));
            case SHIFT_STATUS_UPDATED -> String.format(
                    "Cambio de estado de turno %s",
                    metadata.getString("shiftCode")
            );
            case DEVICE_PROVISIONED -> String.format("Aprovisionamiento de terminal %s", metadata.getString("deviceCode"));
            case DEVICE_TOKEN_ROTATED -> String.format("Rotación de token de terminal %s", metadata.getString("deviceCode"));
            case DEVICE_TOKEN_REVOKED -> String.format("Revocación de token de terminal %s", metadata.getString("deviceCode"));
            case DEVICE_ASSIGNED -> String.format(
                    "Asignación de terminal %s a estación %s",
                    metadata.getString("deviceCode"),
                    metadata.getString("workstationCode")
            );
            case USER_CREATED -> String.format("Creación de usuario %s", metadata.getString("targetUsername"));
            case USER_ROLES_UPDATED -> String.format(
                    "Actualización de roles para usuario %s",
                    metadata.getString("targetUsername")
            );
            case USER_SCOPES_UPDATED -> String.format(
                    "Actualización de alcances para usuario %s",
                    metadata.getString("targetUsername")
            );
            case USER_STATUS_UPDATED -> String.format(
                    "Cambio de estado de usuario %s a %s",
                    metadata.getString("targetUsername"),
                    metadata.getString("status")
            );
        };

        return raw.length() <= MAX_SUMMARY_LENGTH ? raw : raw.substring(0, MAX_SUMMARY_LENGTH);
    }
}
