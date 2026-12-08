package com.mecapro.mes.sig.domain;

import com.mecapro.mes.sig.domain.exception.ImmutableRiskAssessmentException;
import com.mecapro.mes.sig.domain.exception.InvalidRiskEvaluationException;
import com.mecapro.mes.sig.domain.exception.InvalidSigStateTransitionException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("SigRiskAssessment & SigRiskAssessmentItem Domain Invariants Unit Tests")
class SigRiskAssessmentDomainTest {

    private static final UUID ASSESSMENT_ID = UUID.fromString("00000000-0000-0000-0000-000000000301");
    private static final UUID COMPANY_ID = UUID.fromString("00000000-0000-0000-0000-000000000302");
    private static final UUID PLANT_ID = UUID.fromString("00000000-0000-0000-0000-000000000303");
    private static final UUID USER_ID = UUID.fromString("00000000-0000-0000-0000-000000000304");
    private static final UUID APPROVER_ID = UUID.fromString("00000000-0000-0000-0000-000000000305");

    private SigRiskAssessment createDraftAssessment() {
        return SigRiskAssessment.create(
                ASSESSMENT_ID, COMPANY_ID, PLANT_ID, null, "IPERC-MEC-01", "Matriz Torno y Fresa", 1, USER_ID
        );
    }

    @Nested
    @DisplayName("1. SigRiskAssessment Creation & Validation")
    class AssessmentCreationTests {

        @Test
        @DisplayName("1.1 create inicializa matriz en DRAFT con versión >= 1")
        void createInitializesDraftAssessment() {
            UUID areaId = UUID.randomUUID();
            SigRiskAssessment assessment = SigRiskAssessment.create(
                    ASSESSMENT_ID, COMPANY_ID, PLANT_ID, areaId, "IPERC-PL02-01", "Matriz Mecanizado", 1, USER_ID
            );

            assertThat(assessment.getId()).isEqualTo(ASSESSMENT_ID);
            assertThat(assessment.getCompanyId()).isEqualTo(COMPANY_ID);
            assertThat(assessment.getPlantId()).isEqualTo(PLANT_ID);
            assertThat(assessment.getAreaId()).isEqualTo(areaId);
            assertThat(assessment.getCode()).isEqualTo("IPERC-PL02-01");
            assertThat(assessment.getName()).isEqualTo("Matriz Mecanizado");
            assertThat(assessment.getRevisionNumber()).isEqualTo(1);
            assertThat(assessment.getStatus()).isEqualTo(SigRiskAssessmentStatus.DRAFT);
            assertThat(assessment.getCreatedByUserId()).isEqualTo(USER_ID);
            assertThat(assessment.getApprovedByUserId()).isNull();
            assertThat(assessment.getEffectiveFrom()).isNull();
            assertThat(assessment.getActivatedAt()).isNull();
        }

        @Test
        @DisplayName("1.2 Rechaza revisionNumber < 1 o campos obligatorios en blanco")
        void rejectsInvalidCreationInputs() {
            assertThatThrownBy(() -> SigRiskAssessment.create(ASSESSMENT_ID, COMPANY_ID, PLANT_ID, null, "CODE", "Name", 0, USER_ID))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("revisionNumber must be at least 1");

            assertThatThrownBy(() -> SigRiskAssessment.create(ASSESSMENT_ID, COMPANY_ID, PLANT_ID, null, "   ", "Name", 1, USER_ID))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("code must not be blank");

            assertThatThrownBy(() -> SigRiskAssessment.create(ASSESSMENT_ID, COMPANY_ID, PLANT_ID, null, "CODE", "", 1, USER_ID))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("name must not be blank");
        }
    }

    @Nested
    @DisplayName("2. SigRiskAssessment Lifecycle & Invariants")
    class AssessmentLifecycleTests {

        @Test
        @DisplayName("2.1 DRAFT -> ACTIVE -> SUPERSEDED -> ARCHIVED")
        void normalLifecycleTransitions() {
            SigRiskAssessment assessment = createDraftAssessment();

            LocalDate effectiveFrom = LocalDate.now();
            Instant activatedAt = Instant.now();
            assessment.activate(APPROVER_ID, effectiveFrom, activatedAt);

            assertThat(assessment.getStatus()).isEqualTo(SigRiskAssessmentStatus.ACTIVE);
            assertThat(assessment.getApprovedByUserId()).isEqualTo(APPROVER_ID);
            assertThat(assessment.getEffectiveFrom()).isEqualTo(effectiveFrom);
            assertThat(assessment.getActivatedAt()).isEqualTo(activatedAt);

            assessment.supersede();
            assertThat(assessment.getStatus()).isEqualTo(SigRiskAssessmentStatus.SUPERSEDED);

            assessment.archive();
            assertThat(assessment.getStatus()).isEqualTo(SigRiskAssessmentStatus.ARCHIVED);
        }

        @Test
        @DisplayName("2.2 Matriz en ACTIVE es inmutable: rechaza mutaciones de cabecera")
        void activeAssessmentIsImmutable() {
            SigRiskAssessment assessment = createDraftAssessment();
            assessment.activate(APPROVER_ID, LocalDate.now(), Instant.now());

            assertThatThrownBy(() -> assessment.setName("Nuevo Nombre"))
                    .isInstanceOf(ImmutableRiskAssessmentException.class)
                    .hasMessageContaining("ACTIVE assessment is immutable");

            assertThatThrownBy(() -> assessment.setCode("NUEVO-CODIGO"))
                    .isInstanceOf(ImmutableRiskAssessmentException.class)
                    .hasMessageContaining("ACTIVE assessment is immutable");

            assertThatThrownBy(() -> assessment.setAreaId(UUID.randomUUID()))
                    .isInstanceOf(ImmutableRiskAssessmentException.class)
                    .hasMessageContaining("ACTIVE assessment is immutable");
        }

        @Test
        @DisplayName("2.3 Transiciones inválidas son rechazadas (ej. ACTIVE -> DRAFT)")
        void invalidTransitionsAreRejected() {
            SigRiskAssessment assessment = createDraftAssessment();
            assessment.activate(APPROVER_ID, LocalDate.now(), Instant.now());

            assertThatThrownBy(() -> assessment.activate(APPROVER_ID, LocalDate.now(), Instant.now()))
                    .isInstanceOf(InvalidSigStateTransitionException.class);

            assessment.supersede();
            assertThatThrownBy(() -> assessment.activate(APPROVER_ID, LocalDate.now(), Instant.now()))
                    .isInstanceOf(InvalidSigStateTransitionException.class);
        }
    }

    @Nested
    @DisplayName("3. SigRiskAssessmentItem Invariants & Calculation")
    class ItemTests {

        @Test
        @DisplayName("3.1 create deriva riskScore y riskLevel deterministamente desde calculator")
        void itemCreationCalculatesRiskOutputs() {
            UUID itemId = UUID.randomUUID();
            SigRiskAssessmentItem item = SigRiskAssessmentItem.create(
                    itemId, ASSESSMENT_ID, 1, "Mecanizado CNC", "Cambio de insertos",
                    true, "Filos cortantes", "Corte en dedos", "Uso de guantes", "Pinza extractora",
                    2, 4, USER_ID
            );

            assertThat(item.getId()).isEqualTo(itemId);
            assertThat(item.getAssessmentId()).isEqualTo(ASSESSMENT_ID);
            assertThat(item.getSequenceNo()).isEqualTo(1);
            assertThat(item.getProcessName()).isEqualTo("Mecanizado CNC");
            assertThat(item.getActivity()).isEqualTo("Cambio de insertos");
            assertThat(item.isRoutine()).isTrue();
            assertThat(item.getHazard()).isEqualTo("Filos cortantes");
            assertThat(item.getRisk()).isEqualTo("Corte en dedos");
            assertThat(item.getExistingControls()).isEqualTo("Uso de guantes");
            assertThat(item.getProposedControls()).isEqualTo("Pinza extractora");
            assertThat(item.getProbability()).isEqualTo(2);
            assertThat(item.getSeverity()).isEqualTo(4);
            assertThat(item.getRiskScore()).isEqualTo(8); // 2 * 4 = 8
            assertThat(item.getRiskLevel()).isEqualTo(SigRiskLevel.MEDIUM);
            assertThat(item.getResponsibleUserId()).isEqualTo(USER_ID);
        }

        @Test
        @DisplayName("3.2 updateEvaluation recalcula score y level")
        void updateEvaluationRecalculatesOutputs() {
            SigRiskAssessmentItem item = SigRiskAssessmentItem.create(
                    UUID.randomUUID(), ASSESSMENT_ID, 1, "P", "A", true, "H", "R", "C", null,
                    1, 2, null
            );
            assertThat(item.getRiskScore()).isEqualTo(2);
            assertThat(item.getRiskLevel()).isEqualTo(SigRiskLevel.LOW);

            item.updateEvaluation(4, 5); // 4 * 5 = 20 -> CRITICAL
            assertThat(item.getProbability()).isEqualTo(4);
            assertThat(item.getSeverity()).isEqualTo(5);
            assertThat(item.getRiskScore()).isEqualTo(20);
            assertThat(item.getRiskLevel()).isEqualTo(SigRiskLevel.CRITICAL);
        }

        @Test
        @DisplayName("3.3 Rechaza probability o severity inválida")
        void itemRejectsInvalidProbOrSev() {
            assertThatThrownBy(() -> SigRiskAssessmentItem.create(
                    UUID.randomUUID(), ASSESSMENT_ID, 1, "P", "A", true, "H", "R", "C", null,
                    6, 3, null
            )).isInstanceOf(InvalidRiskEvaluationException.class);
        }

        @Test
        @DisplayName("3.4 Rechaza campos descriptivos obligatorios en blanco o sequenceNo <= 0")
        void itemRejectsInvalidInputs() {
            assertThatThrownBy(() -> SigRiskAssessmentItem.create(
                    UUID.randomUUID(), ASSESSMENT_ID, 0, "P", "A", true, "H", "R", "C", null, 1, 1, null
            )).isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("sequenceNo must be greater than zero");

            assertThatThrownBy(() -> SigRiskAssessmentItem.create(
                    UUID.randomUUID(), ASSESSMENT_ID, 1, "  ", "A", true, "H", "R", "C", null, 1, 1, null
            )).isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("processName must not be blank");
        }
    }
}
