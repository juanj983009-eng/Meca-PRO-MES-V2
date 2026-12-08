package com.mecapro.mes.maintenance.api.dto;

import java.util.UUID;

public record MaintenanceTechnicianDto(
        UUID id,
        String employeeCode,
        String firstName,
        String lastName,
        boolean active
) {
}
