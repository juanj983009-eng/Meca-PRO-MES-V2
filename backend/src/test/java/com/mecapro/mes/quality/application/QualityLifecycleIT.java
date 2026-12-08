package com.mecapro.mes.quality.application;

import com.mecapro.mes.execution.domain.OperationExecution;
import com.mecapro.mes.execution.domain.OperationExecutionStatus;
import com.mecapro.mes.execution.infrastructure.OperationExecutionRepository;
import com.mecapro.mes.infrastructure.PostgresContainerBase;
import com.mecapro.mes.production.domain.Hp;
import com.mecapro.mes.production.domain.HpStatus;
import com.mecapro.mes.production.domain.Operation;
import com.mecapro.mes.production.domain.OperationStatus;
import com.mecapro.mes.production.infrastructure.HpRepository;
import com.mecapro.mes.production.infrastructure.OperationRepository;
import com.mecapro.mes.quality.application.dto.*;
import com.mecapro.mes.quality.domain.*;
import com.mecapro.mes.quality.infrastructure.QualityInspectionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Fase 7 — Quality Lifecycle Integration Tests")
class QualityLifecycleIT extends PostgresContainerBase {

    @Autowired
    private QualityService qualityService;

    @Autowired
    private QualityQueryService qualityQueryService;

    @Autowired
    private QualityInspectionRepository inspectionRepository;

    @Autowired
    private HpRepository hpRepository;

    @Autowired
    private OperationRepository operationRepository;

    @Autowired
    private OperationExecutionRepository executionRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private UUID companyId;
    private UUID plantId;
    private UUID areaId;
    private UUID workstationId;
    private UUID machineId;
    private UUID deviceId;
    private UUID workerId;
    private UUID userId;
    private UUID inspectorUserId;
    private UUID supervisorUserId;
    private UUID shiftId;
    private UUID workOrderId;
    private UUID hpId;
    private UUID operationId;
    private UUID scheduleId;
    private UUID executionId;
    private UUID itemId;

    @BeforeEach
    void setUpMasterData() {
        companyId = UUID.randomUUID();
        plantId = UUID.randomUUID();
        areaId = UUID.randomUUID();
        workstationId = UUID.randomUUID();
        machineId = UUID.randomUUID();
        deviceId = UUID.randomUUID();
        workerId = UUID.randomUUID();
        userId = UUID.randomUUID();
        inspectorUserId = UUID.randomUUID();
        supervisorUserId = UUID.randomUUID();
        shiftId = UUID.randomUUID();
        workOrderId = UUID.randomUUID();
        hpId = UUID.randomUUID();
        operationId = UUID.randomUUID();
        scheduleId = UUID.randomUUID();
        executionId = UUID.randomUUID();
        itemId = UUID.randomUUID();

        Instant now = Instant.now();

        jdbcTemplate.update(
                "INSERT INTO app.companies (id, code, name, active, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?)",
                companyId, "COMP-QL-" + companyId.toString().substring(0, 8), "Empresa QL", true, Timestamp.from(now), Timestamp.from(now)
        );

        // Item for Company
        jdbcTemplate.update(
                "INSERT INTO app.items (id, company_id, code, name, item_type, unit_of_measure, lot_tracked, min_stock, active, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, 'Item QL', 'FINISHED_GOOD', 'UND', FALSE, 0, TRUE, ?, ?, 0)",
                itemId, companyId, "ITM-QL-" + itemId.toString().substring(0, 8), Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.plants (id, company_id, code, name, status, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?)",
                plantId, companyId, "PL-QL", "Planta QL", "ACTIVA", Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.areas (id, plant_id, code, name, area_type, status, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                areaId, plantId, "AREA-QL", "Mecanizado QL", "MECANIZADO", "ACTIVA", Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.workstations (id, area_id, code, name, workstation_type, status, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                workstationId, areaId, "WS-QL", "Puesto CNC QL", "MAQUINA_CNC", "ACTIVA", Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.machines (id, company_id, code, name, machine_type, operational_status, active, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                machineId, companyId, "MAC-QL", "Torno CNC QL", "TORNO_CNC", "EN_PRODUCCION", true, Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.devices (id, company_id, code, name, device_type, status, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                deviceId, companyId, "DEV-QL", "Tablet QL", "TABLET", "ACTIVE", Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.workers (id, company_id, employee_code, first_name, last_name, active, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                workerId, companyId, "W-QL", "Carlos", "Calidad", true, Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.users (id, company_id, worker_id, username, password_hash, status, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                userId, companyId, workerId, "user.ql." + userId.toString().substring(0, 8), "hashed_pwd", "ACTIVE", Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.users (id, company_id, username, password_hash, status, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?)",
                inspectorUserId, companyId, "inspector.ql." + inspectorUserId.toString().substring(0, 8), "hashed_pwd", "ACTIVE", Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.users (id, company_id, username, password_hash, status, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?)",
                supervisorUserId, companyId, "supervisor.ql." + supervisorUserId.toString().substring(0, 8), "hashed_pwd", "ACTIVE", Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.shifts (id, company_id, code, name, start_time, end_time, active, created_at) VALUES (?, ?, ?, ?, '07:00:00', '15:30:00', true, ?)",
                shiftId, companyId, "TURNO-QL", "Turno QL", Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.work_orders (id, company_id, plant_id, code, item_id, origin, description, requested_qty, unit_of_measure, received_at, status, created_by, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, ?, ?, 'INTERNAL', 'OT QL', 10, 'UND', ?, 'CONFIRMED', ?, ?, ?, 0)",
                workOrderId, companyId, plantId, "OT-QL-" + workOrderId.toString().substring(0, 8), itemId, Timestamp.from(now), userId, Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.hps (id, work_order_id, code, sequence_in_order, planned_qty, unit_of_measure, priority, status, created_by, created_at, updated_at, version) " +
                        "VALUES (?, ?, 'HP-QL', 1, 10, 'UND', 'NORMAL', 'PRODUCTION_COMPLETED', ?, ?, ?, 0)",
                hpId, workOrderId, userId, Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.operations (id, hp_id, sequence_no, code, operation_type, description, status, created_by, created_at, updated_at, version) " +
                        "VALUES (?, ?, 10, 'OP-10', 'TORNEADO_CNC', 'Torneado QL', 'COMPLETED', ?, ?, ?, 0)",
                operationId, hpId, userId, Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.operation_schedules (id, operation_id, workstation_id, shift_id, scheduled_date, queue_position, status, scheduled_by_user_id, scheduled_at, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, ?, CURRENT_DATE, 1, 'STARTED', ?, ?, ?, ?, 0)",
                scheduleId, operationId, workstationId, shiftId, userId, Timestamp.from(now), Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.operation_executions (id, operation_id, operation_schedule_id, workstation_id, machine_id, device_id, worker_id, user_id, shift_id, started_at, completed_at, processed_qty, status, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 10.000, 'COMPLETED', ?, ?, 0)",
                executionId, operationId, scheduleId, workstationId, machineId, deviceId, workerId, userId, shiftId, Timestamp.from(now.minus(1, ChronoUnit.HOURS)), Timestamp.from(now), Timestamp.from(now), Timestamp.from(now)
        );
    }

    @Test
    @DisplayName("Flujo completo de ciclo de vida de Calidad: Start -> Partial 8/2 -> Release 8 -> NC 2 -> REWORK -> Reinspección 2 -> Release 2 -> Summary 10 RELEASED")
    void completeQualityLifecycleEndToEnd() {
        Instant now = Instant.now();

        // 1. Estado inicial de HP
        HpQualitySummary initialSummary = qualityQueryService.getHpQualitySummary(hpId);
        assertThat(initialSummary.qualityState()).isEqualTo(HpQualityState.WAITING_INSPECTION);
        assertThat(initialSummary.totalReleasedQty()).isEqualByComparingTo("0.000");
        assertThat(initialSummary.pendingInspectionQty()).isEqualByComparingTo("10.000");

        // 2. Start Inspection FINAL
        StartInspectionCommand startCmd = new StartInspectionCommand(hpId, inspectorUserId, "Inspección inicial", now);
        QualityInspection inspection1 = qualityService.startInspection(startCmd);

        assertThat(inspection1.getId()).isNotNull();
        assertThat(inspection1.getInspectionType()).isEqualTo(InspectionType.FINAL);
        assertThat(inspection1.getStatus()).isEqualTo(InspectionStatus.IN_PROGRESS);

        HpQualitySummary inInspectionSummary = qualityQueryService.getHpQualitySummary(hpId);
        assertThat(inInspectionSummary.qualityState()).isEqualTo(HpQualityState.IN_INSPECTION);
        assertThat(inInspectionSummary.activeInspectionId()).isEqualTo(inspection1.getId());

        // 3. Complete Inspection 1 con resultados parciales (8 conformes, 2 no conformes) y mediciones
        List<MeasurementItemInput> measurements = List.of(
                MeasurementItemInput.numeric("Diámetro exterior", new BigDecimal("25.0000"), new BigDecimal("24.9500"), new BigDecimal("25.0500"), new BigDecimal("25.0200"), true, "Conforme"),
                MeasurementItemInput.attribute("Rugosidad superficial", "Adecuada", true, "Visual")
        );

        CompleteInspectionCommand completeCmd = new CompleteInspectionCommand(
                inspection1.getId(),
                new BigDecimal("10.000"),
                new BigDecimal("8.000"),
                new BigDecimal("2.000"),
                "8 conformes, 2 no conformes por diámetro",
                measurements,
                now.plus(15, ChronoUnit.MINUTES)
        );
        QualityInspection completedInsp1 = qualityService.completeInspection(completeCmd);

        assertThat(completedInsp1.getStatus()).isEqualTo(InspectionStatus.COMPLETED);
        assertThat(completedInsp1.getResult()).isEqualTo(InspectionResult.PARTIALLY_CONFORMING);

        HpQualitySummary postCompleteSummary = qualityQueryService.getHpQualitySummary(hpId);
        assertThat(postCompleteSummary.qualityState()).isEqualTo(HpQualityState.NON_CONFORMING_PENDING_DISPOSITION);

        // 4. Release de las 8 piezas conformes
        ReleaseInspectionCommand releaseCmd1 = new ReleaseInspectionCommand(
                inspection1.getId(), supervisorUserId, "Liberación parcial de lote", now.plus(20, ChronoUnit.MINUTES)
        );
        QualityRelease release1 = qualityService.releaseInspection(releaseCmd1);
        assertThat(release1.getReleasedQty()).isEqualByComparingTo("8.000");

        // 5. Crear NonConformity para las 2 piezas
        CreateNonConformityCommand ncCmd = new CreateNonConformityCommand(
                inspection1.getId(),
                new BigDecimal("2.000"),
                DefectCode.DIMENSION_FUERA_TOLERANCIA,
                "Diámetro fuera de cota superior",
                inspectorUserId,
                now.plus(25, ChronoUnit.MINUTES)
        );
        NonConformity nc = qualityService.createNonConformity(ncCmd);
        assertThat(nc.getAffectedQty()).isEqualByComparingTo("2.000");
        assertThat(nc.getDisposition()).isEqualTo(NonConformityDisposition.PENDING);

        // 6. Dictaminar REWORK sobre la NC
        DisposeReworkCommand reworkCmd = new DisposeReworkCommand(
                nc.getId(), "Repasar diámetro en torno CNC", 30, supervisorUserId, now.plus(30, ChronoUnit.MINUTES)
        );
        ReworkCycle reworkCycle = qualityService.disposeNonConformityAsRework(reworkCmd);

        assertThat(reworkCycle.getReworkQty()).isEqualByComparingTo("2.000");
        assertThat(reworkCycle.getCycleNumber()).isEqualTo(1);

        Hp hpAfterRework = hpRepository.findById(hpId).orElseThrow();
        assertThat(hpAfterRework.getStatus()).isEqualTo(HpStatus.IN_PRODUCTION);

        List<Operation> hpOps = operationRepository.findByHpIdOrderBySequenceNoAsc(hpId);
        assertThat(hpOps).hasSize(2);
        Operation reworkOp = hpOps.get(1);
        assertThat(reworkOp.getSequenceNo()).isEqualTo(20);
        assertThat(reworkOp.getCode()).isEqualTo("OP-R20");
        assertThat(reworkOp.getOperationType()).isEqualTo("REWORK");
        assertThat(reworkOp.getStatus()).isEqualTo(OperationStatus.READY);
        assertThat(reworkOp.getReworkCycle().getId()).isEqualTo(reworkCycle.getId());

        HpQualitySummary inReworkSummary = qualityQueryService.getHpQualitySummary(hpId);
        assertThat(inReworkSummary.qualityState()).isEqualTo(HpQualityState.IN_REWORK);
        assertThat(inReworkSummary.activeReworkCycleId()).isEqualTo(reworkCycle.getId());

        // 7. Simular ejecución de reproceso en taller (2 piezas procesadas)
        UUID reworkScheduleId = UUID.randomUUID();
        UUID reworkExecId = UUID.randomUUID();

        jdbcTemplate.update(
                "INSERT INTO app.operation_schedules (id, operation_id, workstation_id, shift_id, scheduled_date, queue_position, status, scheduled_by_user_id, scheduled_at, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, ?, CURRENT_DATE, 1, 'STARTED', ?, ?, ?, ?, 0)",
                reworkScheduleId, reworkOp.getId(), workstationId, shiftId, userId, Timestamp.from(now), Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.operation_executions (id, operation_id, operation_schedule_id, workstation_id, machine_id, device_id, worker_id, user_id, shift_id, started_at, completed_at, processed_qty, status, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 2.000, 'COMPLETED', ?, ?, 0)",
                reworkExecId, reworkOp.getId(), reworkScheduleId, workstationId, machineId, deviceId, workerId, userId, shiftId, Timestamp.from(now.plus(40, ChronoUnit.MINUTES)), Timestamp.from(now.plus(70, ChronoUnit.MINUTES)), Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "UPDATE app.operations SET status = 'COMPLETED', updated_at = ? WHERE id = ?",
                Timestamp.from(now.plus(70, ChronoUnit.MINUTES)), reworkOp.getId()
        );

        jdbcTemplate.update(
                "UPDATE app.hps SET status = 'PRODUCTION_COMPLETED', updated_at = ? WHERE id = ?",
                Timestamp.from(now.plus(70, ChronoUnit.MINUTES)), hpId
        );

        // 8. Verificar estado posterior al reproceso: WAITING_REINSPECTION
        HpQualitySummary waitingReinspectionSummary = qualityQueryService.getHpQualitySummary(hpId);
        assertThat(waitingReinspectionSummary.qualityState()).isEqualTo(HpQualityState.WAITING_REINSPECTION);
        assertThat(waitingReinspectionSummary.pendingInspectionQty()).isEqualByComparingTo("2.000");

        // 9. Start Reinspection: detecta automáticamente REWORK_REINSPECTION
        StartInspectionCommand reinspectCmd = new StartInspectionCommand(hpId, inspectorUserId, "Reinspección tras torno", now.plus(80, ChronoUnit.MINUTES));
        QualityInspection reinspection = qualityService.startInspection(reinspectCmd);

        assertThat(reinspection.getInspectionType()).isEqualTo(InspectionType.REWORK_REINSPECTION);
        assertThat(reinspection.getReworkCycle().getId()).isEqualTo(reworkCycle.getId());
        assertThat(reinspection.getLastExecution().getId()).isEqualTo(reworkExecId);

        // 10. Complete Reinspection: 2 piezas conformes
        CompleteInspectionCommand completeReinspectionCmd = new CompleteInspectionCommand(
                reinspection.getId(),
                new BigDecimal("2.000"),
                new BigDecimal("2.000"),
                BigDecimal.ZERO,
                "Reproceso conforme al 100%",
                null,
                now.plus(90, ChronoUnit.MINUTES)
        );
        QualityInspection completedReinspection = qualityService.completeInspection(completeReinspectionCmd);
        assertThat(completedReinspection.getStatus()).isEqualTo(InspectionStatus.COMPLETED);
        assertThat(completedReinspection.getResult()).isEqualTo(InspectionResult.CONFORMING);

        // 11. Release de las 2 piezas reinspeccionadas
        ReleaseInspectionCommand releaseCmd2 = new ReleaseInspectionCommand(
                reinspection.getId(), supervisorUserId, "Liberación final lote", now.plus(95, ChronoUnit.MINUTES)
        );
        QualityRelease release2 = qualityService.releaseInspection(releaseCmd2);
        assertThat(release2.getReleasedQty()).isEqualByComparingTo("2.000");

        // 12. Balance final de HP: total 10 liberadas == plannedQty -> RELEASED (no double count)
        HpQualitySummary finalSummary = qualityQueryService.getHpQualitySummary(hpId);
        assertThat(finalSummary.totalReleasedQty()).isEqualByComparingTo("10.000");
        assertThat(finalSummary.totalScrapQty()).isEqualByComparingTo("0.000");
        assertThat(finalSummary.qualityState()).isEqualTo(HpQualityState.RELEASED);
        assertThat(finalSummary.inspectionsCount()).isEqualTo(2);
        assertThat(finalSummary.reworkCyclesCount()).isEqualTo(1);
    }
}
