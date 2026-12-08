package com.mecapro.mes.maintenance.infrastructure.persistence;

import com.mecapro.mes.maintenance.domain.FailureReport;
import com.mecapro.mes.maintenance.domain.MachineRelease;
import com.mecapro.mes.maintenance.domain.MaintenanceIntervention;
import org.springframework.stereotype.Component;

@Component
public class MaintenancePersistenceMapper {

    public FailureReportJpaEntity toJpaEntity(FailureReport domain) {
        return toJpaEntity(domain, null);
    }

    public FailureReportJpaEntity toJpaEntity(FailureReport domain, Long version) {
        return new FailureReportJpaEntity(
                domain.getId(),
                domain.getCompanyId(),
                domain.getPlantId(),
                domain.getAreaId(),
                domain.getWorkstationId(),
                domain.getMachineId(),
                domain.getOperationExecutionId(),
                domain.getDowntimeEventId(),
                domain.getCode(),
                domain.getSymptomDescription(),
                domain.getCategory(),
                domain.getSeverity(),
                domain.getStatus(),
                domain.isRequiresMachineBlocking(),
                domain.getReportedAt(),
                domain.getReportedByUserId(),
                domain.getReportedByWorkerId(),
                domain.getAcknowledgedAt(),
                domain.getAcknowledgedByUserId(),
                domain.getAssignedToWorkerId(),
                domain.getAssignedAt(),
                domain.getAssignedByUserId(),
                domain.getResolvedAt(),
                domain.getResolvedByUserId(),
                domain.getClosedAt(),
                domain.getClosedByUserId(),
                domain.getCancellationReason(),
                domain.getCancelledAt(),
                domain.getCancelledByUserId(),
                domain.getCreatedAt(),
                domain.getUpdatedAt(),
                version
        );
    }

    public FailureReport toDomain(FailureReportJpaEntity jpa) {
        return FailureReport.rehydrate(
                jpa.getId(),
                jpa.getCompanyId(),
                jpa.getPlantId(),
                jpa.getAreaId(),
                jpa.getWorkstationId(),
                jpa.getMachineId(),
                jpa.getOperationExecutionId(),
                jpa.getDowntimeEventId(),
                jpa.getCode(),
                jpa.getSymptomDescription(),
                jpa.getCategory(),
                jpa.getSeverity(),
                jpa.getStatus(),
                jpa.isRequiresMachineBlocking(),
                jpa.getReportedAt(),
                jpa.getReportedByUserId(),
                jpa.getReportedByWorkerId(),
                jpa.getAcknowledgedAt(),
                jpa.getAcknowledgedByUserId(),
                jpa.getAssignedToWorkerId(),
                jpa.getAssignedAt(),
                jpa.getAssignedByUserId(),
                jpa.getResolvedAt(),
                jpa.getResolvedByUserId(),
                jpa.getClosedAt(),
                jpa.getClosedByUserId(),
                jpa.getCancellationReason(),
                jpa.getCancelledAt(),
                jpa.getCancelledByUserId(),
                jpa.getCreatedAt(),
                jpa.getUpdatedAt(),
                jpa.getVersion() != null ? jpa.getVersion() : 0L
        );
    }

    public MaintenanceInterventionJpaEntity toJpaEntity(MaintenanceIntervention domain) {
        return toJpaEntity(domain, null);
    }

    public MaintenanceInterventionJpaEntity toJpaEntity(MaintenanceIntervention domain, Long version) {
        return new MaintenanceInterventionJpaEntity(
                domain.getId(),
                domain.getFailureReportId(),
                domain.getMachineId(),
                domain.getTechnicianWorkerId(),
                domain.getTechnicianUserId(),
                domain.getStartedAt(),
                domain.getEndedAt(),
                domain.getDiagnosis(),
                domain.getActionsPerformed(),
                domain.getObservations(),
                domain.getResult(),
                domain.getCreatedAt(),
                domain.getUpdatedAt(),
                version
        );
    }

    public MaintenanceIntervention toDomain(MaintenanceInterventionJpaEntity jpa) {
        return MaintenanceIntervention.rehydrate(
                jpa.getId(),
                jpa.getFailureReportId(),
                jpa.getMachineId(),
                jpa.getTechnicianWorkerId(),
                jpa.getTechnicianUserId(),
                jpa.getStartedAt(),
                jpa.getEndedAt(),
                jpa.getDiagnosis(),
                jpa.getActionsPerformed(),
                jpa.getObservations(),
                jpa.getResult(),
                jpa.getCreatedAt(),
                jpa.getUpdatedAt(),
                jpa.getVersion() != null ? jpa.getVersion() : 0L
        );
    }

    public MachineReleaseJpaEntity toJpaEntity(MachineRelease domain) {
        return toJpaEntity(domain, null);
    }

    public MachineReleaseJpaEntity toJpaEntity(MachineRelease domain, Long version) {
        return new MachineReleaseJpaEntity(
                domain.getId(),
                domain.getFailureReportId(),
                domain.getMachineId(),
                domain.getReleasedByUserId(),
                domain.getReleasedAt(),
                domain.getVerificationNotes(),
                domain.getObservations(),
                domain.getCreatedAt(),
                domain.getUpdatedAt(),
                version
        );
    }

    public MachineRelease toDomain(MachineReleaseJpaEntity jpa) {
        return MachineRelease.rehydrate(
                jpa.getId(),
                jpa.getFailureReportId(),
                jpa.getMachineId(),
                jpa.getReleasedByUserId(),
                jpa.getReleasedAt(),
                jpa.getVerificationNotes(),
                jpa.getObservations(),
                jpa.getCreatedAt(),
                jpa.getUpdatedAt(),
                jpa.getVersion() != null ? jpa.getVersion() : 0L
        );
    }
}
