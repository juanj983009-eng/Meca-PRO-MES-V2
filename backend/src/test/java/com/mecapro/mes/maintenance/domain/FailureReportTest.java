package com.mecapro.mes.maintenance.domain;

import com.mecapro.mes.maintenance.domain.exception.InvalidMaintenanceStateException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("FailureReport Pure Domain Unit Tests")
class FailureReportTest {

    private static final Instant T0 = Instant.parse("2026-10-23T10:00:00Z");
    private static final Instant T1 = Instant.parse("2026-10-23T10:05:00Z");
    private static final Instant T2 = Instant.parse("2026-10-23T10:15:00Z");
    private static final Instant T3 = Instant.parse("2026-10-23T10:30:00Z");
    private static final Instant T4 = Instant.parse("2026-10-23T11:30:00Z");
    private static final Instant T5 = Instant.parse("2026-10-23T12:00:00Z");

    @Test
    @DisplayName("Canonical enums contain exact values defined in ADR-013")
    void canonicalEnums() {
        assertThat(FailureCategory.values()).containsExactlyInAnyOrder(
                FailureCategory.MECANICA,
                FailureCategory.ELECTRICA,
                FailureCategory.HIDRAULICA,
                FailureCategory.NEUMATICA,
                FailureCategory.CONTROL,
                FailureCategory.LUBRICACION,
                FailureCategory.REFRIGERACION,
                FailureCategory.SEGURIDAD,
                FailureCategory.DESCONOCIDA,
                FailureCategory.OTRA
        );
        assertThat(FailureSeverity.values()).containsExactlyInAnyOrder(
                FailureSeverity.LOW,
                FailureSeverity.MEDIUM,
                FailureSeverity.HIGH,
                FailureSeverity.CRITICAL
        );
        assertThat(FailureReportStatus.values()).containsExactlyInAnyOrder(
                FailureReportStatus.REPORTED,
                FailureReportStatus.ACKNOWLEDGED,
                FailureReportStatus.ASSIGNED,
                FailureReportStatus.IN_PROGRESS,
                FailureReportStatus.RESOLVED,
                FailureReportStatus.CLOSED,
                FailureReportStatus.CANCELLED
        );
    }

    @Test
    @DisplayName("MNT-INV-002 & MNT-INV-009: report without active execution preserves location snapshot and symptom")
    void reportWithoutExecutionPreservesSnapshotAndSymptom() {
        UUID id = UUID.randomUUID();
        UUID companyId = UUID.randomUUID();
        UUID plantId = UUID.randomUUID();
        UUID areaId = UUID.randomUUID();
        UUID workstationId = UUID.randomUUID();
        UUID machineId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        FailureReport report = FailureReport.report(
                id, companyId, plantId, areaId, workstationId, machineId,
                null, null, "FALLA-2026-00001", "  Fuga visible de refrigerante en husillo  ",
                FailureCategory.REFRIGERACION, FailureSeverity.HIGH, true, T0, userId, null
        );

        assertThat(report.getId()).isEqualTo(id);
        assertThat(report.getPlantId()).isEqualTo(plantId);
        assertThat(report.getAreaId()).isEqualTo(areaId);
        assertThat(report.getWorkstationId()).isEqualTo(workstationId);
        assertThat(report.getOperationExecutionId()).isNull();
        assertThat(report.getDowntimeEventId()).isNull();
        assertThat(report.getSymptomDescription()).isEqualTo("Fuga visible de refrigerante en husillo");
        assertThat(report.getStatus()).isEqualTo(FailureReportStatus.REPORTED);
        assertThat(report.isBlockingActive()).isTrue();
    }

    @Test
    @DisplayName("Validates code and symptomDescription lengths and non-blank constraints")
    void validatesCodeAndSymptom() {
        UUID id = UUID.randomUUID();
        UUID companyId = UUID.randomUUID();
        UUID plantId = UUID.randomUUID();
        UUID machineId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        assertThatThrownBy(() -> FailureReport.report(
                id, companyId, plantId, null, null, machineId, null, null,
                "   ", "Ruido anormal", FailureCategory.MECANICA, FailureSeverity.MEDIUM,
                true, T0, userId, null
        )).isInstanceOf(IllegalArgumentException.class);

        assertThatThrownBy(() -> FailureReport.report(
                id, companyId, plantId, null, null, machineId, null, null,
                "A".repeat(33), "Ruido anormal", FailureCategory.MECANICA, FailureSeverity.MEDIUM,
                true, T0, userId, null
        )).isInstanceOf(IllegalArgumentException.class);

        assertThatThrownBy(() -> FailureReport.report(
                id, companyId, plantId, null, null, machineId, null, null,
                "FALLA-1", "S".repeat(501), FailureCategory.MECANICA, FailureSeverity.MEDIUM,
                true, T0, userId, null
        )).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("ADR-013 D.1: enforces conditional downtime linkage with operationExecutionId")
    void enforcesConditionalDowntimeLinkage() {
        UUID id = UUID.randomUUID();
        UUID companyId = UUID.randomUUID();
        UUID plantId = UUID.randomUUID();
        UUID machineId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID execId = UUID.randomUUID();
        UUID downtimeId = UUID.randomUUID();

        // Downtime without execution is invalid
        assertThatThrownBy(() -> FailureReport.report(
                id, companyId, plantId, null, null, machineId, null, downtimeId,
                "FALLA-2", "Síntoma válido", FailureCategory.MECANICA, FailureSeverity.HIGH,
                true, T0, userId, null
        )).isInstanceOf(IllegalArgumentException.class);

        // Blocking failure during active execution without downtime is invalid
        assertThatThrownBy(() -> FailureReport.report(
                id, companyId, plantId, null, null, machineId, execId, null,
                "FALLA-3", "Síntoma válido", FailureCategory.MECANICA, FailureSeverity.HIGH,
                true, T0, userId, null
        )).isInstanceOf(IllegalArgumentException.class);

        // Non-blocking failure during active execution without downtime is valid
        FailureReport nonBlocking = FailureReport.report(
                id, companyId, plantId, null, null, machineId, execId, null,
                "FALLA-4", "Vibración leve en cubierta", FailureCategory.MECANICA, FailureSeverity.LOW,
                false, T0, userId, null
        );
        assertThat(nonBlocking.getOperationExecutionId()).isEqualTo(execId);
        assertThat(nonBlocking.getDowntimeEventId()).isNull();

        // Blocking failure during active execution with downtime is valid
        FailureReport blockingWithDowntime = FailureReport.report(
                UUID.randomUUID(), companyId, plantId, null, null, machineId, execId, downtimeId,
                "FALLA-5", "Pérdida de presión hidráulica", FailureCategory.HIDRAULICA, FailureSeverity.CRITICAL,
                true, T0, userId, null
        );
        assertThat(blockingWithDowntime.getDowntimeEventId()).isEqualTo(downtimeId);
    }

    @Test
    @DisplayName("Happy path lifecycle: REPORTED -> ACKNOWLEDGED -> ASSIGNED -> IN_PROGRESS -> RESOLVED -> CLOSED")
    void fullHappyPathLifecycle() {
        FailureReport report = newReport(true);
        UUID ackUser = UUID.randomUUID();
        UUID techWorker = UUID.randomUUID();
        UUID assignUser = UUID.randomUUID();
        UUID resolveUser = UUID.randomUUID();
        UUID closeUser = UUID.randomUUID();

        report.acknowledge(ackUser, T1);
        assertThat(report.getStatus()).isEqualTo(FailureReportStatus.ACKNOWLEDGED);
        assertThat(report.getAcknowledgedByUserId()).isEqualTo(ackUser);

        report.assignTechnician(techWorker, assignUser, T2);
        assertThat(report.getStatus()).isEqualTo(FailureReportStatus.ASSIGNED);
        assertThat(report.getAssignedToWorkerId()).isEqualTo(techWorker);

        report.startIntervention(T3);
        assertThat(report.getStatus()).isEqualTo(FailureReportStatus.IN_PROGRESS);
        assertThat(report.isBlockingActive()).isTrue();

        report.finishIntervention(InterventionResult.SUCCESSFUL, resolveUser, T4);
        assertThat(report.getStatus()).isEqualTo(FailureReportStatus.RESOLVED);
        assertThat(report.getResolvedAt()).isEqualTo(T4);
        assertThat(report.isBlockingActive()).isFalse();

        // MNT-INV-004: Cannot close without MachineRelease
        assertThatThrownBy(() -> report.close(closeUser, T5, false))
                .isInstanceOf(InvalidMaintenanceStateException.class);

        report.close(closeUser, T5, true);
        assertThat(report.getStatus()).isEqualTo(FailureReportStatus.CLOSED);
        assertThat(report.getClosedByUserId()).isEqualTo(closeUser);
    }

    @Test
    @DisplayName("Incomplete intervention returns report to ASSIGNED and allows follow-up intervention")
    void incompleteInterventionReturnsToAssigned() {
        FailureReport report = newReport(true);
        report.assignTechnician(UUID.randomUUID(), UUID.randomUUID(), T1);
        report.startIntervention(T2);

        report.finishIntervention(InterventionResult.INCOMPLETE, UUID.randomUUID(), T3);
        assertThat(report.getStatus()).isEqualTo(FailureReportStatus.ASSIGNED);
        assertThat(report.getResolvedAt()).isNull();
        assertThat(report.isBlockingActive()).isTrue();

        report.startIntervention(T4);
        assertThat(report.getStatus()).isEqualTo(FailureReportStatus.IN_PROGRESS);
    }

    @Test
    @DisplayName("MNT-INV-010: cancel requires reason >= 5 chars and is forbidden once IN_PROGRESS or terminal")
    void cancellationRules() {
        FailureReport report = newReport(true);
        UUID cancelUser = UUID.randomUUID();

        assertThatThrownBy(() -> report.cancel("abc", cancelUser, T1))
                .isInstanceOf(IllegalArgumentException.class);

        report.cancel("Reporte duplicado por error de puesto", cancelUser, T1);
        assertThat(report.getStatus()).isEqualTo(FailureReportStatus.CANCELLED);
        assertThat(report.isBlockingActive()).isFalse();

        FailureReport inProgress = newReport(true);
        inProgress.assignTechnician(UUID.randomUUID(), UUID.randomUUID(), T1);
        inProgress.startIntervention(T2);
        assertThatThrownBy(() -> inProgress.cancel("Motivo válido", cancelUser, T3))
                .isInstanceOf(InvalidMaintenanceStateException.class);
    }

    @Test
    @DisplayName("Non-blocking report can escalate to blocking while active, but not after resolution")
    void escalateToBlocking() {
        FailureReport report = newReport(false);
        assertThat(report.isBlockingActive()).isFalse();

        report.escalateToBlocking(T1);
        assertThat(report.isRequiresMachineBlocking()).isTrue();
        assertThat(report.isBlockingActive()).isTrue();

        report.assignTechnician(UUID.randomUUID(), UUID.randomUUID(), T2);
        report.startIntervention(T3);
        report.finishIntervention(InterventionResult.SUCCESSFUL, UUID.randomUUID(), T4);

        assertThatThrownBy(() -> report.escalateToBlocking(T5))
                .isInstanceOf(InvalidMaintenanceStateException.class);
    }

    private static FailureReport newReport(boolean blocking) {
        return FailureReport.report(
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                null,
                null,
                "FALLA-2026-00010",
                "Vibración excesiva en eje Z",
                FailureCategory.MECANICA,
                FailureSeverity.HIGH,
                blocking,
                T0,
                UUID.randomUUID(),
                UUID.randomUUID()
        );
    }
}
