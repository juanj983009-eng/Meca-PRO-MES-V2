package com.mecapro.mes.sig.infrastructure.persistence;

import com.mecapro.mes.sig.domain.SigCorrectiveAction;
import com.mecapro.mes.sig.domain.SigCorrectiveActionStatus;
import com.mecapro.mes.sig.domain.SigEvent;
import com.mecapro.mes.sig.domain.SigEventStatus;
import com.mecapro.mes.sig.domain.SigEventType;
import com.mecapro.mes.sig.domain.SigPpeAssignment;
import com.mecapro.mes.sig.domain.SigPpeAssignmentStatus;
import com.mecapro.mes.sig.domain.SigRiskAssessment;
import com.mecapro.mes.sig.domain.SigRiskAssessmentItem;
import com.mecapro.mes.sig.domain.SigRiskAssessmentStatus;
import com.mecapro.mes.sig.domain.SigRiskLevel;
import com.mecapro.mes.sig.domain.SigSeverity;
import com.mecapro.mes.sig.domain.SigWasteRecord;
import com.mecapro.mes.sig.domain.SigWasteStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("SigPersistenceMapper Bidirectional Roundtrip & Invariant Unit Tests")
class SigPersistenceMapperTest {

    private SigPersistenceMapper mapper;

    @BeforeEach
    void setUp() {
        mapper = new SigPersistenceMapper();
    }

    @Test
    @DisplayName("1. Event: all contracted fields survive domain -> JPA -> domain roundtrip")
    void eventRoundtripPreservesAllContractedFields() {
        UUID id = UUID.randomUUID();
        UUID companyId = UUID.randomUUID();
        UUID plantId = UUID.randomUUID();
        UUID areaId = UUID.randomUUID();
        UUID workstationId = UUID.randomUUID();
        UUID machineId = UUID.randomUUID();
        UUID affectedWorkerId = UUID.randomUUID();
        UUID reportedByUserId = UUID.randomUUID();
        UUID investigatedByUserId = UUID.randomUUID();
        Instant occurredAt = Instant.now().minus(2, ChronoUnit.HOURS).truncatedTo(ChronoUnit.MILLIS);
        Instant reportedAt = Instant.now().minus(1, ChronoUnit.HOURS).truncatedTo(ChronoUnit.MILLIS);
        Instant closedAt = Instant.now().truncatedTo(ChronoUnit.MILLIS);

        SigEvent domainEvent = SigEvent.reconstitute(
                id, companyId, plantId, areaId, workstationId, machineId, affectedWorkerId,
                reportedByUserId, investigatedByUserId,
                SigEventType.UNSAFE_CONDITION, SigSeverity.HIGH, SigEventStatus.CLOSED,
                occurredAt, reportedAt,
                "Fuga de refrigerante en Torno 02",
                "Charco visible cerca de la botonera principal con riesgo de resbalón.",
                "Colocación de bandeja colectora y delimitación preventiva.",
                "Investigación concluida. Manguera hidráulica sustituida.",
                closedAt
        );

        Instant createdAt = Instant.now().minus(1, ChronoUnit.HOURS).truncatedTo(ChronoUnit.MILLIS);
        Instant updatedAt = Instant.now().truncatedTo(ChronoUnit.MILLIS);
        Long version = 3L;

        SigEventJpaEntity jpaEntity = mapper.toJpaEntity(domainEvent, createdAt, updatedAt, version);

        assertThat(jpaEntity.getId()).isEqualTo(id);
        assertThat(jpaEntity.getCompanyId()).isEqualTo(companyId);
        assertThat(jpaEntity.getPlantId()).isEqualTo(plantId);
        assertThat(jpaEntity.getAreaId()).isEqualTo(areaId);
        assertThat(jpaEntity.getWorkstationId()).isEqualTo(workstationId);
        assertThat(jpaEntity.getMachineId()).isEqualTo(machineId);
        assertThat(jpaEntity.getAffectedWorkerId()).isEqualTo(affectedWorkerId);
        assertThat(jpaEntity.getReportedByUserId()).isEqualTo(reportedByUserId);
        assertThat(jpaEntity.getInvestigatedByUserId()).isEqualTo(investigatedByUserId);
        assertThat(jpaEntity.getType()).isEqualTo(SigEventType.UNSAFE_CONDITION);
        assertThat(jpaEntity.getSeverity()).isEqualTo(SigSeverity.HIGH);
        assertThat(jpaEntity.getStatus()).isEqualTo(SigEventStatus.CLOSED);
        assertThat(jpaEntity.getOccurredAt()).isEqualTo(occurredAt);
        assertThat(jpaEntity.getReportedAt()).isEqualTo(reportedAt);
        assertThat(jpaEntity.getTitle()).isEqualTo("Fuga de refrigerante en Torno 02");
        assertThat(jpaEntity.getDescription()).isEqualTo("Charco visible cerca de la botonera principal con riesgo de resbalón.");
        assertThat(jpaEntity.getImmediateAction()).isEqualTo("Colocación de bandeja colectora y delimitación preventiva.");
        assertThat(jpaEntity.getInvestigationNotes()).isEqualTo("Investigación concluida. Manguera hidráulica sustituida.");
        assertThat(jpaEntity.getClosedAt()).isEqualTo(closedAt);
        assertThat(jpaEntity.getVersion()).isEqualTo(3L);

        SigEvent reconstituted = mapper.toDomain(jpaEntity);

        assertThat(reconstituted.getId()).isEqualTo(id);
        assertThat(reconstituted.getCompanyId()).isEqualTo(companyId);
        assertThat(reconstituted.getPlantId()).isEqualTo(plantId);
        assertThat(reconstituted.getAreaId()).isEqualTo(areaId);
        assertThat(reconstituted.getWorkstationId()).isEqualTo(workstationId);
        assertThat(reconstituted.getMachineId()).isEqualTo(machineId);
        assertThat(reconstituted.getAffectedWorkerId()).isEqualTo(affectedWorkerId);
        assertThat(reconstituted.getReportedByUserId()).isEqualTo(reportedByUserId);
        assertThat(reconstituted.getInvestigatedByUserId()).isEqualTo(investigatedByUserId);
        assertThat(reconstituted.getType()).isEqualTo(SigEventType.UNSAFE_CONDITION);
        assertThat(reconstituted.getSeverity()).isEqualTo(SigSeverity.HIGH);
        assertThat(reconstituted.getStatus()).isEqualTo(SigEventStatus.CLOSED);
        assertThat(reconstituted.getOccurredAt()).isEqualTo(occurredAt);
        assertThat(reconstituted.getReportedAt()).isEqualTo(reportedAt);
        assertThat(reconstituted.getTitle()).isEqualTo("Fuga de refrigerante en Torno 02");
        assertThat(reconstituted.getDescription()).isEqualTo("Charco visible cerca de la botonera principal con riesgo de resbalón.");
        assertThat(reconstituted.getImmediateAction()).isEqualTo("Colocación de bandeja colectora y delimitación preventiva.");
        assertThat(reconstituted.getInvestigationNotes()).isEqualTo("Investigación concluida. Manguera hidráulica sustituida.");
        assertThat(reconstituted.getClosedAt()).isEqualTo(closedAt);
    }

    @Test
    @DisplayName("2. Action: terminal metadata survives domain -> JPA -> domain roundtrip")
    void actionRoundtripPreservesTerminalMetadata() {
        UUID id = UUID.randomUUID();
        UUID eventId = UUID.randomUUID();
        UUID workerId = UUID.randomUUID();
        UUID assignedByUserId = UUID.randomUUID();
        UUID verifiedByUserId = UUID.randomUUID();
        LocalDate dueDate = LocalDate.of(2026, 10, 15);
        Instant completedAt = Instant.now().minus(1, ChronoUnit.DAYS).truncatedTo(ChronoUnit.MILLIS);
        Instant verifiedAt = Instant.now().truncatedTo(ChronoUnit.MILLIS);

        SigCorrectiveAction verifiedAction = SigCorrectiveAction.reconstitute(
                id, eventId, "Instalar guarda de protección de acrílico en cabezal",
                workerId, assignedByUserId, dueDate,
                SigCorrectiveActionStatus.VERIFIED,
                completedAt, verifiedAt, verifiedByUserId,
                "Guarda instalada y probada mecánicamente con éxito.",
                null, null, null
        );

        SigCorrectiveActionJpaEntity jpaEntity = mapper.toJpaEntity(verifiedAction, Instant.now(), Instant.now(), 1L);
        SigCorrectiveAction reconstituted = mapper.toDomain(jpaEntity);

        assertThat(reconstituted.getId()).isEqualTo(id);
        assertThat(reconstituted.getEventId()).isEqualTo(eventId);
        assertThat(reconstituted.getDescription()).isEqualTo("Instalar guarda de protección de acrílico en cabezal");
        assertThat(reconstituted.getResponsibleWorkerId()).isEqualTo(workerId);
        assertThat(reconstituted.getAssignedByUserId()).isEqualTo(assignedByUserId);
        assertThat(reconstituted.getDueDate()).isEqualTo(dueDate);
        assertThat(reconstituted.getStatus()).isEqualTo(SigCorrectiveActionStatus.VERIFIED);
        assertThat(reconstituted.getCompletedAt()).isEqualTo(completedAt);
        assertThat(reconstituted.getVerifiedAt()).isEqualTo(verifiedAt);
        assertThat(reconstituted.getVerifiedByUserId()).isEqualTo(verifiedByUserId);
        assertThat(reconstituted.getVerificationNotes()).isEqualTo("Guarda instalada y probada mecánicamente con éxito.");
        assertThat(reconstituted.isResolved()).isTrue();

        // Also test CANCELLED action roundtrip
        UUID cancelledByUserId = UUID.randomUUID();
        Instant cancelledAt = Instant.now().truncatedTo(ChronoUnit.MILLIS);
        SigCorrectiveAction cancelledAction = SigCorrectiveAction.reconstitute(
                UUID.randomUUID(), eventId, "Acción redundante",
                null, assignedByUserId, null,
                SigCorrectiveActionStatus.CANCELLED,
                null, null, null, null,
                "Duplicada con acción CA-008", cancelledAt, cancelledByUserId
        );

        SigCorrectiveActionJpaEntity cancelledJpa = mapper.toJpaEntity(cancelledAction, Instant.now(), Instant.now(), 2L);
        SigCorrectiveAction reconstitutedCancelled = mapper.toDomain(cancelledJpa);

        assertThat(reconstitutedCancelled.getStatus()).isEqualTo(SigCorrectiveActionStatus.CANCELLED);
        assertThat(reconstitutedCancelled.getCancellationReason()).isEqualTo("Duplicada con acción CA-008");
        assertThat(reconstitutedCancelled.getCancelledAt()).isEqualTo(cancelledAt);
        assertThat(reconstitutedCancelled.getCancelledByUserId()).isEqualTo(cancelledByUserId);
        assertThat(reconstitutedCancelled.isResolved()).isTrue();
    }

    @Test
    @DisplayName("3. RiskAssessment: revisionNumber != entityVersion survives roundtrip")
    void riskAssessmentRoundtripPreservesRevisionAndEntityVersionSeparation() {
        UUID id = UUID.randomUUID();
        UUID companyId = UUID.randomUUID();
        UUID plantId = UUID.randomUUID();
        UUID areaId = UUID.randomUUID();
        UUID createdByUserId = UUID.randomUUID();
        UUID approvedByUserId = UUID.randomUUID();
        LocalDate effectiveFrom = LocalDate.of(2026, 1, 1);
        Instant activatedAt = Instant.now().minus(30, ChronoUnit.DAYS).truncatedTo(ChronoUnit.MILLIS);

        int domainRevisionNumber = 3;
        Long jpaOptimisticVersion = 15L;

        SigRiskAssessment domainAssessment = SigRiskAssessment.reconstitute(
                id, companyId, plantId, areaId, "IPERC-MEC-V3",
                "Matriz IPERC Taller de Mecanizado - Rev 3",
                domainRevisionNumber,
                SigRiskAssessmentStatus.ACTIVE,
                effectiveFrom, approvedByUserId, activatedAt, createdByUserId
        );

        SigRiskAssessmentJpaEntity jpaEntity = mapper.toJpaEntity(
                domainAssessment, Instant.now().minus(30, ChronoUnit.DAYS), Instant.now(), jpaOptimisticVersion
        );

        assertThat(jpaEntity.getRevisionNumber()).isEqualTo(3);
        assertThat(jpaEntity.getVersion()).isEqualTo(15L);
        assertThat(jpaEntity.getRevisionNumber()).isNotEqualTo(jpaEntity.getVersion().intValue());

        SigRiskAssessment reconstituted = mapper.toDomain(jpaEntity);

        assertThat(reconstituted.getId()).isEqualTo(id);
        assertThat(reconstituted.getCode()).isEqualTo("IPERC-MEC-V3");
        assertThat(reconstituted.getRevisionNumber()).isEqualTo(3);
        assertThat(reconstituted.getStatus()).isEqualTo(SigRiskAssessmentStatus.ACTIVE);
        assertThat(reconstituted.getEffectiveFrom()).isEqualTo(effectiveFrom);
        assertThat(reconstituted.getApprovedByUserId()).isEqualTo(approvedByUserId);
        assertThat(reconstituted.getActivatedAt()).isEqualTo(activatedAt);
        assertThat(reconstituted.getCreatedByUserId()).isEqualTo(createdByUserId);
    }

    @Test
    @DisplayName("4. Risk item: score/level remain snapshot-consistent")
    void riskItemRoundtripPreservesScoreAndLevel() {
        UUID id = UUID.randomUUID();
        UUID assessmentId = UUID.randomUUID();
        UUID responsibleUserId = UUID.randomUUID();

        SigRiskAssessmentItem domainItem = new SigRiskAssessmentItem(
                id, assessmentId, 1,
                "Mecanizado Convencional", "Torneado de flechas", true,
                "Viruta metálica proyectada", "Corte ocular o facial",
                "Lentes de seguridad con protección lateral",
                "Pantalla de policarbonato para protección total",
                3, 4, responsibleUserId
        );

        assertThat(domainItem.getRiskScore()).isEqualTo(12);
        assertThat(domainItem.getRiskLevel()).isEqualTo(SigRiskLevel.HIGH);

        SigRiskAssessmentItemJpaEntity jpaEntity = mapper.toJpaEntity(domainItem, Instant.now(), Instant.now(), 0L);

        assertThat(jpaEntity.getRiskScore()).isEqualTo(12);
        assertThat(jpaEntity.getRiskLevel()).isEqualTo(SigRiskLevel.HIGH);

        SigRiskAssessmentItem reconstituted = mapper.toDomain(jpaEntity);

        assertThat(reconstituted.getId()).isEqualTo(id);
        assertThat(reconstituted.getAssessmentId()).isEqualTo(assessmentId);
        assertThat(reconstituted.getSequenceNo()).isEqualTo(1);
        assertThat(reconstituted.getProcessName()).isEqualTo("Mecanizado Convencional");
        assertThat(reconstituted.getActivity()).isEqualTo("Torneado de flechas");
        assertThat(reconstituted.isRoutine()).isTrue();
        assertThat(reconstituted.getHazard()).isEqualTo("Viruta metálica proyectada");
        assertThat(reconstituted.getRisk()).isEqualTo("Corte ocular o facial");
        assertThat(reconstituted.getExistingControls()).isEqualTo("Lentes de seguridad con protección lateral");
        assertThat(reconstituted.getProposedControls()).isEqualTo("Pantalla de policarbonato para protección total");
        assertThat(reconstituted.getProbability()).isEqualTo(3);
        assertThat(reconstituted.getSeverity()).isEqualTo(4);
        assertThat(reconstituted.getRiskScore()).isEqualTo(12);
        assertThat(reconstituted.getRiskLevel()).isEqualTo(SigRiskLevel.HIGH);
        assertThat(reconstituted.getResponsibleUserId()).isEqualTo(responsibleUserId);
    }

    @Test
    @DisplayName("5. PPE: movementId/status/expiresAt preserved")
    void ppeAssignmentRoundtripPreservesMovementStatusAndExpiration() {
        UUID id = UUID.randomUUID();
        UUID companyId = UUID.randomUUID();
        UUID workerId = UUID.randomUUID();
        UUID ppeDefId = UUID.randomUUID();
        UUID itemId = UUID.randomUUID();
        UUID movementId = UUID.randomUUID();
        UUID deliveredByUserId = UUID.randomUUID();
        Instant deliveredAt = Instant.now().minus(10, ChronoUnit.DAYS).truncatedTo(ChronoUnit.MILLIS);
        LocalDate expiresAt = LocalDate.of(2026, 12, 31);

        SigPpeAssignment domainAssignment = new SigPpeAssignment(
                id, companyId, workerId, itemId,
                2, deliveredAt, expiresAt,
                deliveredByUserId, movementId, "Lentes de seguridad oscuros",
                SigPpeAssignmentStatus.ACTIVE
        );

        SigPpeAssignmentJpaEntity jpaEntity = mapper.toJpaEntity(domainAssignment, ppeDefId, Instant.now(), Instant.now(), 0L);
        SigPpeAssignment reconstituted = mapper.toDomain(jpaEntity);

        assertThat(reconstituted.getId()).isEqualTo(id);
        assertThat(reconstituted.getCompanyId()).isEqualTo(companyId);
        assertThat(reconstituted.getWorkerId()).isEqualTo(workerId);
        assertThat(reconstituted.getItemId()).isEqualTo(itemId);
        assertThat(reconstituted.getWarehouseMovementId()).isEqualTo(movementId);
        assertThat(reconstituted.getQuantity()).isEqualTo(2);
        assertThat(reconstituted.getDeliveredAt()).isEqualTo(deliveredAt);
        assertThat(reconstituted.getExpiresAt()).isEqualTo(expiresAt);
        assertThat(reconstituted.getDeliveredByUserId()).isEqualTo(deliveredByUserId);
        assertThat(reconstituted.getNotes()).isEqualTo("Lentes de seguridad oscuros");
        assertThat(reconstituted.getStatus()).isEqualTo(SigPpeAssignmentStatus.ACTIVE);
    }

    @Test
    @DisplayName("6. Waste: disposed/cancelled metadata preserved")
    void wasteRecordRoundtripPreservesDisposedAndCancelledMetadata() {
        UUID id = UUID.randomUUID();
        UUID companyId = UUID.randomUUID();
        UUID plantId = UUID.randomUUID();
        UUID areaId = UUID.randomUUID();
        UUID wasteTypeId = UUID.randomUUID();
        UUID recordedByUserId = UUID.randomUUID();
        UUID disposedByUserId = UUID.randomUUID();
        Instant recordedAt = Instant.now().minus(5, ChronoUnit.DAYS).truncatedTo(ChronoUnit.MILLIS);
        Instant disposedAt = Instant.now().truncatedTo(ChronoUnit.MILLIS);

        SigWasteRecord domainDisposed = new SigWasteRecord(
                id, companyId, plantId, areaId, wasteTypeId,
                BigDecimal.valueOf(125.750), recordedAt, recordedByUserId,
                disposedAt, disposedByUserId,
                null, null, null,
                "Retiro por operador de residuos peligrosos EPS-RS",
                SigWasteStatus.DISPOSED
        );

        SigWasteRecordJpaEntity jpaDisposed = mapper.toJpaEntity(domainDisposed, Instant.now(), Instant.now(), 1L);
        SigWasteRecord reconstitutedDisposed = mapper.toDomain(jpaDisposed);

        assertThat(reconstitutedDisposed.getId()).isEqualTo(id);
        assertThat(reconstitutedDisposed.getQuantity()).isEqualByComparingTo(BigDecimal.valueOf(125.750));
        assertThat(reconstitutedDisposed.getStatus()).isEqualTo(SigWasteStatus.DISPOSED);
        assertThat(reconstitutedDisposed.getDisposedAt()).isEqualTo(disposedAt);
        assertThat(reconstitutedDisposed.getDisposedByUserId()).isEqualTo(disposedByUserId);
        assertThat(reconstitutedDisposed.getNotes()).isEqualTo("Retiro por operador de residuos peligrosos EPS-RS");

        // Cancelled record
        UUID cancelledByUserId = UUID.randomUUID();
        Instant cancelledAt = Instant.now().truncatedTo(ChronoUnit.MILLIS);
        SigWasteRecord domainCancelled = new SigWasteRecord(
                UUID.randomUUID(), companyId, plantId, areaId, wasteTypeId,
                BigDecimal.valueOf(50.0), recordedAt, recordedByUserId,
                null, null,
                "Tara incorrecta de la balanza", cancelledAt, cancelledByUserId,
                null, SigWasteStatus.CANCELLED
        );

        SigWasteRecordJpaEntity jpaCancelled = mapper.toJpaEntity(domainCancelled, Instant.now(), Instant.now(), 2L);
        SigWasteRecord reconstitutedCancelled = mapper.toDomain(jpaCancelled);

        assertThat(reconstitutedCancelled.getStatus()).isEqualTo(SigWasteStatus.CANCELLED);
        assertThat(reconstitutedCancelled.getCancellationReason()).isEqualTo("Tara incorrecta de la balanza");
        assertThat(reconstitutedCancelled.getCancelledAt()).isEqualTo(cancelledAt);
        assertThat(reconstitutedCancelled.getCancelledByUserId()).isEqualTo(cancelledByUserId);
    }

    @Test
    @DisplayName("7. Reconstitute factories reject impossible/illegal lifecycle state combinations")
    void reconstituteRejectsInvalidCombinations() {
        UUID eventId = UUID.randomUUID();
        UUID companyId = UUID.randomUUID();
        UUID plantId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        Instant now = Instant.now();

        // 7.1 SigEvent: CLOSED without closedAt rejected
        assertThatThrownBy(() -> SigEvent.reconstitute(
                eventId, companyId, plantId, null, null, null, null,
                userId, null, SigEventType.INCIDENT, SigSeverity.LOW,
                SigEventStatus.CLOSED, now, now, "T", "D", null, null, null
        )).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("CLOSED event must have closedAt");

        // 7.2 SigEvent: DISMISSED without notes or closedAt rejected
        assertThatThrownBy(() -> SigEvent.reconstitute(
                eventId, companyId, plantId, null, null, null, null,
                userId, null, SigEventType.INCIDENT, SigSeverity.LOW,
                SigEventStatus.DISMISSED, now, now, "T", "D", null, null, now
        )).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("investigationNotes documenting dismissal reason");

        // 7.3 SigCorrectiveAction: VERIFIED without verifiedByUserId or verifiedAt rejected
        UUID actionId = UUID.randomUUID();
        assertThatThrownBy(() -> SigCorrectiveAction.reconstitute(
                actionId, eventId, "Action", null, userId, null,
                SigCorrectiveActionStatus.VERIFIED, now, null, null, null, null, null, null
        )).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("VERIFIED action must have verifiedAt");

        // 7.4 SigCorrectiveAction: CANCELLED without cancellationReason rejected
        assertThatThrownBy(() -> SigCorrectiveAction.reconstitute(
                actionId, eventId, "Action", null, userId, null,
                SigCorrectiveActionStatus.CANCELLED, null, null, null, null, null, now, userId
        )).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("CANCELLED action must have cancellationReason");

        // 7.5 SigRiskAssessment: ACTIVE without approver rejected
        UUID assessId = UUID.randomUUID();
        assertThatThrownBy(() -> SigRiskAssessment.reconstitute(
                assessId, companyId, plantId, null, "CODE", "Name", 1,
                SigRiskAssessmentStatus.ACTIVE, LocalDate.now(), null, now, userId
        )).isInstanceOf(NullPointerException.class).hasMessageContaining("approvedByUserId must not be null");

        // 7.6 SigRiskAssessment: DRAFT with approver rejected
        assertThatThrownBy(() -> SigRiskAssessment.reconstitute(
                assessId, companyId, plantId, null, "CODE", "Name", 1,
                SigRiskAssessmentStatus.DRAFT, null, userId, now, userId
        )).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("DRAFT assessment cannot have approval");
    }
}
