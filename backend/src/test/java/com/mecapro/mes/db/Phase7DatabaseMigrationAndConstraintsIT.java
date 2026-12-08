package com.mecapro.mes.db;

import com.mecapro.mes.execution.domain.OperationExecution;
import com.mecapro.mes.execution.infrastructure.OperationExecutionRepository;
import com.mecapro.mes.identity.domain.User;
import com.mecapro.mes.identity.infrastructure.UserRepository;
import com.mecapro.mes.infrastructure.PostgresContainerBase;
import com.mecapro.mes.production.domain.Hp;
import com.mecapro.mes.production.domain.Operation;
import com.mecapro.mes.production.infrastructure.HpRepository;
import com.mecapro.mes.production.infrastructure.OperationRepository;
import com.mecapro.mes.quality.domain.DefectCode;
import com.mecapro.mes.quality.domain.InspectionResult;
import com.mecapro.mes.quality.domain.InspectionStatus;
import com.mecapro.mes.quality.domain.InspectionType;
import com.mecapro.mes.quality.domain.MeasurementType;
import com.mecapro.mes.quality.domain.NonConformity;
import com.mecapro.mes.quality.domain.NonConformityDisposition;
import com.mecapro.mes.quality.domain.QualityInspection;
import com.mecapro.mes.quality.domain.QualityMeasurement;
import com.mecapro.mes.quality.domain.QualityRelease;
import com.mecapro.mes.quality.domain.ReworkCycle;
import com.mecapro.mes.quality.domain.ScrapRecord;
import com.mecapro.mes.quality.infrastructure.NonConformityRepository;
import com.mecapro.mes.quality.infrastructure.QualityInspectionRepository;
import com.mecapro.mes.quality.infrastructure.QualityMeasurementRepository;
import com.mecapro.mes.quality.infrastructure.QualityReleaseRepository;
import com.mecapro.mes.quality.infrastructure.ReworkCycleRepository;
import com.mecapro.mes.quality.infrastructure.ScrapRecordRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Fase 7 — Database Migration V7 & Constraints Integration Tests")
class Phase7DatabaseMigrationAndConstraintsIT extends PostgresContainerBase {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private QualityInspectionRepository inspectionRepository;

    @Autowired
    private QualityMeasurementRepository measurementRepository;

    @Autowired
    private QualityReleaseRepository releaseRepository;

    @Autowired
    private NonConformityRepository nonConformityRepository;

    @Autowired
    private ReworkCycleRepository reworkCycleRepository;

    @Autowired
    private ScrapRecordRepository scrapRecordRepository;

    @Autowired
    private HpRepository hpRepository;

    @Autowired
    private OperationRepository operationRepository;

    @Autowired
    private OperationExecutionRepository executionRepository;

    @Autowired
    private UserRepository userRepository;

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
                companyId, "COMP-P7-" + companyId.toString().substring(0, 8), "Empresa P7", true, Timestamp.from(now), Timestamp.from(now)
        );

        // Item for Company
        jdbcTemplate.update(
                "INSERT INTO app.items (id, company_id, code, name, item_type, unit_of_measure, lot_tracked, min_stock, active, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, 'Item P7', 'FINISHED_GOOD', 'UND', FALSE, 0, TRUE, ?, ?, 0)",
                itemId, companyId, "ITM-P7-" + itemId.toString().substring(0, 8), Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.plants (id, company_id, code, name, status, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?)",
                plantId, companyId, "PL-P7", "Planta P7", "ACTIVA", Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.areas (id, plant_id, code, name, area_type, status, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                areaId, plantId, "AREA-P7", "Mecanizado P7", "MECANIZADO", "ACTIVA", Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.workstations (id, area_id, code, name, workstation_type, status, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                workstationId, areaId, "WS-P7", "Puesto CNC P7", "MAQUINA_CNC", "ACTIVA", Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.machines (id, company_id, code, name, machine_type, operational_status, active, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                machineId, companyId, "MAC-P7", "Torno CNC P7", "TORNO_CNC", "EN_PRODUCCION", true, Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.devices (id, company_id, code, name, device_type, status, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                deviceId, companyId, "DEV-P7", "Tablet P7", "TABLET", "ACTIVE", Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.workers (id, company_id, employee_code, first_name, last_name, active, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                workerId, companyId, "W-P7", "Juan", "Control", true, Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.users (id, company_id, worker_id, username, password_hash, status, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                userId, companyId, workerId, "user.p7." + userId.toString().substring(0, 8), "hashed_pwd", "ACTIVE", Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.users (id, company_id, username, password_hash, status, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?)",
                inspectorUserId, companyId, "inspector.p7." + inspectorUserId.toString().substring(0, 8), "hashed_pwd", "ACTIVE", Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.users (id, company_id, username, password_hash, status, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?)",
                supervisorUserId, companyId, "supervisor.p7." + supervisorUserId.toString().substring(0, 8), "hashed_pwd", "ACTIVE", Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.shifts (id, company_id, code, name, start_time, end_time, active, created_at) VALUES (?, ?, ?, ?, '07:00:00', '15:30:00', true, ?)",
                shiftId, companyId, "TURNO-P7", "Turno P7", Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.work_orders (id, company_id, plant_id, code, item_id, origin, description, requested_qty, unit_of_measure, received_at, status, created_by, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, ?, ?, 'INTERNAL', 'OT P7', 10, 'UND', ?, 'CONFIRMED', ?, ?, ?, 0)",
                workOrderId, companyId, plantId, "OT-P7-" + workOrderId.toString().substring(0, 8), itemId, Timestamp.from(now), userId, Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.hps (id, work_order_id, code, sequence_in_order, planned_qty, unit_of_measure, priority, status, created_by, created_at, updated_at, version) " +
                        "VALUES (?, ?, 'HP-P7', 1, 10, 'UND', 'NORMAL', 'PRODUCTION_COMPLETED', ?, ?, ?, 0)",
                hpId, workOrderId, userId, Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.operations (id, hp_id, sequence_no, code, operation_type, description, status, created_by, created_at, updated_at, version) " +
                        "VALUES (?, ?, 10, 'OP-10', 'TORNEADO_CNC', 'Torneado P7', 'COMPLETED', ?, ?, ?, 0)",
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
    @DisplayName("1. Tablas y columnas de Fase 7 existen en el schema app con nombres y tipos exactos")
    void verifiesPhase7TablesAndColumnsExist() {
        List<String> tables = jdbcTemplate.queryForList(
                "SELECT table_name FROM information_schema.tables WHERE table_schema = 'app' AND table_type = 'BASE TABLE' ORDER BY table_name",
                String.class
        );

        assertThat(tables).contains(
                "quality_inspections",
                "quality_measurements",
                "quality_releases",
                "non_conformities",
                "rework_cycles",
                "scrap_records"
        );

        // inspection_id en measurements, releases, non_conformities
        List<String> measurementCols = jdbcTemplate.queryForList(
                "SELECT column_name FROM information_schema.columns WHERE table_schema = 'app' AND table_name = 'quality_measurements'",
                String.class
        );
        assertThat(measurementCols).contains("inspection_id");
        assertThat(measurementCols).doesNotContain("quality_inspection_id");

        List<String> releaseCols = jdbcTemplate.queryForList(
                "SELECT column_name FROM information_schema.columns WHERE table_schema = 'app' AND table_name = 'quality_releases'",
                String.class
        );
        assertThat(releaseCols).contains("inspection_id");
        assertThat(releaseCols).doesNotContain("quality_inspection_id");

        List<String> ncCols = jdbcTemplate.queryForList(
                "SELECT column_name FROM information_schema.columns WHERE table_schema = 'app' AND table_name = 'non_conformities'",
                String.class
        );
        assertThat(ncCols).contains("inspection_id");
        assertThat(ncCols).doesNotContain("quality_inspection_id");

        // operations.rework_cycle_id existe
        List<String> opCols = jdbcTemplate.queryForList(
                "SELECT column_name FROM information_schema.columns WHERE table_schema = 'app' AND table_name = 'operations'",
                String.class
        );
        assertThat(opCols).contains("rework_cycle_id");
        assertThat(opCols).doesNotContain("target_qty");

        // rework_cycles NO tiene columna status
        List<String> reworkCols = jdbcTemplate.queryForList(
                "SELECT column_name FROM information_schema.columns WHERE table_schema = 'app' AND table_name = 'rework_cycles'",
                String.class
        );
        assertThat(reworkCols).doesNotContain("status");
    }

    @Test
    @DisplayName("2. Partial unique index: máximo una inspección activa (IN_PROGRESS) por HP")
    void verifiesPartialUniqueIndexActiveInspectionPerHp() {
        UUID insp1 = UUID.randomUUID();
        UUID insp2 = UUID.randomUUID();
        Instant now = Instant.now();

        // Primera inspección en curso: OK
        jdbcTemplate.update(
                "INSERT INTO app.quality_inspections (id, hp_id, last_execution_id, inspection_type, status, started_at, inspector_user_id, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, 'FINAL', 'IN_PROGRESS', ?, ?, ?, ?, 0)",
                insp1, hpId, executionId, Timestamp.from(now), inspectorUserId, Timestamp.from(now), Timestamp.from(now)
        );

        // Segunda inspección en curso para la MISMA HP: debe fallar por uq_quality_inspections_active_hp
        assertThatThrownBy(() ->
                jdbcTemplate.update(
                        "INSERT INTO app.quality_inspections (id, hp_id, last_execution_id, inspection_type, status, started_at, inspector_user_id, created_at, updated_at, version) " +
                                "VALUES (?, ?, ?, 'FINAL', 'IN_PROGRESS', ?, ?, ?, ?, 0)",
                        insp2, hpId, executionId, Timestamp.from(now), inspectorUserId, Timestamp.from(now), Timestamp.from(now)
                )
        ).isInstanceOf(DataIntegrityViolationException.class);

        // Completar insp1: pasa a COMPLETED
        jdbcTemplate.update(
                "UPDATE app.quality_inspections SET status = 'COMPLETED', result = 'CONFORMING', inspected_qty = 10.000, conforming_qty = 10.000, nonconforming_qty = 0.000, completed_at = ? WHERE id = ?",
                Timestamp.from(now.plus(10, ChronoUnit.MINUTES)), insp1
        );

        // Ahora sí se puede insertar otra inspección activa (ej. reinspección posterior)
        jdbcTemplate.update(
                "INSERT INTO app.quality_inspections (id, hp_id, last_execution_id, inspection_type, status, started_at, inspector_user_id, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, 'FINAL', 'IN_PROGRESS', ?, ?, ?, ?, 0)",
                insp2, hpId, executionId, Timestamp.from(now.plus(20, ChronoUnit.MINUTES)), inspectorUserId, Timestamp.from(now), Timestamp.from(now)
        );
    }

    @Test
    @DisplayName("3. UNIQUE (inspection_id) en app.quality_releases: sólo 1 release por inspección")
    void verifiesUniqueReleasePerInspection() {
        UUID inspId = UUID.randomUUID();
        Instant now = Instant.now();

        jdbcTemplate.update(
                "INSERT INTO app.quality_inspections (id, hp_id, last_execution_id, inspection_type, status, result, inspected_qty, conforming_qty, nonconforming_qty, started_at, completed_at, inspector_user_id, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, 'FINAL', 'COMPLETED', 'CONFORMING', 10.000, 10.000, 0.000, ?, ?, ?, ?, ?, 0)",
                inspId, hpId, executionId, Timestamp.from(now.minus(30, ChronoUnit.MINUTES)), Timestamp.from(now), inspectorUserId, Timestamp.from(now), Timestamp.from(now)
        );

        UUID release1 = UUID.randomUUID();
        UUID release2 = UUID.randomUUID();

        jdbcTemplate.update(
                "INSERT INTO app.quality_releases (id, inspection_id, hp_id, released_qty, released_by_user_id, released_at, created_at, version) " +
                        "VALUES (?, ?, ?, 10.000, ?, ?, ?, 0)",
                release1, inspId, hpId, supervisorUserId, Timestamp.from(now), Timestamp.from(now)
        );

        // Segundo release para la misma inspección: violación de uq_quality_releases_inspection
        assertThatThrownBy(() ->
                jdbcTemplate.update(
                        "INSERT INTO app.quality_releases (id, inspection_id, hp_id, released_qty, released_by_user_id, released_at, created_at, version) " +
                                "VALUES (?, ?, ?, 10.000, ?, ?, ?, 0)",
                        release2, inspId, hpId, supervisorUserId, Timestamp.from(now), Timestamp.from(now)
                )
        ).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("4. UNIQUE (non_conformity_id) en rework_cycles y scrap_records: 1:1 estricto con NC")
    void verifiesUniqueReworkCycleAndScrapRecordPerNc() {
        UUID inspId = UUID.randomUUID();
        Instant now = Instant.now();

        jdbcTemplate.update(
                "INSERT INTO app.quality_inspections (id, hp_id, last_execution_id, inspection_type, status, result, inspected_qty, conforming_qty, nonconforming_qty, started_at, completed_at, inspector_user_id, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, 'FINAL', 'COMPLETED', 'PARTIALLY_CONFORMING', 10.000, 6.000, 4.000, ?, ?, ?, ?, ?, 0)",
                inspId, hpId, executionId, Timestamp.from(now.minus(30, ChronoUnit.MINUTES)), Timestamp.from(now), inspectorUserId, Timestamp.from(now), Timestamp.from(now)
        );

        UUID ncReworkId = UUID.randomUUID();
        jdbcTemplate.update(
                "INSERT INTO app.non_conformities (id, inspection_id, hp_id, affected_qty, defect_code, description, disposition, disposed_at, disposed_by_user_id, created_by_user_id, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, 3.000, 'DIMENSION_FUERA_TOLERANCIA', 'Diámetro incorrecto', 'REWORK', ?, ?, ?, ?, ?, 0)",
                ncReworkId, inspId, hpId, Timestamp.from(now), supervisorUserId, inspectorUserId, Timestamp.from(now), Timestamp.from(now)
        );

        UUID ncScrapId = UUID.randomUUID();
        jdbcTemplate.update(
                "INSERT INTO app.non_conformities (id, inspection_id, hp_id, affected_qty, defect_code, description, disposition, disposed_at, disposed_by_user_id, created_by_user_id, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, 1.000, 'POROSIDAD_MATERIAL', 'Porosidad excesiva', 'SCRAP', ?, ?, ?, ?, ?, 0)",
                ncScrapId, inspId, hpId, Timestamp.from(now), supervisorUserId, inspectorUserId, Timestamp.from(now), Timestamp.from(now)
        );

        // ReworkCycle 1: OK
        UUID rcId = UUID.randomUUID();
        jdbcTemplate.update(
                "INSERT INTO app.rework_cycles (id, non_conformity_id, hp_id, rework_qty, cycle_number, created_by_user_id, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, 3.000, 1, ?, ?, ?, 0)",
                rcId, ncReworkId, hpId, supervisorUserId, Timestamp.from(now), Timestamp.from(now)
        );

        // ReworkCycle 2 para la MISMA NC: debe fallar por uq_rework_cycles_nc
        assertThatThrownBy(() ->
                jdbcTemplate.update(
                        "INSERT INTO app.rework_cycles (id, non_conformity_id, hp_id, rework_qty, cycle_number, created_by_user_id, created_at, updated_at, version) " +
                                "VALUES (?, ?, ?, 3.000, 2, ?, ?, ?, 0)",
                        UUID.randomUUID(), ncReworkId, hpId, supervisorUserId, Timestamp.from(now), Timestamp.from(now)
                )
        ).isInstanceOf(DataIntegrityViolationException.class);

        // ScrapRecord 1: OK
        UUID scrapId = UUID.randomUUID();
        jdbcTemplate.update(
                "INSERT INTO app.scrap_records (id, non_conformity_id, hp_id, scrap_qty, reason_code, scrapped_by_user_id, created_at) " +
                        "VALUES (?, ?, ?, 1.000, 'POROSIDAD_IRRECUPERABLE', ?, ?)",
                scrapId, ncScrapId, hpId, supervisorUserId, Timestamp.from(now)
        );

        // ScrapRecord 2 para la MISMA NC: debe fallar por uq_scrap_records_nc
        assertThatThrownBy(() ->
                jdbcTemplate.update(
                        "INSERT INTO app.scrap_records (id, non_conformity_id, hp_id, scrap_qty, reason_code, scrapped_by_user_id, created_at) " +
                                "VALUES (?, ?, ?, 1.000, 'POROSIDAD_IRRECUPERABLE', ?, ?)",
                        UUID.randomUUID(), ncScrapId, hpId, supervisorUserId, Timestamp.from(now)
                )
        ).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("5. UNIQUE partial index en operations(rework_cycle_id): 1 ReworkCycle genera máximo 1 Operation")
    void verifiesUniqueOperationPerReworkCycle() {
        UUID inspId = UUID.randomUUID();
        Instant now = Instant.now();

        jdbcTemplate.update(
                "INSERT INTO app.quality_inspections (id, hp_id, last_execution_id, inspection_type, status, result, inspected_qty, conforming_qty, nonconforming_qty, started_at, completed_at, inspector_user_id, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, 'FINAL', 'COMPLETED', 'NON_CONFORMING', 10.000, 0.000, 10.000, ?, ?, ?, ?, ?, 0)",
                inspId, hpId, executionId, Timestamp.from(now.minus(30, ChronoUnit.MINUTES)), Timestamp.from(now), inspectorUserId, Timestamp.from(now), Timestamp.from(now)
        );

        UUID ncId = UUID.randomUUID();
        jdbcTemplate.update(
                "INSERT INTO app.non_conformities (id, inspection_id, hp_id, affected_qty, defect_code, description, disposition, disposed_at, disposed_by_user_id, created_by_user_id, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, 10.000, 'DIMENSION_FUERA_TOLERANCIA', 'Desc', 'REWORK', ?, ?, ?, ?, ?, 0)",
                ncId, inspId, hpId, Timestamp.from(now), supervisorUserId, inspectorUserId, Timestamp.from(now), Timestamp.from(now)
        );

        UUID rcId = UUID.randomUUID();
        jdbcTemplate.update(
                "INSERT INTO app.rework_cycles (id, non_conformity_id, hp_id, rework_qty, cycle_number, created_by_user_id, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, 10.000, 1, ?, ?, ?, 0)",
                rcId, ncId, hpId, supervisorUserId, Timestamp.from(now), Timestamp.from(now)
        );

        // Primera operación de reproceso: OK
        UUID opRework1 = UUID.randomUUID();
        jdbcTemplate.update(
                "INSERT INTO app.operations (id, hp_id, sequence_no, code, operation_type, description, status, rework_cycle_id, created_by, created_at, updated_at, version) " +
                        "VALUES (?, ?, 20, 'OP-R20', 'REWORK', 'Reproceso 1', 'READY', ?, ?, ?, ?, 0)",
                opRework1, hpId, rcId, userId, Timestamp.from(now), Timestamp.from(now)
        );

        // Segunda operación vinculada al MISMO ReworkCycle: debe fallar por uq_operations_rework_cycle
        UUID opRework2 = UUID.randomUUID();
        assertThatThrownBy(() ->
                jdbcTemplate.update(
                        "INSERT INTO app.operations (id, hp_id, sequence_no, code, operation_type, description, status, rework_cycle_id, created_by, created_at, updated_at, version) " +
                                "VALUES (?, ?, 30, 'OP-R30', 'REWORK', 'Reproceso duplicado', 'READY', ?, ?, ?, ?, 0)",
                        opRework2, hpId, rcId, userId, Timestamp.from(now), Timestamp.from(now)
                )
        ).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("6. Checks de consistencia de completitud en quality_inspections")
    void verifiesQualityInspectionCompletionConsistencyCheck() {
        UUID inspId = UUID.randomUUID();
        Instant now = Instant.now();

        // IN_PROGRESS con result no nulo: falla
        assertThatThrownBy(() ->
                jdbcTemplate.update(
                        "INSERT INTO app.quality_inspections (id, hp_id, last_execution_id, inspection_type, status, result, started_at, inspector_user_id, created_at, updated_at, version) " +
                                "VALUES (?, ?, ?, 'FINAL', 'IN_PROGRESS', 'CONFORMING', ?, ?, ?, ?, 0)",
                        inspId, hpId, executionId, Timestamp.from(now), inspectorUserId, Timestamp.from(now), Timestamp.from(now)
                )
        ).isInstanceOf(DataIntegrityViolationException.class);

        // COMPLETED con cantidades desbalanceadas (10 != 8 + 1): falla
        assertThatThrownBy(() ->
                jdbcTemplate.update(
                        "INSERT INTO app.quality_inspections (id, hp_id, last_execution_id, inspection_type, status, result, inspected_qty, conforming_qty, nonconforming_qty, started_at, completed_at, inspector_user_id, created_at, updated_at, version) " +
                                "VALUES (?, ?, ?, 'FINAL', 'COMPLETED', 'PARTIALLY_CONFORMING', 10.000, 8.000, 1.000, ?, ?, ?, ?, ?, 0)",
                        inspId, hpId, executionId, Timestamp.from(now.minus(10, ChronoUnit.MINUTES)), Timestamp.from(now), inspectorUserId, Timestamp.from(now), Timestamp.from(now)
                )
        ).isInstanceOf(DataIntegrityViolationException.class);

        // Estado inválido (ej. ANNULLED): falla
        assertThatThrownBy(() ->
                jdbcTemplate.update(
                        "INSERT INTO app.quality_inspections (id, hp_id, last_execution_id, inspection_type, status, started_at, inspector_user_id, created_at, updated_at, version) " +
                                "VALUES (?, ?, ?, 'FINAL', 'ANNULLED', ?, ?, ?, ?, 0)",
                        inspId, hpId, executionId, Timestamp.from(now), inspectorUserId, Timestamp.from(now), Timestamp.from(now)
                )
        ).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("7. Checks de medición NUMERIC y ATTRIBUTE en quality_measurements")
    void verifiesQualityMeasurementChecks() {
        UUID inspId = UUID.randomUUID();
        Instant now = Instant.now();

        jdbcTemplate.update(
                "INSERT INTO app.quality_inspections (id, hp_id, last_execution_id, inspection_type, status, started_at, inspector_user_id, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, 'FINAL', 'IN_PROGRESS', ?, ?, ?, ?, 0)",
                inspId, hpId, executionId, Timestamp.from(now), inspectorUserId, Timestamp.from(now), Timestamp.from(now)
        );

        // NUMERIC sin measured_value: falla
        assertThatThrownBy(() ->
                jdbcTemplate.update(
                        "INSERT INTO app.quality_measurements (id, inspection_id, measurement_type, characteristic, measured_value, conforming, created_at) " +
                                "VALUES (?, ?, 'NUMERIC', 'Diámetro', NULL, TRUE, ?)",
                        UUID.randomUUID(), inspId, Timestamp.from(now)
                )
        ).isInstanceOf(DataIntegrityViolationException.class);

        // NUMERIC con observed_value: falla
        assertThatThrownBy(() ->
                jdbcTemplate.update(
                        "INSERT INTO app.quality_measurements (id, inspection_id, measurement_type, characteristic, measured_value, observed_value, conforming, created_at) " +
                                "VALUES (?, ?, 'NUMERIC', 'Diámetro', 25.0000, 'Texto', TRUE, ?)",
                        UUID.randomUUID(), inspId, Timestamp.from(now)
                )
        ).isInstanceOf(DataIntegrityViolationException.class);

        // ATTRIBUTE con measured_value: falla
        assertThatThrownBy(() ->
                jdbcTemplate.update(
                        "INSERT INTO app.quality_measurements (id, inspection_id, measurement_type, characteristic, measured_value, conforming, created_at) " +
                                "VALUES (?, ?, 'ATTRIBUTE', 'Acabado', 1.0000, TRUE, ?)",
                        UUID.randomUUID(), inspId, Timestamp.from(now)
                )
        ).isInstanceOf(DataIntegrityViolationException.class);

        // Característica vacía: falla
        assertThatThrownBy(() ->
                jdbcTemplate.update(
                        "INSERT INTO app.quality_measurements (id, inspection_id, measurement_type, characteristic, measured_value, conforming, created_at) " +
                                "VALUES (?, ?, 'NUMERIC', '   ', 10.0000, TRUE, ?)",
                        UUID.randomUUID(), inspId, Timestamp.from(now)
                )
        ).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("8. Check de consistencia de disposición en non_conformities")
    void verifiesNonConformityDispositionConsistencyCheck() {
        UUID inspId = UUID.randomUUID();
        Instant now = Instant.now();

        jdbcTemplate.update(
                "INSERT INTO app.quality_inspections (id, hp_id, last_execution_id, inspection_type, status, result, inspected_qty, conforming_qty, nonconforming_qty, started_at, completed_at, inspector_user_id, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, 'FINAL', 'COMPLETED', 'NON_CONFORMING', 10.000, 0.000, 10.000, ?, ?, ?, ?, ?, 0)",
                inspId, hpId, executionId, Timestamp.from(now.minus(30, ChronoUnit.MINUTES)), Timestamp.from(now), inspectorUserId, Timestamp.from(now), Timestamp.from(now)
        );

        // PENDING con disposed_at / disposed_by no nulo: falla
        assertThatThrownBy(() ->
                jdbcTemplate.update(
                        "INSERT INTO app.non_conformities (id, inspection_id, hp_id, affected_qty, defect_code, description, disposition, disposed_at, disposed_by_user_id, created_by_user_id, created_at, updated_at, version) " +
                                "VALUES (?, ?, ?, 5.000, 'OTRO', 'Desc', 'PENDING', ?, ?, ?, ?, ?, 0)",
                        UUID.randomUUID(), inspId, hpId, Timestamp.from(now), supervisorUserId, inspectorUserId, Timestamp.from(now), Timestamp.from(now)
                )
        ).isInstanceOf(DataIntegrityViolationException.class);

        // REWORK con disposed_at nulo: falla
        assertThatThrownBy(() ->
                jdbcTemplate.update(
                        "INSERT INTO app.non_conformities (id, inspection_id, hp_id, affected_qty, defect_code, description, disposition, disposed_at, disposed_by_user_id, created_by_user_id, created_at, updated_at, version) " +
                                "VALUES (?, ?, ?, 5.000, 'OTRO', 'Desc', 'REWORK', NULL, ?, ?, ?, ?, 0)",
                        UUID.randomUUID(), inspId, hpId, supervisorUserId, inspectorUserId, Timestamp.from(now), Timestamp.from(now)
                )
        ).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("9. Múltiples NC para una misma inspección con cantidades parciales son físicamente posibles (DB no fuerza SUM)")
    void verifiesMultipleNonConformitiesPerInspectionPersisted() {
        UUID inspId = UUID.randomUUID();
        Instant now = Instant.now();

        jdbcTemplate.update(
                "INSERT INTO app.quality_inspections (id, hp_id, last_execution_id, inspection_type, status, result, inspected_qty, conforming_qty, nonconforming_qty, started_at, completed_at, inspector_user_id, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, 'FINAL', 'COMPLETED', 'PARTIALLY_CONFORMING', 10.000, 6.000, 4.000, ?, ?, ?, ?, ?, 0)",
                inspId, hpId, executionId, Timestamp.from(now.minus(30, ChronoUnit.MINUTES)), Timestamp.from(now), inspectorUserId, Timestamp.from(now), Timestamp.from(now)
        );

        UUID nc1 = UUID.randomUUID();
        UUID nc2 = UUID.randomUUID();

        // NC1: affectedQty = 3
        jdbcTemplate.update(
                "INSERT INTO app.non_conformities (id, inspection_id, hp_id, affected_qty, defect_code, description, disposition, created_by_user_id, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, 3.000, 'DIMENSION_FUERA_TOLERANCIA', 'Desc 1', 'PENDING', ?, ?, ?, 0)",
                nc1, inspId, hpId, inspectorUserId, Timestamp.from(now), Timestamp.from(now)
        );

        // NC2: affectedQty = 1
        jdbcTemplate.update(
                "INSERT INTO app.non_conformities (id, inspection_id, hp_id, affected_qty, defect_code, description, disposition, created_by_user_id, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, 1.000, 'POROSIDAD_MATERIAL', 'Desc 2', 'PENDING', ?, ?, ?, 0)",
                nc2, inspId, hpId, inspectorUserId, Timestamp.from(now), Timestamp.from(now)
        );

        List<Map<String, Object>> ncs = jdbcTemplate.queryForList(
                "SELECT id, affected_qty FROM app.non_conformities WHERE inspection_id = ? ORDER BY affected_qty DESC",
                inspId
        );

        assertThat(ncs).hasSize(2);
        assertThat(new BigDecimal(ncs.get(0).get("affected_qty").toString())).isEqualByComparingTo("3.000");
        assertThat(new BigDecimal(ncs.get(1).get("affected_qty").toString())).isEqualByComparingTo("1.000");
    }

    @Test
    @DisplayName("10. FK RESTRICT: no se puede eliminar una inspección con mediciones, releases o NCs asociadas")
    void verifiesForeignKeyRestrictOnInspection() {
        UUID inspId = UUID.randomUUID();
        Instant now = Instant.now();

        jdbcTemplate.update(
                "INSERT INTO app.quality_inspections (id, hp_id, last_execution_id, inspection_type, status, started_at, inspector_user_id, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, 'FINAL', 'IN_PROGRESS', ?, ?, ?, ?, 0)",
                inspId, hpId, executionId, Timestamp.from(now), inspectorUserId, Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.quality_measurements (id, inspection_id, measurement_type, characteristic, measured_value, conforming, created_at) " +
                        "VALUES (?, ?, 'NUMERIC', 'Diámetro', 25.0000, TRUE, ?)",
                UUID.randomUUID(), inspId, Timestamp.from(now)
        );

        // Intentar borrar la inspección: debe fallar por FK RESTRICT
        assertThatThrownBy(() ->
                jdbcTemplate.update("DELETE FROM app.quality_inspections WHERE id = ?", inspId)
        ).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @Transactional
    @DisplayName("11. Repositorios JPA persisten y leen entidades Quality y asociación Operation.reworkCycle")
    void verifiesJpaRepositoriesPersistAndRead() {
        Instant now = Instant.now();
        Hp hp = hpRepository.findById(hpId).orElseThrow();
        OperationExecution exec = executionRepository.findById(executionId).orElseThrow();
        User inspector = userRepository.findById(inspectorUserId).orElseThrow();
        User supervisor = userRepository.findById(supervisorUserId).orElseThrow();

        // 1. Guardar QualityInspection en curso vía repository
        QualityInspection inspection = QualityInspection.start(
                UUID.randomUUID(), hp, exec, null, InspectionType.FINAL, inspector, now, "Test JPA"
        );
        QualityInspection savedInsp = inspectionRepository.saveAndFlush(inspection);

        assertThat(savedInsp.getId()).isNotNull();
        assertThat(inspectionRepository.findById(savedInsp.getId())).isPresent();
        assertThat(inspectionRepository.existsActiveByHpId(hpId)).isTrue();

        // 2. Guardar QualityMeasurement mientras la inspección está en curso
        QualityMeasurement measurement = QualityMeasurement.createNumeric(
                UUID.randomUUID(), savedInsp, "Diámetro eje",
                new BigDecimal("25.0000"), new BigDecimal("24.9500"), new BigDecimal("25.0500"),
                new BigDecimal("25.0100"), true, "Conforme", now
        );
        measurementRepository.saveAndFlush(measurement);
        assertThat(measurementRepository.findByInspectionIdOrderByCreatedAtAsc(savedInsp.getId())).hasSize(1);

        // 3. Completar inspección y persistir cambio de estado
        savedInsp.complete(new BigDecimal("10.000"), new BigDecimal("7.000"), new BigDecimal("3.000"), "Completada", now.plus(10, ChronoUnit.MINUTES));
        savedInsp = inspectionRepository.saveAndFlush(savedInsp);
        assertThat(inspectionRepository.existsActiveByHpId(hpId)).isFalse();

        // 3. Guardar QualityRelease
        QualityRelease release = QualityRelease.create(
                UUID.randomUUID(), savedInsp, hp, new BigDecimal("7.000"), supervisor, now, "Liberación JPA"
        );
        releaseRepository.saveAndFlush(release);
        assertThat(releaseRepository.findByInspectionId(savedInsp.getId())).isPresent();
        assertThat(releaseRepository.sumReleasedQtyByHpId(hpId)).isEqualByComparingTo("7.000");

        // 4. Guardar NonConformity
        NonConformity nc = NonConformity.create(
                UUID.randomUUID(), savedInsp, hp, new BigDecimal("3.000"),
                DefectCode.DIMENSION_FUERA_TOLERANCIA, "Fuera de tolerancia", inspector, now
        );
        nc.disposeRework(supervisor, now.plus(15, ChronoUnit.MINUTES));
        NonConformity savedNc = nonConformityRepository.saveAndFlush(nc);
        assertThat(nonConformityRepository.findByInspectionIdOrderByCreatedAtAsc(savedInsp.getId())).hasSize(1);
        assertThat(nonConformityRepository.sumAffectedQtyByInspectionId(savedInsp.getId())).isEqualByComparingTo("3.000");

        // 5. Guardar ReworkCycle
        ReworkCycle reworkCycle = ReworkCycle.create(
                UUID.randomUUID(), savedNc, hp, new BigDecimal("3.000"), 1, supervisor, now
        );
        ReworkCycle savedRc = reworkCycleRepository.saveAndFlush(reworkCycle);
        assertThat(reworkCycleRepository.findByNonConformityId(savedNc.getId())).isPresent();

        // 6. Asociar ReworkCycle a Operation y verificar @OneToOne
        Operation reworkOp = new Operation(
                UUID.randomUUID(), hp, 20, "OP-R20", "TORNEADO_CNC", "Reproceso torno",
                30, null, supervisor, now, now, savedRc
        );
        Operation savedOp = operationRepository.saveAndFlush(reworkOp);

        Operation loadedOp = operationRepository.findById(savedOp.getId()).orElseThrow();
        assertThat(loadedOp.getReworkCycle()).isNotNull();
        assertThat(loadedOp.getReworkCycle().getId()).isEqualTo(savedRc.getId());
        assertThat(loadedOp.getReworkCycle().getReworkQty()).isEqualByComparingTo("3.000");
    }

    @Test
    @DisplayName("12. Cantidades negativas o cero son rechazadas por checks en release, NC, rework y scrap")
    void verifiesNegativeQuantitiesRejectedByDatabaseChecks() {
        UUID inspId = UUID.randomUUID();
        Instant now = Instant.now();

        jdbcTemplate.update(
                "INSERT INTO app.quality_inspections (id, hp_id, last_execution_id, inspection_type, status, result, inspected_qty, conforming_qty, nonconforming_qty, started_at, completed_at, inspector_user_id, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, 'FINAL', 'COMPLETED', 'PARTIALLY_CONFORMING', 10.000, 6.000, 4.000, ?, ?, ?, ?, ?, 0)",
                inspId, hpId, executionId, Timestamp.from(now.minus(30, ChronoUnit.MINUTES)), Timestamp.from(now), inspectorUserId, Timestamp.from(now), Timestamp.from(now)
        );

        // 1. QualityRelease released_qty <= 0
        assertThatThrownBy(() ->
                jdbcTemplate.update(
                        "INSERT INTO app.quality_releases (id, inspection_id, hp_id, released_qty, released_by_user_id, released_at, created_at, version) " +
                                "VALUES (?, ?, ?, -1.000, ?, ?, ?, 0)",
                        UUID.randomUUID(), inspId, hpId, supervisorUserId, Timestamp.from(now), Timestamp.from(now)
                )
        ).isInstanceOf(DataIntegrityViolationException.class);

        assertThatThrownBy(() ->
                jdbcTemplate.update(
                        "INSERT INTO app.quality_releases (id, inspection_id, hp_id, released_qty, released_by_user_id, released_at, created_at, version) " +
                                "VALUES (?, ?, ?, 0.000, ?, ?, ?, 0)",
                        UUID.randomUUID(), inspId, hpId, supervisorUserId, Timestamp.from(now), Timestamp.from(now)
                )
        ).isInstanceOf(DataIntegrityViolationException.class);

        // 2. NonConformity affected_qty <= 0
        assertThatThrownBy(() ->
                jdbcTemplate.update(
                        "INSERT INTO app.non_conformities (id, inspection_id, hp_id, affected_qty, defect_code, description, disposition, created_by_user_id, created_at, updated_at, version) " +
                                "VALUES (?, ?, ?, -1.000, 'OTRO', 'Desc', 'PENDING', ?, ?, ?, 0)",
                        UUID.randomUUID(), inspId, hpId, inspectorUserId, Timestamp.from(now), Timestamp.from(now)
                )
        ).isInstanceOf(DataIntegrityViolationException.class);

        assertThatThrownBy(() ->
                jdbcTemplate.update(
                        "INSERT INTO app.non_conformities (id, inspection_id, hp_id, affected_qty, defect_code, description, disposition, created_by_user_id, created_at, updated_at, version) " +
                                "VALUES (?, ?, ?, 0.000, 'OTRO', 'Desc', 'PENDING', ?, ?, ?, 0)",
                        UUID.randomUUID(), inspId, hpId, inspectorUserId, Timestamp.from(now), Timestamp.from(now)
                )
        ).isInstanceOf(DataIntegrityViolationException.class);

        // Crear NC válida para probar ReworkCycle y ScrapRecord
        UUID ncId = UUID.randomUUID();
        jdbcTemplate.update(
                "INSERT INTO app.non_conformities (id, inspection_id, hp_id, affected_qty, defect_code, description, disposition, disposed_at, disposed_by_user_id, created_by_user_id, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, 4.000, 'OTRO', 'Desc', 'REWORK', ?, ?, ?, ?, ?, 0)",
                ncId, inspId, hpId, Timestamp.from(now), supervisorUserId, inspectorUserId, Timestamp.from(now), Timestamp.from(now)
        );

        // 3. ReworkCycle rework_qty <= 0
        assertThatThrownBy(() ->
                jdbcTemplate.update(
                        "INSERT INTO app.rework_cycles (id, non_conformity_id, hp_id, rework_qty, cycle_number, created_by_user_id, created_at, updated_at, version) " +
                                "VALUES (?, ?, ?, -2.000, 1, ?, ?, ?, 0)",
                        UUID.randomUUID(), ncId, hpId, supervisorUserId, Timestamp.from(now), Timestamp.from(now)
                )
        ).isInstanceOf(DataIntegrityViolationException.class);

        assertThatThrownBy(() ->
                jdbcTemplate.update(
                        "INSERT INTO app.rework_cycles (id, non_conformity_id, hp_id, rework_qty, cycle_number, created_by_user_id, created_at, updated_at, version) " +
                                "VALUES (?, ?, ?, 0.000, 1, ?, ?, ?, 0)",
                        UUID.randomUUID(), ncId, hpId, supervisorUserId, Timestamp.from(now), Timestamp.from(now)
                )
        ).isInstanceOf(DataIntegrityViolationException.class);

        // 4. ScrapRecord scrap_qty <= 0
        UUID ncScrap = UUID.randomUUID();
        jdbcTemplate.update(
                "INSERT INTO app.non_conformities (id, inspection_id, hp_id, affected_qty, defect_code, description, disposition, disposed_at, disposed_by_user_id, created_by_user_id, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, 1.000, 'POROSIDAD_MATERIAL', 'Desc', 'SCRAP', ?, ?, ?, ?, ?, 0)",
                ncScrap, inspId, hpId, Timestamp.from(now), supervisorUserId, inspectorUserId, Timestamp.from(now), Timestamp.from(now)
        );

        assertThatThrownBy(() ->
                jdbcTemplate.update(
                        "INSERT INTO app.scrap_records (id, non_conformity_id, hp_id, scrap_qty, reason_code, scrapped_by_user_id, created_at) " +
                                "VALUES (?, ?, ?, -1.000, 'POROSIDAD', ?, ?)",
                        UUID.randomUUID(), ncScrap, hpId, supervisorUserId, Timestamp.from(now)
                )
        ).isInstanceOf(DataIntegrityViolationException.class);

        assertThatThrownBy(() ->
                jdbcTemplate.update(
                        "INSERT INTO app.scrap_records (id, non_conformity_id, hp_id, scrap_qty, reason_code, scrapped_by_user_id, created_at) " +
                                "VALUES (?, ?, ?, 0.000, 'POROSIDAD', ?, ?)",
                        UUID.randomUUID(), ncScrap, hpId, supervisorUserId, Timestamp.from(now)
                )
        ).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("13. DB no contiene aggregate SUM constraint: insertar NCs cuya suma supera nonconforming_qty es permitido a nivel DB (regla de Application Service)")
    void verifiesDatabaseDoesNotEnforceAggregateSumConstraint() {
        UUID inspId = UUID.randomUUID();
        Instant now = Instant.now();

        // Inspección completada con nonconforming_qty = 4.000
        jdbcTemplate.update(
                "INSERT INTO app.quality_inspections (id, hp_id, last_execution_id, inspection_type, status, result, inspected_qty, conforming_qty, nonconforming_qty, started_at, completed_at, inspector_user_id, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, 'FINAL', 'COMPLETED', 'PARTIALLY_CONFORMING', 10.000, 6.000, 4.000, ?, ?, ?, ?, ?, 0)",
                inspId, hpId, executionId, Timestamp.from(now.minus(30, ChronoUnit.MINUTES)), Timestamp.from(now), inspectorUserId, Timestamp.from(now), Timestamp.from(now)
        );

        // Insertar NC1 con affected_qty = 3.000
        UUID nc1 = UUID.randomUUID();
        jdbcTemplate.update(
                "INSERT INTO app.non_conformities (id, inspection_id, hp_id, affected_qty, defect_code, description, disposition, created_by_user_id, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, 3.000, 'DIMENSION_FUERA_TOLERANCIA', 'NC 1', 'PENDING', ?, ?, ?, 0)",
                nc1, inspId, hpId, inspectorUserId, Timestamp.from(now), Timestamp.from(now)
        );

        // Insertar NC2 con affected_qty = 2.000 -> suma = 5.000 > 4.000
        // A nivel base de datos NO existe constraint de agregación (SUM), por lo que la inserción física es exitosa.
        // La restricción de negocio sum(affected_qty) <= nonconforming_qty se controla en la capa de aplicación con lock.
        UUID nc2 = UUID.randomUUID();
        jdbcTemplate.update(
                "INSERT INTO app.non_conformities (id, inspection_id, hp_id, affected_qty, defect_code, description, disposition, created_by_user_id, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, 2.000, 'POROSIDAD_MATERIAL', 'NC 2', 'PENDING', ?, ?, ?, 0)",
                nc2, inspId, hpId, inspectorUserId, Timestamp.from(now), Timestamp.from(now)
        );

        List<BigDecimal> affectedQuantities = jdbcTemplate.query(
                "SELECT affected_qty FROM app.non_conformities WHERE inspection_id = ? ORDER BY affected_qty DESC",
                (rs, rowNum) -> rs.getBigDecimal("affected_qty"),
                inspId
        );

        assertThat(affectedQuantities).hasSize(2);
        BigDecimal totalAffected = affectedQuantities.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        assertThat(totalAffected).isEqualByComparingTo("5.000");
    }
}
