package com.mecapro.mes.maintenance.application;

import com.mecapro.mes.infrastructure.PostgresContainerBase;
import com.mecapro.mes.maintenance.application.MaintenanceCommands.AssignTechnicianCommand;
import com.mecapro.mes.maintenance.application.MaintenanceCommands.FinishInterventionCommand;
import com.mecapro.mes.maintenance.application.MaintenanceCommands.ReleaseMachineCommand;
import com.mecapro.mes.maintenance.application.MaintenanceCommands.ReportFailureCommand;
import com.mecapro.mes.maintenance.application.MaintenanceCommands.StartInterventionCommand;
import com.mecapro.mes.maintenance.domain.FailureCategory;
import com.mecapro.mes.maintenance.domain.FailureReport;
import com.mecapro.mes.maintenance.domain.FailureSeverity;
import com.mecapro.mes.maintenance.domain.InterventionResult;
import com.mecapro.mes.maintenance.domain.MaintenanceIntervention;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Fase 10 — Maintenance: Concurrency & Pessimistic Locking IT")
class MaintenanceConcurrencyIT extends PostgresContainerBase {

    @Autowired
    private MaintenanceService maintenanceService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private UUID companyId;
    private UUID plantId;
    private UUID areaId;
    private UUID workstationId;
    private UUID machineId;
    private UUID workerId;
    private UUID userId;

    @BeforeEach
    void setUp() {
        companyId = UUID.randomUUID();
        plantId = UUID.randomUUID();
        areaId = UUID.randomUUID();
        workstationId = UUID.randomUUID();
        machineId = UUID.randomUUID();
        workerId = UUID.randomUUID();
        userId = UUID.randomUUID();
        Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);

        jdbcTemplate.update(
                "INSERT INTO app.companies (id, code, name, active, created_at, updated_at) VALUES (?, ?, ?, true, ?, ?)",
                companyId, "CMP-C-" + companyId.toString().substring(0, 8), "Empresa Conc", Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.plants (id, company_id, code, name, status, created_at, updated_at) VALUES (?, ?, ?, ?, 'ACTIVA', ?, ?)",
                plantId, companyId, "PL-C-" + plantId.toString().substring(0, 6), "Planta Conc", Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.areas (id, plant_id, code, name, area_type, status, created_at, updated_at) VALUES (?, ?, ?, ?, 'MECANIZADO', 'ACTIVA', ?, ?)",
                areaId, plantId, "AR-C-" + areaId.toString().substring(0, 6), "Área Conc", Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.workstations (id, area_id, code, name, workstation_type, status, created_at, updated_at) VALUES (?, ?, ?, ?, 'MAQUINA_CNC', 'ACTIVA', ?, ?)",
                workstationId, areaId, "WS-C-" + workstationId.toString().substring(0, 6), "Puesto Conc", Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.machines (id, company_id, code, name, machine_type, operational_status, active, created_at, updated_at) VALUES (?, ?, ?, ?, 'TORNO_CNC', 'OPERATIVA', true, ?, ?)",
                machineId, companyId, "MC-C-" + machineId.toString().substring(0, 6), "Torno Conc", Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.users (id, company_id, username, password_hash, status, created_at, updated_at) VALUES (?, ?, ?, 'hash', 'ACTIVE', ?, ?)",
                userId, companyId, "conc." + userId.toString().substring(0, 8), Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.machine_assignments (id, machine_id, workstation_id, valid_from, valid_to, assigned_by, created_at) VALUES (?, ?, ?, ?, NULL, ?, ?)",
                UUID.randomUUID(), machineId, workstationId, Timestamp.from(now.minusSeconds(3600)), userId, Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.workers (id, company_id, employee_code, first_name, last_name, document_number, active, created_at, updated_at) VALUES (?, ?, ?, 'Pedro', 'Conc', ?, true, ?, ?)",
                workerId, companyId, "WRK-" + workerId.toString().substring(0, 6), "DOC-" + workerId.toString().substring(0, 6), Timestamp.from(now), Timestamp.from(now)
        );
    }

    @Test
    @DisplayName("Concurrent blocking failure reports on same machine allow exactly one winner")
    void concurrentBlockingFailureReports() throws Exception {
        int threads = 2;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Boolean>> futures = new ArrayList<>();

        for (int i = 0; i < threads; i++) {
            final int idx = i;
            futures.add(pool.submit(() -> {
                ready.countDown();
                start.await();
                try {
                    maintenanceService.reportFailure(new ReportFailureCommand(
                            machineId, null, null, null,
                            "Falla concurrente #" + idx, FailureCategory.MECANICA, FailureSeverity.HIGH,
                            true, userId, workerId
                    ));
                    return true;
                } catch (RuntimeException ex) {
                    return false;
                }
            }));
        }

        ready.await();
        start.countDown();

        int successes = 0;
        for (Future<Boolean> f : futures) {
            if (f.get()) successes++;
        }
        pool.shutdownNow();

        assertThat(successes).isEqualTo(1);
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM app.maintenance_failure_reports WHERE machine_id = ? AND requires_machine_blocking = true",
                Integer.class, machineId
        );
        assertThat(count).isEqualTo(1);
    }

    @Test
    @DisplayName("Concurrent releaseMachine calls on same RESOLVED report allow exactly one MachineRelease")
    void concurrentMachineReleases() throws Exception {
        FailureReport report = maintenanceService.reportFailure(new ReportFailureCommand(
                machineId, null, null, null,
                "Falla para prueba de liberación concurrente", FailureCategory.HIDRAULICA, FailureSeverity.HIGH,
                true, userId, workerId
        ));
        maintenanceService.assignTechnician(new AssignTechnicianCommand(report.getId(), workerId, userId));
        MaintenanceIntervention intervention = maintenanceService.startIntervention(
                new StartInterventionCommand(report.getId(), workerId, userId, null)
        );
        maintenanceService.finishIntervention(new FinishInterventionCommand(
                intervention.getId(), InterventionResult.SUCCESSFUL,
                "Válvula atascada", "Limpieza y ajuste de válvula", "OK", userId
        ));

        int threads = 2;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Boolean>> futures = new ArrayList<>();

        for (int i = 0; i < threads; i++) {
            final int idx = i;
            futures.add(pool.submit(() -> {
                ready.countDown();
                start.await();
                try {
                    maintenanceService.releaseMachine(new ReleaseMachineCommand(
                            report.getId(), userId,
                            "Verificación concurrente #" + idx + " completada con éxito", null
                    ));
                    return true;
                } catch (RuntimeException ex) {
                    return false;
                }
            }));
        }

        ready.await();
        start.countDown();

        int successes = 0;
        for (Future<Boolean> f : futures) {
            if (f.get()) successes++;
        }
        pool.shutdownNow();

        assertThat(successes).isEqualTo(1);
        Integer releaseCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM app.maintenance_machine_releases WHERE failure_report_id = ?",
                Integer.class, report.getId()
        );
        assertThat(releaseCount).isEqualTo(1);
    }
}
