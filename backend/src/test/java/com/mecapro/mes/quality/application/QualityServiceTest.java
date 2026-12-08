package com.mecapro.mes.quality.application;

import com.mecapro.mes.execution.domain.OperationExecution;
import com.mecapro.mes.execution.domain.OperationExecutionStatus;
import com.mecapro.mes.execution.infrastructure.OperationExecutionRepository;
import com.mecapro.mes.identity.domain.User;
import com.mecapro.mes.identity.domain.UserStatus;
import com.mecapro.mes.identity.domain.Worker;
import com.mecapro.mes.identity.infrastructure.UserRepository;
import com.mecapro.mes.organization.domain.*;
import com.mecapro.mes.planning.domain.OperationSchedule;
import com.mecapro.mes.production.domain.*;
import com.mecapro.mes.production.infrastructure.HpRepository;
import com.mecapro.mes.production.infrastructure.OperationRepository;
import com.mecapro.mes.quality.application.dto.*;
import com.mecapro.mes.quality.application.exception.*;
import com.mecapro.mes.quality.domain.*;
import com.mecapro.mes.quality.domain.exception.InvalidQuantityException;
import com.mecapro.mes.quality.domain.exception.NonConformityAlreadyDisposedException;
import com.mecapro.mes.quality.infrastructure.*;
import com.mecapro.mes.resources.domain.Device;
import com.mecapro.mes.resources.domain.DeviceStatus;
import com.mecapro.mes.resources.domain.DeviceType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("QualityService & QualityQueryService Application Tests")
class QualityServiceTest {

    @Mock
    private QualityInspectionRepository inspectionRepository;
    @Mock
    private QualityMeasurementRepository measurementRepository;
    @Mock
    private QualityReleaseRepository releaseRepository;
    @Mock
    private NonConformityRepository nonConformityRepository;
    @Mock
    private ReworkCycleRepository reworkCycleRepository;
    @Mock
    private ScrapRecordRepository scrapRecordRepository;
    @Mock
    private HpRepository hpRepository;
    @Mock
    private OperationRepository operationRepository;
    @Mock
    private OperationExecutionRepository executionRepository;
    @Mock
    private UserRepository userRepository;

    private Clock clock;
    private Instant now;
    private QualityService qualityService;
    private QualityQueryService qualityQueryService;

    private User inspector;
    private User supervisor;
    private Company company;
    private Plant plant;
    private WorkOrder workOrder;
    private Hp hp;
    private Operation operation1;
    private OperationExecution execution1;

    @BeforeEach
    void setUp() {
        now = Instant.parse("2026-09-20T10:00:00Z");
        clock = Clock.fixed(now, ZoneId.of("UTC"));

        qualityService = new QualityService(
                inspectionRepository,
                measurementRepository,
                releaseRepository,
                nonConformityRepository,
                reworkCycleRepository,
                scrapRecordRepository,
                hpRepository,
                operationRepository,
                executionRepository,
                userRepository,
                clock
        );

        qualityQueryService = new QualityQueryService(
                hpRepository,
                inspectionRepository,
                measurementRepository,
                releaseRepository,
                nonConformityRepository,
                reworkCycleRepository,
                scrapRecordRepository,
                operationRepository
        );

        company = new Company(UUID.randomUUID(), "COMP-1", "Empresa 1", "TAX-1", true, now, now);
        plant = new Plant(UUID.randomUUID(), company, "PL-1", "Planta 1", "Desc", "Loc", PlantStatus.ACTIVA, now, now);
        Area area = new Area(UUID.randomUUID(), plant, "AR-1", "Area 1", AreaType.MECANIZADO, AreaStatus.ACTIVA, now, now);
        Workstation workstation = new Workstation(UUID.randomUUID(), area, "WS-1", "Workstation 1", WorkstationType.MAQUINA_CNC, WorkstationStatus.ACTIVA, now, now);
        Device device = new Device(UUID.randomUUID(), company, "DEV-1", "Tablet 1", DeviceType.TABLET, DeviceStatus.ACTIVE, "hash", now, now, now);
        Shift shift = new Shift(UUID.randomUUID(), company, "SH-1", "Turno 1", java.time.LocalTime.of(7, 0), java.time.LocalTime.of(15, 30), true, now);
        Worker worker = new Worker(UUID.randomUUID(), company, "W-1", "Juan", "Perez", "12345678", true, now, now);

        inspector = new User(UUID.randomUUID(), company, worker, "inspector", "hash", UserStatus.ACTIVE, now, now);
        supervisor = new User(UUID.randomUUID(), company, worker, "supervisor", "hash", UserStatus.ACTIVE, now, now);

        workOrder = new WorkOrder(
                UUID.randomUUID(), company, plant, null, "OT-100",
                UUID.randomUUID(), WorkOrderOrigin.INTERNAL,
                null, "Desc", new BigDecimal("10.000"), "UND", now, null, WorkOrderStatus.CONFIRMED, supervisor, now, now
        );

        hp = new Hp(
                UUID.randomUUID(), workOrder, "HP-100", 1, new BigDecimal("10.000"),
                "UND", HpPriority.NORMAL, HpStatus.PRODUCTION_COMPLETED, "Desc", supervisor, now, now
        );

        operation1 = new Operation(
                UUID.randomUUID(), hp, 10, "OP-10", "TORNEADO", "Torneado", 60, OperationStatus.COMPLETED, supervisor, now, now
        );

        OperationSchedule schedule = new OperationSchedule(
                UUID.randomUUID(), operation1, workstation, shift, null, java.time.LocalDate.now(), 1, supervisor, now, now, now
        );

        execution1 = OperationExecution.start(
                UUID.randomUUID(), operation1, schedule, workstation, null, device, worker, supervisor, shift, now.minusSeconds(3600)
        );
        execution1.complete(new BigDecimal("10.000"), now);
    }

    @Nested
    @DisplayName("1. startInspection tests")
    class StartInspectionTests {

        @Test
        @DisplayName("1. start FINAL inspection successful when HP is PRODUCTION_COMPLETED and no active inspection exists")
        void startInspection_final_successful() {
            when(hpRepository.findByIdForUpdate(hp.getId())).thenReturn(Optional.of(hp));
            when(inspectionRepository.existsActiveByHpId(hp.getId())).thenReturn(false);
            when(userRepository.findById(inspector.getId())).thenReturn(Optional.of(inspector));
            when(reworkCycleRepository.findByHpIdOrderByCycleNumberAsc(hp.getId())).thenReturn(List.of());
            when(executionRepository.findCompletedByHpIdOrderByCompletedAtDesc(hp.getId(), OperationExecutionStatus.COMPLETED))
                    .thenReturn(List.of(execution1));
            when(inspectionRepository.saveAndFlush(any(QualityInspection.class))).thenAnswer(inv -> inv.getArgument(0));

            StartInspectionCommand cmd = new StartInspectionCommand(hp.getId(), inspector.getId(), "Observations", now);
            QualityInspection inspection = qualityService.startInspection(cmd);

            assertThat(inspection).isNotNull();
            assertThat(inspection.getInspectionType()).isEqualTo(InspectionType.FINAL);
            assertThat(inspection.getStatus()).isEqualTo(InspectionStatus.IN_PROGRESS);
            assertThat(inspection.getHp()).isEqualTo(hp);
            assertThat(inspection.getLastExecution()).isEqualTo(execution1);
            assertThat(inspection.getReworkCycle()).isNull();
            assertThat(inspection.getInspectorUser()).isEqualTo(inspector);
        }

        @Test
        @DisplayName("2. rechazar startInspection cuando HP no está en PRODUCTION_COMPLETED")
        void startInspection_hpNotProductionCompleted_throwsInvalidQualityLifecycleStateException() {
            hp.setStatus(HpStatus.IN_PRODUCTION);
            when(hpRepository.findByIdForUpdate(hp.getId())).thenReturn(Optional.of(hp));

            StartInspectionCommand cmd = new StartInspectionCommand(hp.getId(), inspector.getId());
            assertThatThrownBy(() -> qualityService.startInspection(cmd))
                    .isInstanceOf(InvalidQualityLifecycleStateException.class)
                    .hasMessageContaining("PRODUCTION_COMPLETED");
        }

        @Test
        @DisplayName("3. rechazar startInspection cuando ya existe una inspección activa (IN_PROGRESS) para esa HP")
        void startInspection_activeInspectionExists_throwsActiveInspectionConflictException() {
            when(hpRepository.findByIdForUpdate(hp.getId())).thenReturn(Optional.of(hp));
            when(inspectionRepository.existsActiveByHpId(hp.getId())).thenReturn(true);

            StartInspectionCommand cmd = new StartInspectionCommand(hp.getId(), inspector.getId());
            assertThatThrownBy(() -> qualityService.startInspection(cmd))
                    .isInstanceOf(ActiveInspectionConflictException.class)
                    .hasMessageContaining(hp.getCode());
        }

        @Test
        @DisplayName("4. REWORK_REINSPECTION resuelve last execution del rework cuando existe ReworkCycle completado pendiente de reinspección")
        void startInspection_reworkReinspection_resolvesReworkExecution() {
            when(hpRepository.findByIdForUpdate(hp.getId())).thenReturn(Optional.of(hp));
            when(inspectionRepository.existsActiveByHpId(hp.getId())).thenReturn(false);
            when(userRepository.findById(inspector.getId())).thenReturn(Optional.of(inspector));

            QualityInspection completedInsp = QualityInspection.start(
                    UUID.randomUUID(), hp, execution1, null, InspectionType.FINAL, inspector, now.minusSeconds(600), null
            );
            completedInsp.complete(new BigDecimal("10.000"), new BigDecimal("8.000"), new BigDecimal("2.000"), "Parcial", now);

            NonConformity nc = NonConformity.create(
                    UUID.randomUUID(), completedInsp, hp, new BigDecimal("2.000"),
                    DefectCode.DIMENSION_FUERA_TOLERANCIA, "Desc", inspector, now
            );
            nc.disposeRework(supervisor, now);
            ReworkCycle rc = ReworkCycle.create(UUID.randomUUID(), nc, hp, new BigDecimal("2.000"), 1, supervisor, now);

            Operation reworkOp = new Operation(
                    UUID.randomUUID(), hp, 20, "OP-R20", "REWORK", "Reproceso", 30, OperationStatus.COMPLETED, supervisor, now, now, rc
            );

            OperationExecution reworkExec = OperationExecution.start(
                    UUID.randomUUID(), reworkOp, mock(OperationSchedule.class), mock(Workstation.class), null, mock(Device.class), mock(Worker.class), supervisor, mock(Shift.class), now.minusSeconds(1800)
            );
            reworkExec.complete(new BigDecimal("2.000"), now);

            when(reworkCycleRepository.findByHpIdOrderByCycleNumberAsc(hp.getId())).thenReturn(List.of(rc));
            when(operationRepository.findByReworkCycleId(rc.getId())).thenReturn(Optional.of(reworkOp));
            when(inspectionRepository.existsByReworkCycleId(rc.getId())).thenReturn(false);
            when(executionRepository.findTopByOperationIdAndStatusOrderByCompletedAtDesc(reworkOp.getId(), OperationExecutionStatus.COMPLETED))
                    .thenReturn(Optional.of(reworkExec));
            when(inspectionRepository.saveAndFlush(any(QualityInspection.class))).thenAnswer(inv -> inv.getArgument(0));

            StartInspectionCommand cmd = new StartInspectionCommand(hp.getId(), inspector.getId());
            QualityInspection inspection = qualityService.startInspection(cmd);

            assertThat(inspection.getInspectionType()).isEqualTo(InspectionType.REWORK_REINSPECTION);
            assertThat(inspection.getReworkCycle()).isEqualTo(rc);
            assertThat(inspection.getLastExecution()).isEqualTo(reworkExec);
        }
    }

    @Nested
    @DisplayName("2. completeInspection tests")
    class CompleteInspectionTests {

        private QualityInspection inProgressInspection;

        @BeforeEach
        void setUp() {
            inProgressInspection = QualityInspection.start(
                    UUID.randomUUID(), hp, execution1, null, InspectionType.FINAL, inspector, now.minusSeconds(600), null
            );
        }

        @Test
        @DisplayName("5. complete conforming: inspected=10, conforming=10, nonconforming=0 -> result CONFORMING")
        void completeInspection_conforming_successful() {
            when(inspectionRepository.findByIdForUpdate(inProgressInspection.getId())).thenReturn(Optional.of(inProgressInspection));
            when(inspectionRepository.saveAndFlush(any(QualityInspection.class))).thenAnswer(inv -> inv.getArgument(0));

            CompleteInspectionCommand cmd = new CompleteInspectionCommand(
                    inProgressInspection.getId(), new BigDecimal("10.000"), new BigDecimal("10.000"), BigDecimal.ZERO, "Todo ok", null, now
            );
            QualityInspection completed = qualityService.completeInspection(cmd);

            assertThat(completed.getStatus()).isEqualTo(InspectionStatus.COMPLETED);
            assertThat(completed.getResult()).isEqualTo(InspectionResult.CONFORMING);
            assertThat(completed.getInspectedQty()).isEqualByComparingTo("10.000");
            assertThat(completed.getConformingQty()).isEqualByComparingTo("10.000");
            assertThat(completed.getNonconformingQty()).isEqualByComparingTo("0.000");
        }

        @Test
        @DisplayName("6. complete partial: inspected=10, conforming=8, nonconforming=2 -> result PARTIALLY_CONFORMING")
        void completeInspection_partiallyConforming_successful() {
            when(inspectionRepository.findByIdForUpdate(inProgressInspection.getId())).thenReturn(Optional.of(inProgressInspection));
            when(inspectionRepository.saveAndFlush(any(QualityInspection.class))).thenAnswer(inv -> inv.getArgument(0));

            CompleteInspectionCommand cmd = new CompleteInspectionCommand(
                    inProgressInspection.getId(), new BigDecimal("10.000"), new BigDecimal("8.000"), new BigDecimal("2.000"), "Parcial", null, now
            );
            QualityInspection completed = qualityService.completeInspection(cmd);

            assertThat(completed.getStatus()).isEqualTo(InspectionStatus.COMPLETED);
            assertThat(completed.getResult()).isEqualTo(InspectionResult.PARTIALLY_CONFORMING);
        }

        @Test
        @DisplayName("7. complete nonconforming: inspected=10, conforming=0, nonconforming=10 -> result NON_CONFORMING")
        void completeInspection_nonConforming_successful() {
            when(inspectionRepository.findByIdForUpdate(inProgressInspection.getId())).thenReturn(Optional.of(inProgressInspection));
            when(inspectionRepository.saveAndFlush(any(QualityInspection.class))).thenAnswer(inv -> inv.getArgument(0));

            CompleteInspectionCommand cmd = new CompleteInspectionCommand(
                    inProgressInspection.getId(), new BigDecimal("10.000"), BigDecimal.ZERO, new BigDecimal("10.000"), "Rechazo total", null, now
            );
            QualityInspection completed = qualityService.completeInspection(cmd);

            assertThat(completed.getStatus()).isEqualTo(InspectionStatus.COMPLETED);
            assertThat(completed.getResult()).isEqualTo(InspectionResult.NON_CONFORMING);
        }

        @Test
        @DisplayName("8. inspectedQty debe == lastExecution.processedQty (rechazar si difiere)")
        void completeInspection_inspectedQtyMismatch_throwsInvalidQuantityException() {
            when(inspectionRepository.findByIdForUpdate(inProgressInspection.getId())).thenReturn(Optional.of(inProgressInspection));

            CompleteInspectionCommand cmd = new CompleteInspectionCommand(
                    inProgressInspection.getId(), new BigDecimal("9.000"), new BigDecimal("9.000"), BigDecimal.ZERO, "Mismatch", null, now
            );
            assertThatThrownBy(() -> qualityService.completeInspection(cmd))
                    .isInstanceOf(InvalidQuantityException.class)
                    .hasMessageContaining("processed quantity");
        }

        @Test
        @DisplayName("9. measurements NUMERIC y ATTRIBUTE persistidas en la misma transacción")
        void completeInspection_measurementsPersisted() {
            when(inspectionRepository.findByIdForUpdate(inProgressInspection.getId())).thenReturn(Optional.of(inProgressInspection));
            when(inspectionRepository.saveAndFlush(any(QualityInspection.class))).thenAnswer(inv -> inv.getArgument(0));

            List<MeasurementItemInput> measurements = List.of(
                    MeasurementItemInput.numeric("Diámetro", new BigDecimal("25.0000"), new BigDecimal("24.9000"), new BigDecimal("25.1000"), new BigDecimal("25.0200"), true, "Conforme"),
                    MeasurementItemInput.attribute("Acabado", "Liso sin rebabas", true, "Visual")
            );

            CompleteInspectionCommand cmd = new CompleteInspectionCommand(
                    inProgressInspection.getId(), new BigDecimal("10.000"), new BigDecimal("10.000"), BigDecimal.ZERO, "Con ensayos", measurements, now
            );
            qualityService.completeInspection(cmd);

            verify(measurementRepository, times(2)).save(any(QualityMeasurement.class));
        }

        @Test
        @DisplayName("10. rechazar complete dos veces (cuando status ya es COMPLETED)")
        void completeInspection_alreadyCompleted_throwsInvalidQualityLifecycleStateException() {
            inProgressInspection.complete(new BigDecimal("10.000"), new BigDecimal("10.000"), BigDecimal.ZERO, "Done", now);
            when(inspectionRepository.findByIdForUpdate(inProgressInspection.getId())).thenReturn(Optional.of(inProgressInspection));

            CompleteInspectionCommand cmd = new CompleteInspectionCommand(
                    inProgressInspection.getId(), new BigDecimal("10.000"), new BigDecimal("10.000"), BigDecimal.ZERO, "Repeat", null, now
            );
            assertThatThrownBy(() -> qualityService.completeInspection(cmd))
                    .isInstanceOf(InvalidQualityLifecycleStateException.class)
                    .hasMessageContaining("IN_PROGRESS");
        }
    }

    @Nested
    @DisplayName("3. releaseInspection tests")
    class ReleaseInspectionTests {

        private QualityInspection completedInspection;

        @BeforeEach
        void setUp() {
            completedInspection = QualityInspection.start(
                    UUID.randomUUID(), hp, execution1, null, InspectionType.FINAL, inspector, now.minusSeconds(600), null
            );
            completedInspection.complete(new BigDecimal("10.000"), new BigDecimal("8.000"), new BigDecimal("2.000"), "Completada", now);
        }

        @Test
        @DisplayName("11. release conforming exitoso: crea QualityRelease con releasedQty == inspection.conformingQty")
        void releaseInspection_conforming_successful() {
            when(inspectionRepository.findByIdForUpdate(completedInspection.getId())).thenReturn(Optional.of(completedInspection));
            when(releaseRepository.existsByInspectionId(completedInspection.getId())).thenReturn(false);
            when(userRepository.findById(supervisor.getId())).thenReturn(Optional.of(supervisor));
            when(releaseRepository.saveAndFlush(any(QualityRelease.class))).thenAnswer(inv -> inv.getArgument(0));

            ReleaseInspectionCommand cmd = new ReleaseInspectionCommand(completedInspection.getId(), supervisor.getId(), "Liberado OK", now);
            QualityRelease release = qualityService.releaseInspection(cmd);

            assertThat(release).isNotNull();
            assertThat(release.getReleasedQty()).isEqualByComparingTo("8.000");
            assertThat(release.getReleasedByUser()).isEqualTo(supervisor);
            assertThat(release.getInspection()).isEqualTo(completedInspection);
            assertThat(release.getHp()).isEqualTo(hp);
        }

        @Test
        @DisplayName("12. release parcial inspection libera exactamente conformingQty (no plannedQty ni cantidad arbitraria)")
        void releaseInspection_partial_exactConformingQty() {
            when(inspectionRepository.findByIdForUpdate(completedInspection.getId())).thenReturn(Optional.of(completedInspection));
            when(releaseRepository.existsByInspectionId(completedInspection.getId())).thenReturn(false);
            when(userRepository.findById(supervisor.getId())).thenReturn(Optional.of(supervisor));
            when(releaseRepository.saveAndFlush(any(QualityRelease.class))).thenAnswer(inv -> inv.getArgument(0));

            ReleaseInspectionCommand cmd = new ReleaseInspectionCommand(completedInspection.getId(), supervisor.getId(), "Parcial");
            QualityRelease release = qualityService.releaseInspection(cmd);

            assertThat(release.getReleasedQty()).isEqualByComparingTo("8.000");
            assertThat(release.getReleasedQty()).isNotEqualByComparingTo(hp.getPlannedQty());
        }

        @Test
        @DisplayName("13. rechazar release duplicado si ya existe QualityRelease para la inspección")
        void releaseInspection_duplicateRelease_throwsQualityReleaseAlreadyExistsException() {
            when(inspectionRepository.findByIdForUpdate(completedInspection.getId())).thenReturn(Optional.of(completedInspection));
            when(releaseRepository.existsByInspectionId(completedInspection.getId())).thenReturn(true);

            ReleaseInspectionCommand cmd = new ReleaseInspectionCommand(completedInspection.getId(), supervisor.getId(), "Dup");
            assertThatThrownBy(() -> qualityService.releaseInspection(cmd))
                    .isInstanceOf(QualityReleaseAlreadyExistsException.class)
                    .hasMessageContaining("already exists");
        }

        @Test
        @DisplayName("14. rechazar release en inspection sin conformingQty (conformingQty = 0)")
        void releaseInspection_noConformingQty_throwsInvalidQualityLifecycleStateException() {
            QualityInspection nonConformingInsp = QualityInspection.start(
                    UUID.randomUUID(), hp, execution1, null, InspectionType.FINAL, inspector, now.minusSeconds(600), null
            );
            nonConformingInsp.complete(new BigDecimal("10.000"), BigDecimal.ZERO, new BigDecimal("10.000"), "0 conformes", now);
            when(inspectionRepository.findByIdForUpdate(nonConformingInsp.getId())).thenReturn(Optional.of(nonConformingInsp));

            ReleaseInspectionCommand cmd = new ReleaseInspectionCommand(nonConformingInsp.getId(), supervisor.getId(), "Zero");
            assertThatThrownBy(() -> qualityService.releaseInspection(cmd))
                    .isInstanceOf(InvalidQualityLifecycleStateException.class)
                    .hasMessageContaining("conforming quantity");
        }
    }

    @Nested
    @DisplayName("4. createNonConformity tests")
    class CreateNonConformityTests {

        private QualityInspection completedInspection;

        @BeforeEach
        void setUp() {
            completedInspection = QualityInspection.start(
                    UUID.randomUUID(), hp, execution1, null, InspectionType.FINAL, inspector, now.minusSeconds(600), null
            );
            completedInspection.complete(new BigDecimal("10.000"), new BigDecimal("6.000"), new BigDecimal("4.000"), "Parcial", now);
        }

        @Test
        @DisplayName("15. crear NC parcial exitoso")
        void createNonConformity_partial_successful() {
            when(inspectionRepository.findByIdForUpdate(completedInspection.getId())).thenReturn(Optional.of(completedInspection));
            when(nonConformityRepository.sumAffectedQtyByInspectionId(completedInspection.getId())).thenReturn(BigDecimal.ZERO);
            when(userRepository.findById(inspector.getId())).thenReturn(Optional.of(inspector));
            when(nonConformityRepository.saveAndFlush(any(NonConformity.class))).thenAnswer(inv -> inv.getArgument(0));

            CreateNonConformityCommand cmd = new CreateNonConformityCommand(
                    completedInspection.getId(), new BigDecimal("3.000"), DefectCode.DIMENSION_FUERA_TOLERANCIA, "Diámetro fuera de cota", inspector.getId()
            );
            NonConformity nc = qualityService.createNonConformity(cmd);

            assertThat(nc).isNotNull();
            assertThat(nc.getAffectedQty()).isEqualByComparingTo("3.000");
            assertThat(nc.getDisposition()).isEqualTo(NonConformityDisposition.PENDING);
        }

        @Test
        @DisplayName("16. crear múltiples NC mientras sum <= nonconformingQty")
        void createNonConformity_multiple_withinLimit_successful() {
            when(inspectionRepository.findByIdForUpdate(completedInspection.getId())).thenReturn(Optional.of(completedInspection));
            when(nonConformityRepository.sumAffectedQtyByInspectionId(completedInspection.getId()))
                    .thenReturn(new BigDecimal("3.000")); // NC1 ya tiene 3
            when(userRepository.findById(inspector.getId())).thenReturn(Optional.of(inspector));
            when(nonConformityRepository.saveAndFlush(any(NonConformity.class))).thenAnswer(inv -> inv.getArgument(0));

            // NC2 con 1 -> total 4 == nonconformingQty (4)
            CreateNonConformityCommand cmd = new CreateNonConformityCommand(
                    completedInspection.getId(), new BigDecimal("1.000"), DefectCode.POROSIDAD_MATERIAL, "Porosidad", inspector.getId()
            );
            NonConformity nc = qualityService.createNonConformity(cmd);

            assertThat(nc).isNotNull();
            assertThat(nc.getAffectedQty()).isEqualByComparingTo("1.000");
        }

        @Test
        @DisplayName("17. rechazar sobrecobertura cuando existingAffected + affectedQty > nonconformingQty")
        void createNonConformity_coverageExceeded_throwsNonConformityCoverageExceededException() {
            when(inspectionRepository.findByIdForUpdate(completedInspection.getId())).thenReturn(Optional.of(completedInspection));
            when(nonConformityRepository.sumAffectedQtyByInspectionId(completedInspection.getId()))
                    .thenReturn(new BigDecimal("3.000")); // NC1 ya tiene 3

            // NC2 con 2 -> total 5 > nonconformingQty (4)
            CreateNonConformityCommand cmd = new CreateNonConformityCommand(
                    completedInspection.getId(), new BigDecimal("2.000"), DefectCode.POROSIDAD_MATERIAL, "Exceso", inspector.getId()
            );
            assertThatThrownBy(() -> qualityService.createNonConformity(cmd))
                    .isInstanceOf(NonConformityCoverageExceededException.class)
                    .hasMessageContaining("exceed");
        }
    }

    @Nested
    @DisplayName("5. disposition REWORK tests")
    class DispositionReworkTests {

        private NonConformity pendingNc;

        @BeforeEach
        void setUp() {
            QualityInspection completedInspection = QualityInspection.start(
                    UUID.randomUUID(), hp, execution1, null, InspectionType.FINAL, inspector, now.minusSeconds(600), null
            );
            completedInspection.complete(new BigDecimal("10.000"), new BigDecimal("8.000"), new BigDecimal("2.000"), "Parcial", now);

            pendingNc = NonConformity.create(
                    UUID.randomUUID(), completedInspection, hp, new BigDecimal("2.000"),
                    DefectCode.DIMENSION_FUERA_TOLERANCIA, "Fuera de cota", inspector, now
            );
        }

        @Test
        @DisplayName("18..24. disposition REWORK: crea ReworkCycle, 1 Operation, misma HP, sequence max+10, code OP-R{seq}, HP IN_PRODUCTION, sin schedule")
        void disposeRework_successful() {
            when(nonConformityRepository.findHpIdById(pendingNc.getId())).thenReturn(Optional.of(hp.getId()));
            when(hpRepository.findByIdForUpdate(hp.getId())).thenReturn(Optional.of(hp));
            when(nonConformityRepository.findByIdForUpdate(pendingNc.getId())).thenReturn(Optional.of(pendingNc));
            when(userRepository.findById(supervisor.getId())).thenReturn(Optional.of(supervisor));
            when(reworkCycleRepository.findByHpIdOrderByCycleNumberAsc(hp.getId())).thenReturn(List.of());
            when(operationRepository.findByHpIdOrderBySequenceNoAsc(hp.getId())).thenReturn(List.of(operation1)); // max sequence = 10

            when(reworkCycleRepository.save(any(ReworkCycle.class))).thenAnswer(inv -> inv.getArgument(0));
            when(operationRepository.save(any(Operation.class))).thenAnswer(inv -> inv.getArgument(0));
            when(hpRepository.saveAndFlush(hp)).thenReturn(hp);

            DisposeReworkCommand cmd = new DisposeReworkCommand(
                    pendingNc.getId(), "Reprocesar diámetro en torno", 30, supervisor.getId(), now
            );
            ReworkCycle rc = qualityService.disposeNonConformityAsRework(cmd);

            // 18. ReworkCycle creado
            assertThat(rc).isNotNull();
            assertThat(rc.getReworkQty()).isEqualByComparingTo("2.000");
            assertThat(rc.getCycleNumber()).isEqualTo(1);
            assertThat(pendingNc.getDisposition()).isEqualTo(NonConformityDisposition.REWORK);

            // 19..22. Operation creada con atributos correctos
            ArgumentCaptor<Operation> opCaptor = ArgumentCaptor.forClass(Operation.class);
            verify(operationRepository).save(opCaptor.capture());
            Operation reworkOp = opCaptor.getValue();

            assertThat(reworkOp.getHp()).isEqualTo(hp); // 20. misma HP
            assertThat(reworkOp.getSequenceNo()).isEqualTo(20); // 21. max (10) + 10 = 20
            assertThat(reworkOp.getCode()).isEqualTo("OP-R20"); // 22. OP-R{seq}
            assertThat(reworkOp.getOperationType()).isEqualTo("REWORK");
            assertThat(reworkOp.getDescription()).isEqualTo("Reprocesar diámetro en torno");
            assertThat(reworkOp.getStatus()).isEqualTo(OperationStatus.READY);
            assertThat(reworkOp.getReworkCycle()).isEqualTo(rc);

            // 23. HP -> IN_PRODUCTION
            assertThat(hp.getStatus()).isEqualTo(HpStatus.IN_PRODUCTION);
            verify(hpRepository).saveAndFlush(hp);

            // 24. No schedule creado automáticamente
            verifyNoInteractions(executionRepository);
        }

        @Test
        @DisplayName("rechazar disposition REWORK cuando NC ya fue dispuesta")
        void disposeRework_alreadyDisposed_throwsNonConformityAlreadyDisposedException() {
            pendingNc.disposeRework(supervisor, now);
            when(nonConformityRepository.findHpIdById(pendingNc.getId())).thenReturn(Optional.of(hp.getId()));
            when(hpRepository.findByIdForUpdate(hp.getId())).thenReturn(Optional.of(hp));
            when(nonConformityRepository.findByIdForUpdate(pendingNc.getId())).thenReturn(Optional.of(pendingNc));

            DisposeReworkCommand cmd = new DisposeReworkCommand(pendingNc.getId(), "Reproceso", 30, supervisor.getId());
            assertThatThrownBy(() -> qualityService.disposeNonConformityAsRework(cmd))
                    .isInstanceOf(NonConformityAlreadyDisposedException.class)
                    .hasMessageContaining("already disposed");
        }
    }

    @Nested
    @DisplayName("6. disposition SCRAP tests")
    class DispositionScrapTests {

        private NonConformity pendingNc;

        @BeforeEach
        void setUp() {
            QualityInspection completedInspection = QualityInspection.start(
                    UUID.randomUUID(), hp, execution1, null, InspectionType.FINAL, inspector, now.minusSeconds(600), null
            );
            completedInspection.complete(new BigDecimal("10.000"), new BigDecimal("9.000"), new BigDecimal("1.000"), "Parcial", now);

            pendingNc = NonConformity.create(
                    UUID.randomUUID(), completedInspection, hp, new BigDecimal("1.000"),
                    DefectCode.POROSIDAD_MATERIAL, "Porosidad irrecuperable", inspector, now
            );
        }

        @Test
        @DisplayName("25..27. disposition SCRAP: crea ScrapRecord, no crea Operation, no Warehouse side effects, no modifica HpStatus")
        void disposeScrap_successful() {
            when(nonConformityRepository.findHpIdById(pendingNc.getId())).thenReturn(Optional.of(hp.getId()));
            when(hpRepository.findByIdForUpdate(hp.getId())).thenReturn(Optional.of(hp));
            when(nonConformityRepository.findByIdForUpdate(pendingNc.getId())).thenReturn(Optional.of(pendingNc));
            when(userRepository.findById(supervisor.getId())).thenReturn(Optional.of(supervisor));
            when(scrapRecordRepository.saveAndFlush(any(ScrapRecord.class))).thenAnswer(inv -> inv.getArgument(0));

            HpStatus initialHpStatus = hp.getStatus();

            DisposeScrapCommand cmd = new DisposeScrapCommand(
                    pendingNc.getId(), "POROSIDAD_EXCESIVA", "Desecho por material defectuoso", supervisor.getId(), now
            );
            ScrapRecord scrap = qualityService.disposeNonConformityAsScrap(cmd);

            // 25. crea ScrapRecord
            assertThat(scrap).isNotNull();
            assertThat(scrap.getScrapQty()).isEqualByComparingTo("1.000");
            assertThat(scrap.getReasonCode()).isEqualTo("POROSIDAD_EXCESIVA");
            assertThat(pendingNc.getDisposition()).isEqualTo(NonConformityDisposition.SCRAP);

            // 26. no crea Operation
            verify(operationRepository, never()).save(any(Operation.class));

            // 27. no modifica HpStatus a calidad
            assertThat(hp.getStatus()).isEqualTo(initialHpStatus);
            verify(hpRepository, never()).saveAndFlush(hp);
        }
    }

    @Nested
    @DisplayName("7. HpQualitySummary & QualityState tests")
    class QualitySummaryAndStateTests {

        @Test
        @DisplayName("32..34. flujo canónico: HP 10 -> 8 release + 2 rework -> 2 release = total 10 RELEASED (no double count)")
        void summary_canonicalFlow_noDoubleCount_releasedState() {
            when(hpRepository.findById(hp.getId())).thenReturn(Optional.of(hp));

            // Inspection 1: 10 inspected, 8 conforming, 2 nonconforming
            QualityInspection insp1 = QualityInspection.start(
                    UUID.randomUUID(), hp, execution1, null, InspectionType.FINAL, inspector, now.minusSeconds(3600), null
            );
            insp1.complete(new BigDecimal("10.000"), new BigDecimal("8.000"), new BigDecimal("2.000"), "Insp 1", now.minusSeconds(3000));

            // Inspection 2 (Reinspection): 2 inspected, 2 conforming, 0 nonconforming
            Operation reworkOp = new Operation(UUID.randomUUID(), hp, 20, "OP-R20", "REWORK", "Rework", 30, OperationStatus.COMPLETED, supervisor, now, now);
            OperationExecution reworkExec = mock(OperationExecution.class);

            NonConformity nc = mock(NonConformity.class);
            when(nc.getDisposition()).thenReturn(NonConformityDisposition.REWORK);
            when(nc.getAffectedQty()).thenReturn(new BigDecimal("2.000"));
            when(nc.getHp()).thenReturn(hp);
            ReworkCycle rc = ReworkCycle.create(UUID.randomUUID(), nc, hp, new BigDecimal("2.000"), 1, supervisor, now);
            QualityInspection insp2 = QualityInspection.start(
                    UUID.randomUUID(), hp, reworkExec, rc, InspectionType.REWORK_REINSPECTION, inspector, now.minusSeconds(1800), null
            );
            insp2.complete(new BigDecimal("2.000"), new BigDecimal("2.000"), BigDecimal.ZERO, "Insp 2", now.minusSeconds(1200));

            when(inspectionRepository.findByHpIdOrderByStartedAtAsc(hp.getId())).thenReturn(List.of(insp1, insp2));

            // Releases: Release 1 (8.000) + Release 2 (2.000) = 10.000
            when(releaseRepository.sumReleasedQtyByHpId(hp.getId())).thenReturn(new BigDecimal("10.000"));
            when(scrapRecordRepository.sumScrapQtyByHpId(hp.getId())).thenReturn(BigDecimal.ZERO);
            when(reworkCycleRepository.findByHpIdOrderByCycleNumberAsc(hp.getId())).thenReturn(List.of(rc));
            when(operationRepository.findByReworkCycleId(rc.getId())).thenReturn(Optional.of(reworkOp));
            when(inspectionRepository.existsByReworkCycleId(rc.getId())).thenReturn(true); // already reinspected

            when(nonConformityRepository.sumAffectedQtyByInspectionId(insp1.getId())).thenReturn(new BigDecimal("2.000"));
            when(nonConformityRepository.findByHpIdOrderByCreatedAtAsc(hp.getId())).thenReturn(List.of(nc));
            when(releaseRepository.existsByInspectionId(insp1.getId())).thenReturn(true);
            when(releaseRepository.existsByInspectionId(insp2.getId())).thenReturn(true);

            HpQualitySummary summary = qualityQueryService.getHpQualitySummary(hp.getId());

            // 32. 10 -> 8 release + 2 release = total 10
            assertThat(summary.totalReleasedQty()).isEqualByComparingTo("10.000");
            assertThat(summary.totalScrapQty()).isEqualByComparingTo("0.000");
            // 33. no double count (released != 12)
            assertThat(summary.totalReleasedQty()).isNotEqualByComparingTo("12.000");
            // 34. qualityState RELEASED final
            assertThat(summary.qualityState()).isEqualTo(HpQualityState.RELEASED);
        }

        @Test
        @DisplayName("35. partial / scrap balance: 5 release + 5 scrap = 10 -> CLOSED_WITH_SCRAP")
        void summary_closedWithScrap() {
            when(hpRepository.findById(hp.getId())).thenReturn(Optional.of(hp));
            when(inspectionRepository.findByHpIdOrderByStartedAtAsc(hp.getId())).thenReturn(List.of());
            when(releaseRepository.sumReleasedQtyByHpId(hp.getId())).thenReturn(new BigDecimal("5.000"));
            when(scrapRecordRepository.sumScrapQtyByHpId(hp.getId())).thenReturn(new BigDecimal("5.000"));
            when(reworkCycleRepository.findByHpIdOrderByCycleNumberAsc(hp.getId())).thenReturn(List.of());
            when(nonConformityRepository.findByHpIdOrderByCreatedAtAsc(hp.getId())).thenReturn(List.of());

            HpQualitySummary summary = qualityQueryService.getHpQualitySummary(hp.getId());
            assertThat(summary.qualityState()).isEqualTo(HpQualityState.CLOSED_WITH_SCRAP);
        }

        @Test
        @DisplayName("35b. 10 scrap = 10 -> SCRAPPED")
        void summary_scrapped() {
            when(hpRepository.findById(hp.getId())).thenReturn(Optional.of(hp));
            when(inspectionRepository.findByHpIdOrderByStartedAtAsc(hp.getId())).thenReturn(List.of());
            when(releaseRepository.sumReleasedQtyByHpId(hp.getId())).thenReturn(BigDecimal.ZERO);
            when(scrapRecordRepository.sumScrapQtyByHpId(hp.getId())).thenReturn(new BigDecimal("10.000"));
            when(reworkCycleRepository.findByHpIdOrderByCycleNumberAsc(hp.getId())).thenReturn(List.of());
            when(nonConformityRepository.findByHpIdOrderByCreatedAtAsc(hp.getId())).thenReturn(List.of());

            HpQualitySummary summary = qualityQueryService.getHpQualitySummary(hp.getId());
            assertThat(summary.qualityState()).isEqualTo(HpQualityState.SCRAPPED);
        }

        @Test
        @DisplayName("36. active inspection recovery: when inspection IN_PROGRESS -> state IN_INSPECTION")
        void summary_activeInspection_inInspectionState() {
            when(hpRepository.findById(hp.getId())).thenReturn(Optional.of(hp));

            QualityInspection activeInsp = QualityInspection.start(
                    UUID.randomUUID(), hp, execution1, null, InspectionType.FINAL, inspector, now, null
            );
            when(inspectionRepository.findByHpIdOrderByStartedAtAsc(hp.getId())).thenReturn(List.of(activeInsp));
            when(releaseRepository.sumReleasedQtyByHpId(hp.getId())).thenReturn(BigDecimal.ZERO);
            when(scrapRecordRepository.sumScrapQtyByHpId(hp.getId())).thenReturn(BigDecimal.ZERO);
            when(reworkCycleRepository.findByHpIdOrderByCycleNumberAsc(hp.getId())).thenReturn(List.of());
            when(nonConformityRepository.findByHpIdOrderByCreatedAtAsc(hp.getId())).thenReturn(List.of());

            HpQualitySummary summary = qualityQueryService.getHpQualitySummary(hp.getId());
            assertThat(summary.qualityState()).isEqualTo(HpQualityState.IN_INSPECTION);
            assertThat(summary.activeInspectionId()).isEqualTo(activeInsp.getId());
        }

        @Test
        @DisplayName("37. WAITING_REINSPECTION: rework operation is COMPLETED and not yet reinspected")
        void summary_waitingReinspectionState() {
            when(hpRepository.findById(hp.getId())).thenReturn(Optional.of(hp));
            when(inspectionRepository.findByHpIdOrderByStartedAtAsc(hp.getId())).thenReturn(List.of());
            when(releaseRepository.sumReleasedQtyByHpId(hp.getId())).thenReturn(new BigDecimal("8.000"));
            when(scrapRecordRepository.sumScrapQtyByHpId(hp.getId())).thenReturn(BigDecimal.ZERO);

            NonConformity nc = mock(NonConformity.class);
            when(nc.getDisposition()).thenReturn(NonConformityDisposition.REWORK);
            when(nc.getAffectedQty()).thenReturn(new BigDecimal("2.000"));
            when(nc.getHp()).thenReturn(hp);
            ReworkCycle rc = ReworkCycle.create(UUID.randomUUID(), nc, hp, new BigDecimal("2.000"), 1, supervisor, now);
            Operation reworkOp = new Operation(UUID.randomUUID(), hp, 20, "OP-R20", "REWORK", "Rework", 30, OperationStatus.COMPLETED, supervisor, now, now, rc);

            when(reworkCycleRepository.findByHpIdOrderByCycleNumberAsc(hp.getId())).thenReturn(List.of(rc));
            when(operationRepository.findByReworkCycleId(rc.getId())).thenReturn(Optional.of(reworkOp));
            when(inspectionRepository.existsByReworkCycleId(rc.getId())).thenReturn(false);
            when(nonConformityRepository.findByHpIdOrderByCreatedAtAsc(hp.getId())).thenReturn(List.of());

            HpQualitySummary summary = qualityQueryService.getHpQualitySummary(hp.getId());
            assertThat(summary.qualityState()).isEqualTo(HpQualityState.WAITING_REINSPECTION);
            assertThat(summary.pendingInspectionQty()).isEqualByComparingTo("2.000");
        }

        @Test
        @DisplayName("38. IN_REWORK: rework operation is in READY, SCHEDULED, or IN_PROGRESS")
        void summary_inReworkState() {
            when(hpRepository.findById(hp.getId())).thenReturn(Optional.of(hp));
            when(inspectionRepository.findByHpIdOrderByStartedAtAsc(hp.getId())).thenReturn(List.of());
            when(releaseRepository.sumReleasedQtyByHpId(hp.getId())).thenReturn(new BigDecimal("8.000"));
            when(scrapRecordRepository.sumScrapQtyByHpId(hp.getId())).thenReturn(BigDecimal.ZERO);

            NonConformity nc = mock(NonConformity.class);
            when(nc.getDisposition()).thenReturn(NonConformityDisposition.REWORK);
            when(nc.getAffectedQty()).thenReturn(new BigDecimal("2.000"));
            when(nc.getHp()).thenReturn(hp);
            ReworkCycle rc = ReworkCycle.create(UUID.randomUUID(), nc, hp, new BigDecimal("2.000"), 1, supervisor, now);
            Operation reworkOp = new Operation(UUID.randomUUID(), hp, 20, "OP-R20", "REWORK", "Rework", 30, OperationStatus.READY, supervisor, now, now, rc);

            when(reworkCycleRepository.findByHpIdOrderByCycleNumberAsc(hp.getId())).thenReturn(List.of(rc));
            when(operationRepository.findByReworkCycleId(rc.getId())).thenReturn(Optional.of(reworkOp));
            when(nonConformityRepository.findByHpIdOrderByCreatedAtAsc(hp.getId())).thenReturn(List.of());

            HpQualitySummary summary = qualityQueryService.getHpQualitySummary(hp.getId());
            assertThat(summary.qualityState()).isEqualTo(HpQualityState.IN_REWORK);
            assertThat(summary.activeReworkCycleId()).isEqualTo(rc.getId());
            assertThat(summary.activeReworkOperationStatus()).isEqualTo(OperationStatus.READY);
        }

        @Test
        @DisplayName("39. pending release / disposition precedence: NON_CONFORMING_PENDING_DISPOSITION precedes CONFORMING_PENDING_RELEASE")
        void summary_precedence_nonConformingPendingDisposition() {
            when(hpRepository.findById(hp.getId())).thenReturn(Optional.of(hp));

            // Inspection completed with 8 conforming (not yet released) and 2 nonconforming (pending NC)
            QualityInspection completedInsp = QualityInspection.start(
                    UUID.randomUUID(), hp, execution1, null, InspectionType.FINAL, inspector, now.minusSeconds(600), null
            );
            completedInsp.complete(new BigDecimal("10.000"), new BigDecimal("8.000"), new BigDecimal("2.000"), "Parcial", now);

            when(inspectionRepository.findByHpIdOrderByStartedAtAsc(hp.getId())).thenReturn(List.of(completedInsp));
            when(releaseRepository.sumReleasedQtyByHpId(hp.getId())).thenReturn(BigDecimal.ZERO);
            when(scrapRecordRepository.sumScrapQtyByHpId(hp.getId())).thenReturn(BigDecimal.ZERO);
            when(reworkCycleRepository.findByHpIdOrderByCycleNumberAsc(hp.getId())).thenReturn(List.of());
            when(nonConformityRepository.findByHpIdOrderByCreatedAtAsc(hp.getId())).thenReturn(List.of());
            when(nonConformityRepository.sumAffectedQtyByInspectionId(completedInsp.getId())).thenReturn(BigDecimal.ZERO);

            HpQualitySummary summary = qualityQueryService.getHpQualitySummary(hp.getId());
            // Since nonconforming pieces need disposition, it takes precedence:
            assertThat(summary.qualityState()).isEqualTo(HpQualityState.NON_CONFORMING_PENDING_DISPOSITION);
            assertThat(summary.pendingNonConformityQty()).isEqualByComparingTo("2.000");
        }

        @Test
        @DisplayName("39b. CONFORMING_PENDING_RELEASE: inspection COMPLETED with 10 conforming and 0 nonconforming, no release yet")
        void summary_conformingPendingRelease_allConforming() {
            when(hpRepository.findById(hp.getId())).thenReturn(Optional.of(hp));

            QualityInspection completedInsp = QualityInspection.start(
                    UUID.randomUUID(), hp, execution1, null, InspectionType.FINAL, inspector, now.minusSeconds(600), null
            );
            completedInsp.complete(new BigDecimal("10.000"), new BigDecimal("10.000"), BigDecimal.ZERO, "Conforme", now);

            when(inspectionRepository.findByHpIdOrderByStartedAtAsc(hp.getId())).thenReturn(List.of(completedInsp));
            when(releaseRepository.sumReleasedQtyByHpId(hp.getId())).thenReturn(BigDecimal.ZERO);
            when(scrapRecordRepository.sumScrapQtyByHpId(hp.getId())).thenReturn(BigDecimal.ZERO);
            when(reworkCycleRepository.findByHpIdOrderByCycleNumberAsc(hp.getId())).thenReturn(List.of());
            when(nonConformityRepository.findByHpIdOrderByCreatedAtAsc(hp.getId())).thenReturn(List.of());
            when(releaseRepository.existsByInspectionId(completedInsp.getId())).thenReturn(false);

            HpQualitySummary summary = qualityQueryService.getHpQualitySummary(hp.getId());
            assertThat(summary.qualityState()).isEqualTo(HpQualityState.CONFORMING_PENDING_RELEASE);
        }
    }
}
