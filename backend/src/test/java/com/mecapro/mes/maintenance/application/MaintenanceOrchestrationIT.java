package com.mecapro.mes.maintenance.application;

import com.mecapro.mes.infrastructure.PostgresContainerBase;
import com.mecapro.mes.maintenance.application.MaintenanceCommands.AssignTechnicianCommand;
import com.mecapro.mes.maintenance.application.MaintenanceCommands.CancelFailureReportCommand;
import com.mecapro.mes.maintenance.application.MaintenanceCommands.CloseFailureReportCommand;
import com.mecapro.mes.maintenance.application.MaintenanceCommands.FinishInterventionCommand;
import com.mecapro.mes.maintenance.application.MaintenanceCommands.ReleaseMachineCommand;
import com.mecapro.mes.maintenance.application.MaintenanceCommands.ReportFailureCommand;
import com.mecapro.mes.maintenance.application.MaintenanceCommands.StartInterventionCommand;
import com.mecapro.mes.maintenance.domain.FailureCategory;
import com.mecapro.mes.maintenance.domain.FailureReport;
import com.mecapro.mes.maintenance.domain.FailureReportStatus;
import com.mecapro.mes.maintenance.domain.FailureSeverity;
import com.mecapro.mes.maintenance.domain.InterventionResult;
import com.mecapro.mes.maintenance.domain.MachineRelease;
import com.mecapro.mes.maintenance.domain.MaintenanceIntervention;
import com.mecapro.mes.maintenance.domain.exception.InvalidMaintenanceStateException;
import com.mecapro.mes.resources.domain.Machine;
import com.mecapro.mes.resources.domain.OperationalStatus;
import com.mecapro.mes.resources.infrastructure.MachineRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Fase 10 — Maintenance: Orchestration, Machine State & Downtime Coexistence IT")
class MaintenanceOrchestrationIT extends PostgresContainerBase {

    @Autowired
    private MaintenanceService maintenanceService;

    @Autowired
    private MaintenanceQueryService maintenanceQueryService;

    @Autowired
    private MachineRepository machineRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private UUID companyId;
    private UUID plant1Id;
    private UUID area1Id;
    private UUID ws1Id;
    private UUID plant2Id;
    private UUID area2Id;
    private UUID ws2Id;
    private UUID machineId;
    private UUID workerId;
    private UUID userId;

    @BeforeEach
    void setUpMasterData() {
        companyId = UUID.randomUUID();
        plant1Id = UUID.randomUUID();
        area1Id = UUID.randomUUID();
        ws1Id = UUID.randomUUID();
        plant2Id = UUID.randomUUID();
        area2Id = UUID.randomUUID();
        ws2Id = UUID.randomUUID();
        machineId = UUID.randomUUID();
        workerId = UUID.randomUUID();
        userId = UUID.randomUUID();
        Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);

        jdbcTemplate.update(
                "INSERT INTO app.companies (id, code, name, active, created_at, updated_at) VALUES (?, ?, ?, true, ?, ?)",
                companyId, "CMP-O-" + companyId.toString().substring(0, 8), "Empresa Orch", Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.plants (id, company_id, code, name, status, created_at, updated_at) VALUES (?, ?, ?, ?, 'ACTIVA', ?, ?)",
                plant1Id, companyId, "PL1-" + plant1Id.toString().substring(0, 6), "Planta 1", Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.areas (id, plant_id, code, name, area_type, status, created_at, updated_at) VALUES (?, ?, ?, ?, 'MECANIZADO', 'ACTIVA', ?, ?)",
                area1Id, plant1Id, "AR1-" + area1Id.toString().substring(0, 6), "Área 1", Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.workstations (id, area_id, code, name, workstation_type, status, created_at, updated_at) VALUES (?, ?, ?, ?, 'MAQUINA_CNC', 'ACTIVA', ?, ?)",
                ws1Id, area1Id, "WS1-" + ws1Id.toString().substring(0, 6), "Puesto 1", Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.plants (id, company_id, code, name, status, created_at, updated_at) VALUES (?, ?, ?, ?, 'ACTIVA', ?, ?)",
                plant2Id, companyId, "PL2-" + plant2Id.toString().substring(0, 6), "Planta 2", Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.areas (id, plant_id, code, name, area_type, status, created_at, updated_at) VALUES (?, ?, ?, ?, 'MECANIZADO', 'ACTIVA', ?, ?)",
                area2Id, plant2Id, "AR2-" + area2Id.toString().substring(0, 6), "Área 2", Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.workstations (id, area_id, code, name, workstation_type, status, created_at, updated_at) VALUES (?, ?, ?, ?, 'MAQUINA_CNC', 'ACTIVA', ?, ?)",
                ws2Id, area2Id, "WS2-" + ws2Id.toString().substring(0, 6), "Puesto 2", Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.machines (id, company_id, code, name, machine_type, operational_status, active, created_at, updated_at) VALUES (?, ?, ?, ?, 'TORNO_CNC', 'OPERATIVA', true, ?, ?)",
                machineId, companyId, "MC-O-" + machineId.toString().substring(0, 6), "Torno CNC Orch", Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.users (id, company_id, username, password_hash, status, created_at, updated_at) VALUES (?, ?, ?, 'hash', 'ACTIVE', ?, ?)",
                userId, companyId, "orch." + userId.toString().substring(0, 8), Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.machine_assignments (id, machine_id, workstation_id, valid_from, valid_to, assigned_by, created_at) VALUES (?, ?, ?, ?, NULL, ?, ?)",
                UUID.randomUUID(), machineId, ws1Id, Timestamp.from(now.minusSeconds(3600)), userId, Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.workers (id, company_id, employee_code, first_name, last_name, document_number, active, created_at, updated_at) VALUES (?, ?, ?, 'Marcos', 'Tec', ?, true, ?, ?)",
                workerId, companyId, "WRK-" + workerId.toString().substring(0, 6), "DOC-" + workerId.toString().substring(0, 6), Timestamp.from(now), Timestamp.from(now)
        );
    }

    @Test
    @DisplayName("Idle machine lifecycle preserves historical location after machine transfer (MNT-INV-004, MNT-INV-009)")
    void idleMachineLifecycleAndHistoricalLocationSnapshot() {
        FailureReport report = maintenanceService.reportFailure(new ReportFailureCommand(
                machineId, null, null, null,
                "Fuga en bomba de refrigerante", FailureCategory.REFRIGERACION, FailureSeverity.HIGH,
                true, userId, workerId
        ));

        assertThat(report.getPlantId()).isEqualTo(plant1Id);
        assertThat(report.getAreaId()).isEqualTo(area1Id);
        assertThat(report.getWorkstationId()).isEqualTo(ws1Id);
        assertThat(machineRepository.findById(machineId).orElseThrow().getOperationalStatus())
                .isEqualTo(OperationalStatus.MANTENIMIENTO);

        maintenanceService.assignTechnician(new AssignTechnicianCommand(report.getId(), workerId, userId));
        MaintenanceIntervention intervention = maintenanceService.startIntervention(
                new StartInterventionCommand(report.getId(), workerId, userId, "Inspección inicial")
        );
        maintenanceService.finishIntervention(new FinishInterventionCommand(
                intervention.getId(), InterventionResult.SUCCESSFUL,
                "Sello de bomba desgastado", "Reemplazo de sello mecánico", "OK", userId
        ));

        // MNT-INV-004: Machine stays in MANTENIMIENTO after intervention finishes
        assertThat(machineRepository.findById(machineId).orElseThrow().getOperationalStatus())
                .isEqualTo(OperationalStatus.MANTENIMIENTO);

        // Move machine to Plant 2 / Area 2 / Workstation 2
        Instant transferAt = Instant.now();
        jdbcTemplate.update(
                "UPDATE app.machine_assignments SET valid_to = ? WHERE machine_id = ? AND valid_to IS NULL",
                Timestamp.from(transferAt), machineId
        );
        jdbcTemplate.update(
                "INSERT INTO app.machine_assignments (id, machine_id, workstation_id, valid_from, valid_to, assigned_by, created_at) VALUES (?, ?, ?, ?, NULL, ?, ?)",
                UUID.randomUUID(), machineId, ws2Id, Timestamp.from(transferAt), userId, Timestamp.from(transferAt)
        );

        MachineRelease release = maintenanceService.releaseMachine(new ReleaseMachineCommand(
                report.getId(), userId,
                "Pruebas de presión y caudal sin fugas durante 15 minutos", "Aprobada"
        ));
        assertThat(release.getFailureReportId()).isEqualTo(report.getId());

        Machine releasedMachine = machineRepository.findById(machineId).orElseThrow();
        assertThat(releasedMachine.getOperationalStatus()).isEqualTo(OperationalStatus.OPERATIVA);

        FailureReport closed = maintenanceService.closeReport(new CloseFailureReportCommand(report.getId(), userId));
        assertThat(closed.getStatus()).isEqualTo(FailureReportStatus.CLOSED);

        // MNT-INV-009: Historical report & history retain Plant 1 snapshot despite transfer to Plant 2
        FailureReportDetailView detail = maintenanceQueryService.getFailureReportDetail(report.getId());
        assertThat(detail.report().getPlantId()).isEqualTo(plant1Id);
        assertThat(detail.report().getAreaId()).isEqualTo(area1Id);
        assertThat(detail.report().getWorkstationId()).isEqualTo(ws1Id);
        assertThat(detail.interventions()).hasSize(1);
        assertThat(detail.release()).isNotNull();
    }

    @Test
    @org.springframework.transaction.annotation.Transactional
    @DisplayName("Active execution + downtime: release returns machine to DETENIDA without resuming execution or closing downtime")
    void activeExecutionAndDowntimeCoexistence() {
        Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
        UUID shiftId = UUID.randomUUID();
        UUID deviceId = UUID.randomUUID();
        UUID itemId = UUID.randomUUID();
        UUID woId = UUID.randomUUID();
        UUID hpId = UUID.randomUUID();
        UUID opId = UUID.randomUUID();
        UUID scheduleId = UUID.randomUUID();
        UUID execId = UUID.randomUUID();
        UUID reasonId = UUID.randomUUID();
        UUID downtimeId = UUID.randomUUID();

        jdbcTemplate.update(
                "INSERT INTO app.shifts (id, company_id, code, name, start_time, end_time, active, created_at) VALUES (?, ?, ?, 'Turno 1', '06:00:00', '14:00:00', true, ?)",
                shiftId, companyId, "SH-" + shiftId.toString().substring(0, 6), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.devices (id, company_id, code, name, device_type, status, created_at, updated_at) VALUES (?, ?, ?, 'Tablet 1', 'TABLET', 'ACTIVE', ?, ?)",
                deviceId, companyId, "DV-" + deviceId.toString().substring(0, 6), Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.items (id, company_id, code, name, item_type, unit_of_measure, active, created_at, updated_at) VALUES (?, ?, ?, 'Eje Test', 'FINISHED_GOOD', 'PZ', true, ?, ?)",
                itemId, companyId, "IT-" + itemId.toString().substring(0, 6), Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.work_orders (id, company_id, plant_id, item_id, code, origin, description, requested_qty, unit_of_measure, status, created_by, created_at, updated_at) VALUES (?, ?, ?, ?, ?, 'INTERNAL', 'OT Test', 10, 'PZ', 'IN_PRODUCTION', ?, ?, ?)",
                woId, companyId, plant1Id, itemId, "WO-" + woId.toString().substring(0, 6), userId, Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.hps (id, work_order_id, code, sequence_in_order, planned_qty, unit_of_measure, priority, status, description, created_by, created_at, updated_at) VALUES (?, ?, ?, 1, 10, 'PZ', 'NORMAL', 'IN_PRODUCTION', 'HP Test', ?, ?, ?)",
                hpId, woId, "HP-" + hpId.toString().substring(0, 6), userId, Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.operations (id, hp_id, sequence_no, code, operation_type, description, estimated_duration_minutes, status, created_by, created_at, updated_at) VALUES (?, ?, 10, ?, 'MECANIZADO', 'Torneado', 60, 'IN_PROGRESS', ?, ?, ?)",
                opId, hpId, "OP-" + opId.toString().substring(0, 6), userId, Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.operation_schedules (id, operation_id, workstation_id, shift_id, scheduled_date, queue_position, status, scheduled_by_user_id, scheduled_at, created_at, updated_at) VALUES (?, ?, ?, ?, CURRENT_DATE, 1, 'STARTED', ?, ?, ?, ?)",
                scheduleId, opId, ws1Id, shiftId, userId, Timestamp.from(now), Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.operation_executions (id, operation_id, operation_schedule_id, workstation_id, machine_id, device_id, worker_id, user_id, shift_id, started_at, status, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'IN_PROGRESS', ?, ?)",
                execId, opId, scheduleId, ws1Id, machineId, deviceId, workerId, userId, shiftId, Timestamp.from(now), Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.downtime_reasons (id, code, name, category, planned, active, created_at) VALUES (?, ?, 'Espera Mantenimiento', 'TECNICA', false, true, ?)",
                reasonId, "DT-" + reasonId.toString().substring(0, 6), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.downtime_events (id, operation_execution_id, reason_id, started_at, started_by_user_id, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?)",
                downtimeId, execId, reasonId, Timestamp.from(now), userId, Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "UPDATE app.machines SET operational_status = 'DETENIDA' WHERE id = ?",
                machineId
        );

        FailureReport report = maintenanceService.reportFailure(new ReportFailureCommand(
                machineId, null, execId, downtimeId,
                "Falla eléctrica en torreta", FailureCategory.ELECTRICA, FailureSeverity.CRITICAL,
                true, userId, workerId
        ));
        assertThat(machineRepository.findById(machineId).orElseThrow().getOperationalStatus())
                .isEqualTo(OperationalStatus.MANTENIMIENTO);

        maintenanceService.assignTechnician(new AssignTechnicianCommand(report.getId(), workerId, userId));
        MaintenanceIntervention intervention = maintenanceService.startIntervention(
                new StartInterventionCommand(report.getId(), workerId, userId, null)
        );
        maintenanceService.finishIntervention(new FinishInterventionCommand(
                intervention.getId(), InterventionResult.SUCCESSFUL,
                "Relé de torreta quemado", "Sustitución de relé", "Verificado", userId
        ));

        maintenanceService.releaseMachine(new ReleaseMachineCommand(
                report.getId(), userId,
                "Verificación eléctrica y aislamiento completados satisfactoriamente", null
        ));

        // Machine must return to DETENIDA (not OPERATIVA, not EN_PRODUCCION)
        assertThat(machineRepository.findById(machineId).orElseThrow().getOperationalStatus())
                .isEqualTo(OperationalStatus.DETENIDA);

        // Execution stays IN_PROGRESS and DowntimeEvent stays open (ended_at IS NULL)
        String execStatus = jdbcTemplate.queryForObject(
                "SELECT status FROM app.operation_executions WHERE id = ?", String.class, execId
        );
        assertThat(execStatus).isEqualTo("IN_PROGRESS");

        Timestamp dtEndedAt = jdbcTemplate.queryForObject(
                "SELECT ended_at FROM app.downtime_events WHERE id = ?", Timestamp.class, downtimeId
        );
        assertThat(dtEndedAt).isNull();
    }

    @Test
    @DisplayName("Cancel unblocks machine before intervention, and is forbidden once IN_PROGRESS")
    void cancelUnblocksAndForbiddenOnceStarted() {
        FailureReport report = maintenanceService.reportFailure(new ReportFailureCommand(
                machineId, null, null, null,
                "Falso contacto en botón", FailureCategory.ELECTRICA, FailureSeverity.LOW,
                true, userId, workerId
        ));
        assertThat(machineRepository.findById(machineId).orElseThrow().getOperationalStatus())
                .isEqualTo(OperationalStatus.MANTENIMIENTO);

        FailureReport cancelled = maintenanceService.cancelReport(new CancelFailureReportCommand(
                report.getId(), "Falsa alarma reportada por error", userId
        ));
        assertThat(cancelled.getStatus()).isEqualTo(FailureReportStatus.CANCELLED);
        assertThat(machineRepository.findById(machineId).orElseThrow().getOperationalStatus())
                .isEqualTo(OperationalStatus.OPERATIVA);

        FailureReport active = maintenanceService.reportFailure(new ReportFailureCommand(
                machineId, null, null, null,
                "Fuga real en manguera", FailureCategory.HIDRAULICA, FailureSeverity.HIGH,
                true, userId, workerId
        ));
        maintenanceService.assignTechnician(new AssignTechnicianCommand(active.getId(), workerId, userId));
        maintenanceService.startIntervention(new StartInterventionCommand(active.getId(), workerId, userId, null));

        assertThatThrownBy(() -> maintenanceService.cancelReport(new CancelFailureReportCommand(
                active.getId(), "Intento inválido", userId
        ))).isInstanceOf(InvalidMaintenanceStateException.class);
    }
}
