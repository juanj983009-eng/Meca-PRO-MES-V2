package com.mecapro.mes.maintenance.api.dto;

import com.mecapro.mes.maintenance.domain.InterventionResult;
import com.mecapro.mes.maintenance.domain.MaintenanceIntervention;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record MaintenanceInterventionResponse(
        UUID id,
        UUID failureReportId,
        UUID machineId,
        UUID technicianWorkerId,
        UUID technicianUserId,
        Instant startedAt,
        Instant endedAt,
        String diagnosis,
        String actionsPerformed,
        String observations,
        InterventionResult result,
        String technicianWorkerDisplay
) {
    public static MaintenanceInterventionResponse fromDomain(MaintenanceIntervention intervention) {
        return fromDomain(intervention, Map.of());
    }

    public static MaintenanceInterventionResponse fromDomain(
            MaintenanceIntervention intervention,
            Map<UUID, String> workerDisplays) {
        return new MaintenanceInterventionResponse(
                intervention.getId(),
                intervention.getFailureReportId(),
                intervention.getMachineId(),
                intervention.getTechnicianWorkerId(),
                intervention.getTechnicianUserId(),
                intervention.getStartedAt(),
                intervention.getEndedAt(),
                intervention.getDiagnosis(),
                intervention.getActionsPerformed(),
                intervention.getObservations(),
                intervention.getResult(),
                intervention.getTechnicianWorkerId() != null
                        ? workerDisplays.get(intervention.getTechnicianWorkerId())
                        : null
        );
    }
}
