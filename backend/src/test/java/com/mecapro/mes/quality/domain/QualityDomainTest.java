package com.mecapro.mes.quality.domain;

import com.mecapro.mes.execution.domain.OperationExecution;
import com.mecapro.mes.identity.domain.User;
import com.mecapro.mes.production.domain.Hp;
import com.mecapro.mes.quality.domain.exception.InvalidInspectionStateException;
import com.mecapro.mes.quality.domain.exception.InvalidMeasurementException;
import com.mecapro.mes.quality.domain.exception.InvalidQuantityException;
import com.mecapro.mes.quality.domain.exception.NonConformityAlreadyDisposedException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@DisplayName("Quality Domain Entities & Invariants Unit Tests")
class QualityDomainTest {

    private Hp hp;
    private OperationExecution execution;
    private User inspectorUser;
    private User supervisorUser;
    private Instant now;

    @BeforeEach
    void setUp() {
        hp = Mockito.mock(Hp.class);
        when(hp.getId()).thenReturn(UUID.randomUUID());

        execution = Mockito.mock(OperationExecution.class);
        when(execution.getId()).thenReturn(UUID.randomUUID());

        inspectorUser = Mockito.mock(User.class);
        when(inspectorUser.getId()).thenReturn(UUID.randomUUID());

        supervisorUser = Mockito.mock(User.class);
        when(supervisorUser.getId()).thenReturn(UUID.randomUUID());

        now = Instant.now();
    }

    @Nested
    @DisplayName("1. QualityInspection Invariants")
    class QualityInspectionTests {

        @Test
        @DisplayName("1.1 start crea inspección en IN_PROGRESS con campos nulos de resultado y cantidades")
        void startCreatesInProgressWithNullResultAndQuantities() {
            UUID id = UUID.randomUUID();
            QualityInspection inspection = QualityInspection.start(
                    id, hp, execution, null, InspectionType.FINAL, inspectorUser, now, "Initial inspection"
            );

            assertThat(inspection.getId()).isEqualTo(id);
            assertThat(inspection.getHp()).isSameAs(hp);
            assertThat(inspection.getLastExecution()).isSameAs(execution);
            assertThat(inspection.getReworkCycle()).isNull();
            assertThat(inspection.getInspectionType()).isEqualTo(InspectionType.FINAL);
            assertThat(inspection.getStatus()).isEqualTo(InspectionStatus.IN_PROGRESS);
            assertThat(inspection.getResult()).isNull();
            assertThat(inspection.getInspectedQty()).isNull();
            assertThat(inspection.getConformingQty()).isNull();
            assertThat(inspection.getNonconformingQty()).isNull();
            assertThat(inspection.getStartedAt()).isEqualTo(now);
            assertThat(inspection.getCompletedAt()).isNull();
            assertThat(inspection.getInspectorUser()).isSameAs(inspectorUser);
            assertThat(inspection.getObservations()).isEqualTo("Initial inspection");
            assertThat(inspection.isInProgress()).isTrue();
            assertThat(inspection.isCompleted()).isFalse();
        }

        @Test
        @DisplayName("1.2 start con REWORK_REINSPECTION requiere reworkCycle")
        void startReworkReinspectionRequiresReworkCycle() {
            assertThatThrownBy(() -> QualityInspection.start(
                    UUID.randomUUID(), hp, execution, null, InspectionType.REWORK_REINSPECTION, inspectorUser, now, null
            )).isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("reworkCycle is required for REWORK_REINSPECTION");
        }

        @Test
        @DisplayName("1.3 start con REWORK_REINSPECTION valida que reworkCycle pertenezca a la misma HP")
        void startReworkReinspectionEnforcesSameHp() {
            Hp otherHp = Mockito.mock(Hp.class);
            ReworkCycle reworkCycle = Mockito.mock(ReworkCycle.class);
            when(reworkCycle.getHp()).thenReturn(otherHp);

            assertThatThrownBy(() -> QualityInspection.start(
                    UUID.randomUUID(), hp, execution, reworkCycle, InspectionType.REWORK_REINSPECTION, inspectorUser, now, null
            )).isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("reworkCycle hp must match inspection hp");
        }

        @Test
        @DisplayName("1.4 start con FINAL prohíbe reworkCycle")
        void startFinalInspectionProhibitsReworkCycle() {
            ReworkCycle reworkCycle = Mockito.mock(ReworkCycle.class);

            assertThatThrownBy(() -> QualityInspection.start(
                    UUID.randomUUID(), hp, execution, reworkCycle, InspectionType.FINAL, inspectorUser, now, null
            )).isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("reworkCycle must be null for FINAL inspection");
        }

        @Test
        @DisplayName("1.5 complete deriva CONFORMING cuando conforming == inspected y nonconforming == 0")
        void completeDerivesConforming() {
            QualityInspection inspection = QualityInspection.start(
                    UUID.randomUUID(), hp, execution, null, InspectionType.FINAL, inspectorUser, now, null
            );

            Instant completedAt = now.plus(30, ChronoUnit.MINUTES);
            BigDecimal qty = new BigDecimal("10.000");

            inspection.complete(qty, qty, BigDecimal.ZERO, "All parts OK", completedAt);

            assertThat(inspection.getStatus()).isEqualTo(InspectionStatus.COMPLETED);
            assertThat(inspection.getResult()).isEqualTo(InspectionResult.CONFORMING);
            assertThat(inspection.getInspectedQty()).isEqualTo(qty);
            assertThat(inspection.getConformingQty()).isEqualTo(qty);
            assertThat(inspection.getNonconformingQty()).isEqualTo(BigDecimal.ZERO);
            assertThat(inspection.getObservations()).isEqualTo("All parts OK");
            assertThat(inspection.getCompletedAt()).isEqualTo(completedAt);
            assertThat(inspection.getUpdatedAt()).isEqualTo(completedAt);
            assertThat(inspection.isCompleted()).isTrue();
            assertThat(inspection.isInProgress()).isFalse();
        }

        @Test
        @DisplayName("1.6 complete deriva PARTIALLY_CONFORMING cuando conforming > 0 y nonconforming > 0")
        void completeDerivesPartiallyConforming() {
            QualityInspection inspection = QualityInspection.start(
                    UUID.randomUUID(), hp, execution, null, InspectionType.FINAL, inspectorUser, now, null
            );

            Instant completedAt = now.plus(30, ChronoUnit.MINUTES);
            inspection.complete(
                    new BigDecimal("10.000"),
                    new BigDecimal("7.000"),
                    new BigDecimal("3.000"),
                    "Partial defects found",
                    completedAt
            );

            assertThat(inspection.getStatus()).isEqualTo(InspectionStatus.COMPLETED);
            assertThat(inspection.getResult()).isEqualTo(InspectionResult.PARTIALLY_CONFORMING);
            assertThat(inspection.getConformingQty()).isEqualTo(new BigDecimal("7.000"));
            assertThat(inspection.getNonconformingQty()).isEqualTo(new BigDecimal("3.000"));
        }

        @Test
        @DisplayName("1.7 complete deriva NON_CONFORMING cuando conforming == 0 y nonconforming == inspected")
        void completeDerivesNonConforming() {
            QualityInspection inspection = QualityInspection.start(
                    UUID.randomUUID(), hp, execution, null, InspectionType.FINAL, inspectorUser, now, null
            );

            Instant completedAt = now.plus(30, ChronoUnit.MINUTES);
            inspection.complete(
                    new BigDecimal("10.000"),
                    BigDecimal.ZERO,
                    new BigDecimal("10.000"),
                    "All parts defective",
                    completedAt
            );

            assertThat(inspection.getStatus()).isEqualTo(InspectionStatus.COMPLETED);
            assertThat(inspection.getResult()).isEqualTo(InspectionResult.NON_CONFORMING);
            assertThat(inspection.getConformingQty()).isEqualTo(BigDecimal.ZERO);
            assertThat(inspection.getNonconformingQty()).isEqualTo(new BigDecimal("10.000"));
        }

        @Test
        @DisplayName("1.8 complete falla si inspected != conforming + nonconforming")
        void completeFailsIfQuantitiesDoNotBalance() {
            QualityInspection inspection = QualityInspection.start(
                    UUID.randomUUID(), hp, execution, null, InspectionType.FINAL, inspectorUser, now, null
            );

            assertThatThrownBy(() -> inspection.complete(
                    new BigDecimal("10.000"),
                    new BigDecimal("6.000"),
                    new BigDecimal("3.000"),
                    null,
                    now.plus(10, ChronoUnit.MINUTES)
            )).isInstanceOf(InvalidQuantityException.class)
                    .hasMessageContaining("inspectedQty must equal conformingQty + nonconformingQty");
        }

        @Test
        @DisplayName("1.9 complete falla si inspected <= 0")
        void completeFailsIfInspectedQuantityNonPositive() {
            QualityInspection inspection = QualityInspection.start(
                    UUID.randomUUID(), hp, execution, null, InspectionType.FINAL, inspectorUser, now, null
            );

            assertThatThrownBy(() -> inspection.complete(
                    BigDecimal.ZERO,
                    BigDecimal.ZERO,
                    BigDecimal.ZERO,
                    null,
                    now.plus(10, ChronoUnit.MINUTES)
            )).isInstanceOf(InvalidQuantityException.class)
                    .hasMessageContaining("inspectedQty must be greater than zero");

            assertThatThrownBy(() -> inspection.complete(
                    new BigDecimal("-5.000"),
                    BigDecimal.ZERO,
                    new BigDecimal("-5.000"),
                    null,
                    now.plus(10, ChronoUnit.MINUTES)
            )).isInstanceOf(InvalidQuantityException.class)
                    .hasMessageContaining("inspectedQty must be greater than zero");
        }

        @Test
        @DisplayName("1.10 complete falla si conforming < 0 o nonconforming < 0")
        void completeFailsIfQuantitiesNegative() {
            QualityInspection inspection = QualityInspection.start(
                    UUID.randomUUID(), hp, execution, null, InspectionType.FINAL, inspectorUser, now, null
            );

            assertThatThrownBy(() -> inspection.complete(
                    new BigDecimal("10.000"),
                    new BigDecimal("-1.000"),
                    new BigDecimal("11.000"),
                    null,
                    now.plus(10, ChronoUnit.MINUTES)
            )).isInstanceOf(InvalidQuantityException.class)
                    .hasMessageContaining("conformingQty cannot be negative");

            assertThatThrownBy(() -> inspection.complete(
                    new BigDecimal("10.000"),
                    new BigDecimal("11.000"),
                    new BigDecimal("-1.000"),
                    null,
                    now.plus(10, ChronoUnit.MINUTES)
            )).isInstanceOf(InvalidQuantityException.class)
                    .hasMessageContaining("nonconformingQty cannot be negative");
        }

        @Test
        @DisplayName("1.11 complete falla si completedAt < startedAt o null")
        void completeFailsIfCompletedAtInvalid() {
            QualityInspection inspection = QualityInspection.start(
                    UUID.randomUUID(), hp, execution, null, InspectionType.FINAL, inspectorUser, now, null
            );

            assertThatThrownBy(() -> inspection.complete(
                    new BigDecimal("10.000"),
                    new BigDecimal("10.000"),
                    BigDecimal.ZERO,
                    null,
                    null
            )).isInstanceOf(NullPointerException.class)
                    .hasMessageContaining("completedAt");

            assertThatThrownBy(() -> inspection.complete(
                    new BigDecimal("10.000"),
                    new BigDecimal("10.000"),
                    BigDecimal.ZERO,
                    null,
                    now.minus(1, ChronoUnit.MINUTES)
            )).isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("completedAt cannot be earlier than startedAt");
        }

        @Test
        @DisplayName("1.12 complete es inmutable: segundo complete sobre inspección ya completada es rechazado")
        void secondCompleteRejected() {
            QualityInspection inspection = QualityInspection.start(
                    UUID.randomUUID(), hp, execution, null, InspectionType.FINAL, inspectorUser, now, null
            );

            inspection.complete(new BigDecimal("10.000"), new BigDecimal("10.000"), BigDecimal.ZERO, null, now);

            assertThatThrownBy(() -> inspection.complete(
                    new BigDecimal("10.000"),
                    new BigDecimal("10.000"),
                    BigDecimal.ZERO,
                    null,
                    now
            )).isInstanceOf(InvalidInspectionStateException.class)
                    .hasMessageContaining("Cannot complete inspection with status: COMPLETED");
        }

        @Test
        @DisplayName("1.13 equals y hashCode dependen exclusivamente del ID")
        void equalsAndHashCodeRelyOnId() {
            UUID id1 = UUID.randomUUID();
            UUID id2 = UUID.randomUUID();

            QualityInspection i1 = QualityInspection.start(id1, hp, execution, null, InspectionType.FINAL, inspectorUser, now, null);
            QualityInspection i1Same = QualityInspection.start(id1, hp, execution, null, InspectionType.FINAL, inspectorUser, now, null);
            QualityInspection i2 = QualityInspection.start(id2, hp, execution, null, InspectionType.FINAL, inspectorUser, now, null);

            assertThat(i1).isEqualTo(i1Same);
            assertThat(i1.hashCode()).isEqualTo(i1Same.hashCode());
            assertThat(i1).isNotEqualTo(i2);
        }
    }

    @Nested
    @DisplayName("2. QualityMeasurement Invariants")
    class QualityMeasurementTests {

        private QualityInspection inProgressInspection;
        private QualityInspection completedInspection;

        @BeforeEach
        void setUpInspections() {
            inProgressInspection = QualityInspection.start(
                    UUID.randomUUID(), hp, execution, null, InspectionType.FINAL, inspectorUser, now, null
            );

            completedInspection = QualityInspection.start(
                    UUID.randomUUID(), hp, execution, null, InspectionType.FINAL, inspectorUser, now, null
            );
            completedInspection.complete(
                    new BigDecimal("5.000"), new BigDecimal("5.000"), BigDecimal.ZERO, null, now
            );
        }

        @Test
        @DisplayName("2.1 NUMERIC measurement válido requiere measuredValue y prohíbe observedValue")
        void validNumericMeasurement() {
            UUID id = UUID.randomUUID();
            QualityMeasurement m = QualityMeasurement.createNumeric(
                    id,
                    inProgressInspection,
                    "Diámetro exterior",
                    new BigDecimal("25.0000"),
                    new BigDecimal("24.9500"),
                    new BigDecimal("25.0500"),
                    new BigDecimal("25.0100"),
                    true,
                    "Dentro de tolerancia",
                    now
            );

            assertThat(m.getId()).isEqualTo(id);
            assertThat(m.getMeasurementType()).isEqualTo(MeasurementType.NUMERIC);
            assertThat(m.getCharacteristic()).isEqualTo("Diámetro exterior");
            assertThat(m.getNominalValue()).isEqualTo(new BigDecimal("25.0000"));
            assertThat(m.getToleranceMin()).isEqualTo(new BigDecimal("24.9500"));
            assertThat(m.getToleranceMax()).isEqualTo(new BigDecimal("25.0500"));
            assertThat(m.getMeasuredValue()).isEqualTo(new BigDecimal("25.0100"));
            assertThat(m.getObservedValue()).isNull();
            assertThat(m.getConforming()).isTrue();
            assertThat(m.getNotes()).isEqualTo("Dentro de tolerancia");
            assertThat(m.getCreatedAt()).isEqualTo(now);
        }

        @Test
        @DisplayName("2.2 NUMERIC measurement rechaza measuredValue nulo")
        void numericMeasurementRejectsNullMeasuredValue() {
            assertThatThrownBy(() -> QualityMeasurement.createNumeric(
                    UUID.randomUUID(),
                    inProgressInspection,
                    "Diámetro",
                    new BigDecimal("25.0000"),
                    null,
                    null,
                    null, // null measuredValue
                    true,
                    null,
                    now
            )).isInstanceOf(InvalidMeasurementException.class)
                    .hasMessageContaining("measuredValue is required for NUMERIC measurement");
        }

        @Test
        @DisplayName("2.3 NUMERIC measurement rechaza observedValue no nulo")
        void numericMeasurementRejectsNonNullObservedValue() {
            assertThatThrownBy(() -> new QualityMeasurement(
                    UUID.randomUUID(),
                    inProgressInspection,
                    MeasurementType.NUMERIC,
                    "Diámetro",
                    new BigDecimal("25.0000"),
                    null,
                    null,
                    new BigDecimal("25.0100"),
                    "Observed text", // non-null observedValue for NUMERIC
                    true,
                    null,
                    now
            )).isInstanceOf(InvalidMeasurementException.class)
                    .hasMessageContaining("observedValue must be null for NUMERIC measurement");
        }

        @Test
        @DisplayName("2.4 ATTRIBUTE measurement válido prohíbe measuredValue y nominal/tolerancias")
        void validAttributeMeasurement() {
            UUID id = UUID.randomUUID();
            QualityMeasurement m = QualityMeasurement.createAttribute(
                    id,
                    inProgressInspection,
                    "Inspección visual de acabado",
                    "Sin rebabas ni rayaduras visibles",
                    true,
                    "Aprobado visualmente",
                    now
            );

            assertThat(m.getId()).isEqualTo(id);
            assertThat(m.getMeasurementType()).isEqualTo(MeasurementType.ATTRIBUTE);
            assertThat(m.getCharacteristic()).isEqualTo("Inspección visual de acabado");
            assertThat(m.getNominalValue()).isNull();
            assertThat(m.getToleranceMin()).isNull();
            assertThat(m.getToleranceMax()).isNull();
            assertThat(m.getMeasuredValue()).isNull();
            assertThat(m.getObservedValue()).isEqualTo("Sin rebabas ni rayaduras visibles");
            assertThat(m.getConforming()).isTrue();
        }

        @Test
        @DisplayName("2.5 ATTRIBUTE measurement rechaza measuredValue no nulo")
        void attributeMeasurementRejectsNonNullMeasuredValue() {
            assertThatThrownBy(() -> new QualityMeasurement(
                    UUID.randomUUID(),
                    inProgressInspection,
                    MeasurementType.ATTRIBUTE,
                    "Aspecto",
                    null,
                    null,
                    null,
                    new BigDecimal("1.0000"), // non-null measuredValue
                    "OK",
                    true,
                    null,
                    now
            )).isInstanceOf(InvalidMeasurementException.class)
                    .hasMessageContaining("measuredValue must be null for ATTRIBUTE measurement");
        }

        @Test
        @DisplayName("2.6 ATTRIBUTE measurement rechaza nominalValue o tolerancias")
        void attributeMeasurementRejectsNominalOrTolerances() {
            assertThatThrownBy(() -> new QualityMeasurement(
                    UUID.randomUUID(),
                    inProgressInspection,
                    MeasurementType.ATTRIBUTE,
                    "Aspecto",
                    new BigDecimal("10.0000"), // non-null nominalValue
                    null,
                    null,
                    null,
                    "OK",
                    true,
                    null,
                    now
            )).isInstanceOf(InvalidMeasurementException.class)
                    .hasMessageContaining("nominalValue, toleranceMin, and toleranceMax must be null for ATTRIBUTE measurement");
        }

        @Test
        @DisplayName("2.7 characteristic no puede ser nula ni vacía y es trimmed")
        void characteristicCannotBeBlankAndIsTrimmed() {
            assertThatThrownBy(() -> QualityMeasurement.createAttribute(
                    UUID.randomUUID(), inProgressInspection, null, "OK", true, null, now
            )).isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("characteristic must not be null or blank");

            assertThatThrownBy(() -> QualityMeasurement.createAttribute(
                    UUID.randomUUID(), inProgressInspection, "   ", "OK", true, null, now
            )).isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("characteristic must not be null or blank");

            QualityMeasurement m = QualityMeasurement.createAttribute(
                    UUID.randomUUID(), inProgressInspection, "  Acabado  ", "OK", true, null, now
            );
            assertThat(m.getCharacteristic()).isEqualTo("Acabado");
        }

        @Test
        @DisplayName("2.8 conforming es obligatorio para ambos tipos")
        void conformingIsMandatory() {
            assertThatThrownBy(() -> QualityMeasurement.createNumeric(
                    UUID.randomUUID(),
                    inProgressInspection,
                    "Diámetro",
                    null,
                    null,
                    null,
                    new BigDecimal("10.0000"),
                    null, // null conforming
                    null,
                    now
            )).isInstanceOf(NullPointerException.class)
                    .hasMessageContaining("conforming");
        }

        @Test
        @DisplayName("2.9 No se pueden registrar mediciones si la inspección no está IN_PROGRESS")
        void cannotAddMeasurementToCompletedInspection() {
            assertThatThrownBy(() -> QualityMeasurement.createAttribute(
                    UUID.randomUUID(), completedInspection, "Aspecto", "OK", true, null, now
            )).isInstanceOf(InvalidInspectionStateException.class)
                    .hasMessageContaining("Measurements can only be added to an inspection in progress");
        }

        @Test
        @DisplayName("2.10 equals y hashCode dependen exclusivamente del ID")
        void equalsAndHashCodeRelyOnId() {
            UUID id1 = UUID.randomUUID();
            UUID id2 = UUID.randomUUID();

            QualityMeasurement m1 = QualityMeasurement.createAttribute(id1, inProgressInspection, "Aspecto", "OK", true, null, now);
            QualityMeasurement m1Same = QualityMeasurement.createAttribute(id1, inProgressInspection, "Aspecto", "OK", true, null, now);
            QualityMeasurement m2 = QualityMeasurement.createAttribute(id2, inProgressInspection, "Aspecto", "OK", true, null, now);

            assertThat(m1).isEqualTo(m1Same);
            assertThat(m1.hashCode()).isEqualTo(m1Same.hashCode());
            assertThat(m1).isNotEqualTo(m2);
        }
    }

    @Nested
    @DisplayName("3. QualityRelease Invariants")
    class QualityReleaseTests {

        private QualityInspection completedInspection;
        private QualityInspection inProgressInspection;
        private QualityInspection zeroConformingInspection;

        @BeforeEach
        void setUpInspections() {
            completedInspection = QualityInspection.start(
                    UUID.randomUUID(), hp, execution, null, InspectionType.FINAL, inspectorUser, now, null
            );
            completedInspection.complete(
                    new BigDecimal("10.000"), new BigDecimal("8.000"), new BigDecimal("2.000"), null, now
            );

            inProgressInspection = QualityInspection.start(
                    UUID.randomUUID(), hp, execution, null, InspectionType.FINAL, inspectorUser, now, null
            );

            zeroConformingInspection = QualityInspection.start(
                    UUID.randomUUID(), hp, execution, null, InspectionType.FINAL, inspectorUser, now, null
            );
            zeroConformingInspection.complete(
                    new BigDecimal("10.000"), BigDecimal.ZERO, new BigDecimal("10.000"), null, now
            );
        }

        @Test
        @DisplayName("3.1 QualityRelease válida creada con exactamente la cantidad conforme")
        void validQualityRelease() {
            UUID id = UUID.randomUUID();
            BigDecimal releasedQty = new BigDecimal("8.000");

            QualityRelease release = QualityRelease.create(
                    id, completedInspection, hp, releasedQty, supervisorUser, now, "Liberación aprobada"
            );

            assertThat(release.getId()).isEqualTo(id);
            assertThat(release.getInspection()).isSameAs(completedInspection);
            assertThat(release.getHp()).isSameAs(hp);
            assertThat(release.getReleasedQty()).isEqualTo(releasedQty);
            assertThat(release.getReleasedByUser()).isSameAs(supervisorUser);
            assertThat(release.getReleasedAt()).isEqualTo(now);
            assertThat(release.getNotes()).isEqualTo("Liberación aprobada");
            assertThat(release.getCreatedAt()).isEqualTo(now);
        }

        @Test
        @DisplayName("3.2 QualityRelease requiere inspección COMPLETED")
        void releaseRequiresCompletedInspection() {
            assertThatThrownBy(() -> QualityRelease.create(
                    UUID.randomUUID(), inProgressInspection, hp, new BigDecimal("8.000"), supervisorUser, now, null
            )).isInstanceOf(InvalidInspectionStateException.class)
                    .hasMessageContaining("Cannot release from an inspection that is not completed");
        }

        @Test
        @DisplayName("3.3 QualityRelease requiere conformingQty > 0")
        void releaseRequiresConformingQtyGreaterThanZero() {
            assertThatThrownBy(() -> QualityRelease.create(
                    UUID.randomUUID(), zeroConformingInspection, hp, BigDecimal.ZERO, supervisorUser, now, null
            )).isInstanceOf(InvalidQuantityException.class)
                    .hasMessageContaining("Inspection has no conforming quantity to release");
        }

        @Test
        @DisplayName("3.4 releasedQty debe coincidir exactamente con conformingQty")
        void releasedQtyMustMatchConformingQty() {
            assertThatThrownBy(() -> QualityRelease.create(
                    UUID.randomUUID(), completedInspection, hp, new BigDecimal("7.000"), supervisorUser, now, null
            )).isInstanceOf(InvalidQuantityException.class)
                    .hasMessageContaining("releasedQty must match inspection conformingQty");

            assertThatThrownBy(() -> QualityRelease.create(
                    UUID.randomUUID(), completedInspection, hp, new BigDecimal("9.000"), supervisorUser, now, null
            )).isInstanceOf(InvalidQuantityException.class)
                    .hasMessageContaining("releasedQty must match inspection conformingQty");
        }

        @Test
        @DisplayName("3.5 releasedQty debe ser mayor a cero")
        void releasedQtyMustBeGreaterThanZero() {
            QualityInspection zeroInsp = Mockito.mock(QualityInspection.class);
            when(zeroInsp.isCompleted()).thenReturn(true);
            when(zeroInsp.getConformingQty()).thenReturn(new BigDecimal("-1.000"));
            when(zeroInsp.getHp()).thenReturn(hp);

            assertThatThrownBy(() -> QualityRelease.create(
                    UUID.randomUUID(), zeroInsp, hp, new BigDecimal("-1.000"), supervisorUser, now, null
            )).isInstanceOf(InvalidQuantityException.class)
                    .hasMessageContaining("Inspection has no conforming quantity to release");
        }

        @Test
        @DisplayName("3.6 QualityRelease falla si HP no coincide con la de la inspección")
        void releaseFailsIfHpDoesNotMatchInspection() {
            Hp otherHp = Mockito.mock(Hp.class);

            assertThatThrownBy(() -> QualityRelease.create(
                    UUID.randomUUID(), completedInspection, otherHp, new BigDecimal("8.000"), supervisorUser, now, null
            )).isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("hp must match inspection hp");
        }

        @Test
        @DisplayName("3.7 equals y hashCode dependen exclusivamente del ID")
        void equalsAndHashCodeRelyOnId() {
            UUID id1 = UUID.randomUUID();
            UUID id2 = UUID.randomUUID();

            QualityRelease r1 = QualityRelease.create(id1, completedInspection, hp, new BigDecimal("8.000"), supervisorUser, now, null);
            QualityRelease r1Same = QualityRelease.create(id1, completedInspection, hp, new BigDecimal("8.000"), supervisorUser, now, null);
            QualityRelease r2 = QualityRelease.create(id2, completedInspection, hp, new BigDecimal("8.000"), supervisorUser, now, null);

            assertThat(r1).isEqualTo(r1Same);
            assertThat(r1.hashCode()).isEqualTo(r1Same.hashCode());
            assertThat(r1).isNotEqualTo(r2);
        }
    }

    @Nested
    @DisplayName("4. NonConformity Invariants")
    class NonConformityTests {

        private QualityInspection completedInspection;
        private QualityInspection inProgressInspection;

        @BeforeEach
        void setUpInspections() {
            completedInspection = QualityInspection.start(
                    UUID.randomUUID(), hp, execution, null, InspectionType.FINAL, inspectorUser, now, null
            );
            completedInspection.complete(
                    new BigDecimal("10.000"), new BigDecimal("7.000"), new BigDecimal("3.000"), null, now
            );

            inProgressInspection = QualityInspection.start(
                    UUID.randomUUID(), hp, execution, null, InspectionType.FINAL, inspectorUser, now, null
            );
        }

        @Test
        @DisplayName("4.1 NonConformity nace en estado PENDING con campos válidos y descripción trimmed")
        void validNonConformityCreation() {
            UUID id = UUID.randomUUID();
            NonConformity nc = NonConformity.create(
                    id,
                    completedInspection,
                    hp,
                    new BigDecimal("3.000"),
                    DefectCode.DIMENSION_FUERA_TOLERANCIA,
                    "  Diámetro fuera de cota  ",
                    inspectorUser,
                    now
            );

            assertThat(nc.getId()).isEqualTo(id);
            assertThat(nc.getInspection()).isSameAs(completedInspection);
            assertThat(nc.getHp()).isSameAs(hp);
            assertThat(nc.getAffectedQty()).isEqualTo(new BigDecimal("3.000"));
            assertThat(nc.getDefectCode()).isEqualTo(DefectCode.DIMENSION_FUERA_TOLERANCIA);
            assertThat(nc.getDescription()).isEqualTo("Diámetro fuera de cota");
            assertThat(nc.getDisposition()).isEqualTo(NonConformityDisposition.PENDING);
            assertThat(nc.getDisposedAt()).isNull();
            assertThat(nc.getDisposedByUser()).isNull();
            assertThat(nc.getCreatedByUser()).isSameAs(inspectorUser);
            assertThat(nc.getCreatedAt()).isEqualTo(now);
            assertThat(nc.getUpdatedAt()).isEqualTo(now);
            assertThat(nc.isPending()).isTrue();
            assertThat(nc.isDisposed()).isFalse();
        }

        @Test
        @DisplayName("4.2 NonConformity requiere inspección COMPLETED")
        void ncRequiresCompletedInspection() {
            assertThatThrownBy(() -> NonConformity.create(
                    UUID.randomUUID(),
                    inProgressInspection,
                    hp,
                    new BigDecimal("3.000"),
                    DefectCode.OTRO,
                    "Desc",
                    inspectorUser,
                    now
            )).isInstanceOf(InvalidInspectionStateException.class)
                    .hasMessageContaining("Cannot create NonConformity from an inspection that is not completed");
        }

        @Test
        @DisplayName("4.3A nonconformingQty = 4, affectedQty = 3 es válido (affectedQty < nonconformingQty)")
        void ncWithAffectedQtyLessThanNonconformingQtyIsValid() {
            QualityInspection insp4 = QualityInspection.start(
                    UUID.randomUUID(), hp, execution, null, InspectionType.FINAL, inspectorUser, now, null
            );
            insp4.complete(new BigDecimal("10.000"), new BigDecimal("6.000"), new BigDecimal("4.000"), null, now);

            NonConformity nc = NonConformity.create(
                    UUID.randomUUID(), insp4, hp, new BigDecimal("3.000"),
                    DefectCode.DIMENSION_FUERA_TOLERANCIA, "Defecto mayoritario", inspectorUser, now
            );

            assertThat(nc.getAffectedQty()).isEqualTo(new BigDecimal("3.000"));
            assertThat(nc.getDisposition()).isEqualTo(NonConformityDisposition.PENDING);
        }

        @Test
        @DisplayName("4.3B nonconformingQty = 4, affectedQty = 1 es válido (affectedQty < nonconformingQty)")
        void ncWithAnotherAffectedQtyLessThanNonconformingQtyIsValid() {
            QualityInspection insp4 = QualityInspection.start(
                    UUID.randomUUID(), hp, execution, null, InspectionType.FINAL, inspectorUser, now, null
            );
            insp4.complete(new BigDecimal("10.000"), new BigDecimal("6.000"), new BigDecimal("4.000"), null, now);

            NonConformity nc = NonConformity.create(
                    UUID.randomUUID(), insp4, hp, new BigDecimal("1.000"),
                    DefectCode.DANO_SUPERFICIAL_GOLPE, "Defecto menor", inspectorUser, now
            );

            assertThat(nc.getAffectedQty()).isEqualTo(new BigDecimal("1.000"));
            assertThat(nc.getDisposition()).isEqualTo(NonConformityDisposition.PENDING);
        }

        @Test
        @DisplayName("4.3C nonconformingQty = 4, affectedQty = 5 lanza InvalidQuantityException (affectedQty > nonconformingQty)")
        void ncWithAffectedQtyGreaterThanNonconformingQtyFails() {
            QualityInspection insp4 = QualityInspection.start(
                    UUID.randomUUID(), hp, execution, null, InspectionType.FINAL, inspectorUser, now, null
            );
            insp4.complete(new BigDecimal("10.000"), new BigDecimal("6.000"), new BigDecimal("4.000"), null, now);

            assertThatThrownBy(() -> NonConformity.create(
                    UUID.randomUUID(), insp4, hp, new BigDecimal("5.000"),
                    DefectCode.OTRO, "Desc", inspectorUser, now
            )).isInstanceOf(InvalidQuantityException.class)
                    .hasMessageContaining("affectedQty cannot exceed inspection nonconformingQty");
        }

        @Test
        @DisplayName("4.3D affectedQty == nonconformingQty es válido")
        void ncWithAffectedQtyEqualToNonconformingQtyIsValid() {
            QualityInspection insp4 = QualityInspection.start(
                    UUID.randomUUID(), hp, execution, null, InspectionType.FINAL, inspectorUser, now, null
            );
            insp4.complete(new BigDecimal("10.000"), new BigDecimal("6.000"), new BigDecimal("4.000"), null, now);

            NonConformity nc = NonConformity.create(
                    UUID.randomUUID(), insp4, hp, new BigDecimal("4.000"),
                    DefectCode.OTRO, "Desc", inspectorUser, now
            );

            assertThat(nc.getAffectedQty()).isEqualTo(new BigDecimal("4.000"));
        }

        @Test
        @DisplayName("4.3E affectedQty <= 0 lanza InvalidQuantityException")
        void ncWithNonPositiveAffectedQtyFails() {
            QualityInspection insp4 = QualityInspection.start(
                    UUID.randomUUID(), hp, execution, null, InspectionType.FINAL, inspectorUser, now, null
            );
            insp4.complete(new BigDecimal("10.000"), new BigDecimal("6.000"), new BigDecimal("4.000"), null, now);

            assertThatThrownBy(() -> NonConformity.create(
                    UUID.randomUUID(), insp4, hp, BigDecimal.ZERO,
                    DefectCode.OTRO, "Desc", inspectorUser, now
            )).isInstanceOf(InvalidQuantityException.class)
                    .hasMessageContaining("affectedQty must be greater than zero");

            assertThatThrownBy(() -> NonConformity.create(
                    UUID.randomUUID(), insp4, hp, new BigDecimal("-1.000"),
                    DefectCode.OTRO, "Desc", inspectorUser, now
            )).isInstanceOf(InvalidQuantityException.class)
                    .hasMessageContaining("affectedQty must be greater than zero");
        }

        @Test
        @DisplayName("4.4 NonConformity falla si la inspección no tiene piezas no conformes")
        void ncFailsIfInspectionHasNoNonconformingQty() {
            QualityInspection zeroNcInsp = QualityInspection.start(
                    UUID.randomUUID(), hp, execution, null, InspectionType.FINAL, inspectorUser, now, null
            );
            zeroNcInsp.complete(new BigDecimal("10.000"), new BigDecimal("10.000"), BigDecimal.ZERO, null, now);

            assertThatThrownBy(() -> NonConformity.create(
                    UUID.randomUUID(),
                    zeroNcInsp,
                    hp,
                    new BigDecimal("1.000"),
                    DefectCode.OTRO,
                    "Desc",
                    inspectorUser,
                    now
            )).isInstanceOf(InvalidQuantityException.class)
                    .hasMessageContaining("Inspection has no non-conforming quantity");
        }

        @Test
        @DisplayName("4.5 NonConformity falla si HP no coincide con la inspección")
        void ncFailsIfHpDoesNotMatch() {
            Hp otherHp = Mockito.mock(Hp.class);

            assertThatThrownBy(() -> NonConformity.create(
                    UUID.randomUUID(),
                    completedInspection,
                    otherHp,
                    new BigDecimal("3.000"),
                    DefectCode.OTRO,
                    "Desc",
                    inspectorUser,
                    now
            )).isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("hp must match inspection hp");
        }

        @Test
        @DisplayName("4.6 disposeRework transiciona de PENDING a REWORK y registra usuario y timestamp")
        void disposeReworkTransitionsSuccessfully() {
            NonConformity nc = NonConformity.create(
                    UUID.randomUUID(), completedInspection, hp, new BigDecimal("3.000"),
                    DefectCode.DIMENSION_FUERA_TOLERANCIA, "Desc", inspectorUser, now
            );

            Instant disposedAt = now.plus(1, ChronoUnit.HOURS);
            nc.disposeRework(supervisorUser, disposedAt);

            assertThat(nc.getDisposition()).isEqualTo(NonConformityDisposition.REWORK);
            assertThat(nc.getDisposedByUser()).isSameAs(supervisorUser);
            assertThat(nc.getDisposedAt()).isEqualTo(disposedAt);
            assertThat(nc.getUpdatedAt()).isEqualTo(disposedAt);
            assertThat(nc.isPending()).isFalse();
            assertThat(nc.isDisposed()).isTrue();
        }

        @Test
        @DisplayName("4.7 disposeScrap transiciona de PENDING a SCRAP y registra usuario y timestamp")
        void disposeScrapTransitionsSuccessfully() {
            NonConformity nc = NonConformity.create(
                    UUID.randomUUID(), completedInspection, hp, new BigDecimal("3.000"),
                    DefectCode.POROSIDAD_MATERIAL, "Desc", inspectorUser, now
            );

            Instant disposedAt = now.plus(1, ChronoUnit.HOURS);
            nc.disposeScrap(supervisorUser, disposedAt);

            assertThat(nc.getDisposition()).isEqualTo(NonConformityDisposition.SCRAP);
            assertThat(nc.getDisposedByUser()).isSameAs(supervisorUser);
            assertThat(nc.getDisposedAt()).isEqualTo(disposedAt);
            assertThat(nc.getUpdatedAt()).isEqualTo(disposedAt);
            assertThat(nc.isPending()).isFalse();
            assertThat(nc.isDisposed()).isTrue();
        }

        @Test
        @DisplayName("4.8 Prohibida la doble disposición (segundo dispose lanza excepción)")
        void doubleDispositionProhibited() {
            NonConformity nc = NonConformity.create(
                    UUID.randomUUID(), completedInspection, hp, new BigDecimal("3.000"),
                    DefectCode.DIMENSION_FUERA_TOLERANCIA, "Desc", inspectorUser, now
            );

            nc.disposeRework(supervisorUser, now);

            assertThatThrownBy(() -> nc.disposeRework(supervisorUser, now))
                    .isInstanceOf(NonConformityAlreadyDisposedException.class)
                    .hasMessageContaining("NonConformity already disposed with disposition: REWORK");

            assertThatThrownBy(() -> nc.disposeScrap(supervisorUser, now))
                    .isInstanceOf(NonConformityAlreadyDisposedException.class)
                    .hasMessageContaining("NonConformity already disposed with disposition: REWORK");
        }

        @Test
        @DisplayName("4.9 Prohibida la transición entre REWORK y SCRAP")
        void transitionBetweenReworkAndScrapProhibited() {
            NonConformity ncScrap = NonConformity.create(
                    UUID.randomUUID(), completedInspection, hp, new BigDecimal("3.000"),
                    DefectCode.POROSIDAD_MATERIAL, "Desc", inspectorUser, now
            );
            ncScrap.disposeScrap(supervisorUser, now);

            assertThatThrownBy(() -> ncScrap.disposeRework(supervisorUser, now))
                    .isInstanceOf(NonConformityAlreadyDisposedException.class)
                    .hasMessageContaining("NonConformity already disposed with disposition: SCRAP");
        }

        @Test
        @DisplayName("4.10 equals y hashCode dependen exclusivamente del ID")
        void equalsAndHashCodeRelyOnId() {
            UUID id1 = UUID.randomUUID();
            UUID id2 = UUID.randomUUID();

            NonConformity nc1 = NonConformity.create(id1, completedInspection, hp, new BigDecimal("3.000"), DefectCode.OTRO, "Desc", inspectorUser, now);
            NonConformity nc1Same = NonConformity.create(id1, completedInspection, hp, new BigDecimal("3.000"), DefectCode.OTRO, "Desc", inspectorUser, now);
            NonConformity nc2 = NonConformity.create(id2, completedInspection, hp, new BigDecimal("3.000"), DefectCode.OTRO, "Desc", inspectorUser, now);

            assertThat(nc1).isEqualTo(nc1Same);
            assertThat(nc1.hashCode()).isEqualTo(nc1Same.hashCode());
            assertThat(nc1).isNotEqualTo(nc2);
        }
    }

    @Nested
    @DisplayName("5. ReworkCycle Invariants")
    class ReworkCycleTests {

        private NonConformity reworkNc;
        private NonConformity pendingNc;
        private NonConformity scrapNc;

        @BeforeEach
        void setUpNcs() {
            QualityInspection inspection = QualityInspection.start(
                    UUID.randomUUID(), hp, execution, null, InspectionType.FINAL, inspectorUser, now, null
            );
            inspection.complete(new BigDecimal("10.000"), new BigDecimal("8.000"), new BigDecimal("2.000"), null, now);

            pendingNc = NonConformity.create(
                    UUID.randomUUID(), inspection, hp, new BigDecimal("2.000"), DefectCode.DIMENSION_FUERA_TOLERANCIA, "Desc", inspectorUser, now
            );

            reworkNc = NonConformity.create(
                    UUID.randomUUID(), inspection, hp, new BigDecimal("2.000"), DefectCode.DIMENSION_FUERA_TOLERANCIA, "Desc", inspectorUser, now
            );
            reworkNc.disposeRework(supervisorUser, now);

            scrapNc = NonConformity.create(
                    UUID.randomUUID(), inspection, hp, new BigDecimal("2.000"), DefectCode.DIMENSION_FUERA_TOLERANCIA, "Desc", inspectorUser, now
            );
            scrapNc.disposeScrap(supervisorUser, now);
        }

        @Test
        @DisplayName("5.1 ReworkCycle válido creado con disposition REWORK y cantidad exacta")
        void validReworkCycle() {
            UUID id = UUID.randomUUID();
            BigDecimal reworkQty = new BigDecimal("2.000");

            ReworkCycle cycle = ReworkCycle.create(id, reworkNc, hp, reworkQty, 1, supervisorUser, now);

            assertThat(cycle.getId()).isEqualTo(id);
            assertThat(cycle.getNonConformity()).isSameAs(reworkNc);
            assertThat(cycle.getHp()).isSameAs(hp);
            assertThat(cycle.getReworkQty()).isEqualTo(reworkQty);
            assertThat(cycle.getCycleNumber()).isEqualTo(1);
            assertThat(cycle.getCreatedByUser()).isSameAs(supervisorUser);
            assertThat(cycle.getCreatedAt()).isEqualTo(now);
            assertThat(cycle.getUpdatedAt()).isEqualTo(now);
        }

        @Test
        @DisplayName("5.2 ReworkCycle falla si la NC está en PENDING o SCRAP")
        void reworkCycleFailsIfNcNotRework() {
            assertThatThrownBy(() -> ReworkCycle.create(
                    UUID.randomUUID(), pendingNc, hp, new BigDecimal("2.000"), 1, supervisorUser, now
            )).isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("NonConformity disposition must be REWORK");

            assertThatThrownBy(() -> ReworkCycle.create(
                    UUID.randomUUID(), scrapNc, hp, new BigDecimal("2.000"), 1, supervisorUser, now
            )).isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("NonConformity disposition must be REWORK");
        }

        @Test
        @DisplayName("5.3 reworkQty debe coincidir con affectedQty de la NC")
        void reworkQtyMustMatchNcAffectedQty() {
            assertThatThrownBy(() -> ReworkCycle.create(
                    UUID.randomUUID(), reworkNc, hp, new BigDecimal("1.500"), 1, supervisorUser, now
            )).isInstanceOf(InvalidQuantityException.class)
                    .hasMessageContaining("reworkQty must match nonConformity affectedQty");
        }

        @Test
        @DisplayName("5.4 reworkQty debe ser mayor a cero")
        void reworkQtyMustBeGreaterThanZero() {
            NonConformity zeroNc = Mockito.mock(NonConformity.class);
            when(zeroNc.getDisposition()).thenReturn(NonConformityDisposition.REWORK);
            when(zeroNc.getAffectedQty()).thenReturn(BigDecimal.ZERO);
            when(zeroNc.getHp()).thenReturn(hp);

            assertThatThrownBy(() -> ReworkCycle.create(
                    UUID.randomUUID(), zeroNc, hp, BigDecimal.ZERO, 1, supervisorUser, now
            )).isInstanceOf(InvalidQuantityException.class)
                    .hasMessageContaining("reworkQty must be greater than zero");
        }

        @Test
        @DisplayName("5.5 cycleNumber debe ser mayor a cero")
        void cycleNumberMustBePositive() {
            assertThatThrownBy(() -> ReworkCycle.create(
                    UUID.randomUUID(), reworkNc, hp, new BigDecimal("2.000"), 0, supervisorUser, now
            )).isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("cycleNumber must be greater than zero");

            assertThatThrownBy(() -> ReworkCycle.create(
                    UUID.randomUUID(), reworkNc, hp, new BigDecimal("2.000"), -1, supervisorUser, now
            )).isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("cycleNumber must be greater than zero");
        }

        @Test
        @DisplayName("5.6 ReworkCycle falla si HP no coincide con la de la NC")
        void reworkCycleFailsIfHpDoesNotMatchNc() {
            Hp otherHp = Mockito.mock(Hp.class);

            assertThatThrownBy(() -> ReworkCycle.create(
                    UUID.randomUUID(), reworkNc, otherHp, new BigDecimal("2.000"), 1, supervisorUser, now
            )).isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("hp must match nonConformity hp");
        }

        @Test
        @DisplayName("5.7 equals y hashCode dependen exclusivamente del ID")
        void equalsAndHashCodeRelyOnId() {
            UUID id1 = UUID.randomUUID();
            UUID id2 = UUID.randomUUID();

            ReworkCycle c1 = ReworkCycle.create(id1, reworkNc, hp, new BigDecimal("2.000"), 1, supervisorUser, now);
            ReworkCycle c1Same = ReworkCycle.create(id1, reworkNc, hp, new BigDecimal("2.000"), 1, supervisorUser, now);
            ReworkCycle c2 = ReworkCycle.create(id2, reworkNc, hp, new BigDecimal("2.000"), 1, supervisorUser, now);

            assertThat(c1).isEqualTo(c1Same);
            assertThat(c1.hashCode()).isEqualTo(c1Same.hashCode());
            assertThat(c1).isNotEqualTo(c2);
        }
    }

    @Nested
    @DisplayName("6. ScrapRecord Invariants")
    class ScrapRecordTests {

        private NonConformity scrapNc;
        private NonConformity pendingNc;
        private NonConformity reworkNc;

        @BeforeEach
        void setUpNcs() {
            QualityInspection inspection = QualityInspection.start(
                    UUID.randomUUID(), hp, execution, null, InspectionType.FINAL, inspectorUser, now, null
            );
            inspection.complete(new BigDecimal("10.000"), new BigDecimal("6.000"), new BigDecimal("4.000"), null, now);

            pendingNc = NonConformity.create(
                    UUID.randomUUID(), inspection, hp, new BigDecimal("4.000"), DefectCode.POROSIDAD_MATERIAL, "Desc", inspectorUser, now
            );

            scrapNc = NonConformity.create(
                    UUID.randomUUID(), inspection, hp, new BigDecimal("4.000"), DefectCode.POROSIDAD_MATERIAL, "Desc", inspectorUser, now
            );
            scrapNc.disposeScrap(supervisorUser, now);

            reworkNc = NonConformity.create(
                    UUID.randomUUID(), inspection, hp, new BigDecimal("4.000"), DefectCode.POROSIDAD_MATERIAL, "Desc", inspectorUser, now
            );
            reworkNc.disposeRework(supervisorUser, now);
        }

        @Test
        @DisplayName("6.1 ScrapRecord válido creado con disposition SCRAP y cantidad exacta")
        void validScrapRecord() {
            UUID id = UUID.randomUUID();
            BigDecimal scrapQty = new BigDecimal("4.000");

            ScrapRecord scrap = ScrapRecord.create(
                    id, scrapNc, hp, scrapQty, "POROSIDAD_IRRECUPERABLE", "Pieza inutilizable", supervisorUser, now
            );

            assertThat(scrap.getId()).isEqualTo(id);
            assertThat(scrap.getNonConformity()).isSameAs(scrapNc);
            assertThat(scrap.getHp()).isSameAs(hp);
            assertThat(scrap.getScrapQty()).isEqualTo(scrapQty);
            assertThat(scrap.getReasonCode()).isEqualTo("POROSIDAD_IRRECUPERABLE");
            assertThat(scrap.getNotes()).isEqualTo("Pieza inutilizable");
            assertThat(scrap.getScrappedByUser()).isSameAs(supervisorUser);
            assertThat(scrap.getCreatedAt()).isEqualTo(now);
        }

        @Test
        @DisplayName("6.2 ScrapRecord falla si la NC está en PENDING o REWORK")
        void scrapRecordFailsIfNcNotScrap() {
            assertThatThrownBy(() -> ScrapRecord.create(
                    UUID.randomUUID(), pendingNc, hp, new BigDecimal("4.000"), "MOTIVO", null, supervisorUser, now
            )).isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("NonConformity disposition must be SCRAP");

            assertThatThrownBy(() -> ScrapRecord.create(
                    UUID.randomUUID(), reworkNc, hp, new BigDecimal("4.000"), "MOTIVO", null, supervisorUser, now
            )).isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("NonConformity disposition must be SCRAP");
        }

        @Test
        @DisplayName("6.3 scrapQty debe coincidir con affectedQty de la NC")
        void scrapQtyMustMatchNcAffectedQty() {
            assertThatThrownBy(() -> ScrapRecord.create(
                    UUID.randomUUID(), scrapNc, hp, new BigDecimal("3.500"), "MOTIVO", null, supervisorUser, now
            )).isInstanceOf(InvalidQuantityException.class)
                    .hasMessageContaining("scrapQty must match nonConformity affectedQty");
        }

        @Test
        @DisplayName("6.4 scrapQty debe ser mayor a cero")
        void scrapQtyMustBeGreaterThanZero() {
            NonConformity zeroNc = Mockito.mock(NonConformity.class);
            when(zeroNc.getDisposition()).thenReturn(NonConformityDisposition.SCRAP);
            when(zeroNc.getAffectedQty()).thenReturn(BigDecimal.ZERO);
            when(zeroNc.getHp()).thenReturn(hp);

            assertThatThrownBy(() -> ScrapRecord.create(
                    UUID.randomUUID(), zeroNc, hp, BigDecimal.ZERO, "MOTIVO", null, supervisorUser, now
            )).isInstanceOf(InvalidQuantityException.class)
                    .hasMessageContaining("scrapQty must be greater than zero");
        }

        @Test
        @DisplayName("6.5 reasonCode es obligatorio y no puede ser blanco")
        void reasonCodeCannotBeBlank() {
            assertThatThrownBy(() -> ScrapRecord.create(
                    UUID.randomUUID(), scrapNc, hp, new BigDecimal("4.000"), null, null, supervisorUser, now
            )).isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("reasonCode must not be null or blank");

            assertThatThrownBy(() -> ScrapRecord.create(
                    UUID.randomUUID(), scrapNc, hp, new BigDecimal("4.000"), "   ", null, supervisorUser, now
            )).isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("reasonCode must not be null or blank");
        }

        @Test
        @DisplayName("6.6 ScrapRecord falla si HP no coincide con la de la NC")
        void scrapRecordFailsIfHpDoesNotMatchNc() {
            Hp otherHp = Mockito.mock(Hp.class);

            assertThatThrownBy(() -> ScrapRecord.create(
                    UUID.randomUUID(), scrapNc, otherHp, new BigDecimal("4.000"), "MOTIVO", null, supervisorUser, now
            )).isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("hp must match nonConformity hp");
        }

        @Test
        @DisplayName("6.7 equals y hashCode dependen exclusivamente del ID")
        void equalsAndHashCodeRelyOnId() {
            UUID id1 = UUID.randomUUID();
            UUID id2 = UUID.randomUUID();

            ScrapRecord s1 = ScrapRecord.create(id1, scrapNc, hp, new BigDecimal("4.000"), "MOTIVO", null, supervisorUser, now);
            ScrapRecord s1Same = ScrapRecord.create(id1, scrapNc, hp, new BigDecimal("4.000"), "MOTIVO", null, supervisorUser, now);
            ScrapRecord s2 = ScrapRecord.create(id2, scrapNc, hp, new BigDecimal("4.000"), "MOTIVO", null, supervisorUser, now);

            assertThat(s1).isEqualTo(s1Same);
            assertThat(s1.hashCode()).isEqualTo(s1Same.hashCode());
            assertThat(s1).isNotEqualTo(s2);
        }
    }
}
