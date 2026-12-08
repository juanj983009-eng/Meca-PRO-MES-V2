package com.mecapro.mes.maintenance.infrastructure.persistence;

import com.mecapro.mes.infrastructure.PostgresContainerBase;
import com.mecapro.mes.maintenance.domain.FailureCategory;
import com.mecapro.mes.maintenance.domain.FailureReport;
import com.mecapro.mes.maintenance.domain.FailureReportStatus;
import com.mecapro.mes.maintenance.domain.FailureSeverity;
import com.mecapro.mes.maintenance.domain.InterventionResult;
import com.mecapro.mes.maintenance.domain.MachineRelease;
import com.mecapro.mes.maintenance.domain.MaintenanceIntervention;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Fase 10 — Maintenance: Flyway V10, JPA Repositories & Constraints Integration Tests")
class MaintenancePersistenceIT extends PostgresContainerBase {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private FailureReportJpaRepository failureReportRepo;

    @Autowired
    private MaintenanceInterventionJpaRepository interventionRepo;

    @Autowired
    private MachineReleaseJpaRepository releaseRepo;

    @Autowired
    private MaintenancePersistenceMapper mapper;

    @Autowired
    private TransactionTemplate transactionTemplate;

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
                companyId, "CMP-MNT-" + companyId.toString().substring(0, 8), "Meca-PRO Test Co", Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.plants (id, company_id, code, name, status, created_at, updated_at) VALUES (?, ?, ?, ?, 'ACTIVA', ?, ?)",
                plantId, companyId, "PL-" + plantId.toString().substring(0, 8), "Planta Test", Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.areas (id, plant_id, code, name, area_type, status, created_at, updated_at) VALUES (?, ?, ?, ?, 'MECANIZADO', 'ACTIVA', ?, ?)",
                areaId, plantId, "AR-" + areaId.toString().substring(0, 8), "Área Mecanizado", Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.workstations (id, area_id, code, name, workstation_type, status, created_at, updated_at) VALUES (?, ?, ?, ?, 'MAQUINA_CNC', 'ACTIVA', ?, ?)",
                workstationId, areaId, "WS-" + workstationId.toString().substring(0, 8), "Puesto CNC 1", Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.machines (id, company_id, code, name, machine_type, operational_status, active, created_at, updated_at) VALUES (?, ?, ?, ?, 'TORNO_CNC', 'OPERATIVA', true, ?, ?)",
                machineId, companyId, "MC-" + machineId.toString().substring(0, 8), "Torno CNC", Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.users (id, company_id, username, password_hash, status, created_at, updated_at) VALUES (?, ?, ?, 'hash_dummy', 'ACTIVE', ?, ?)",
                userId, companyId, "mnt.user." + userId.toString().substring(0, 8), Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.workers (id, company_id, employee_code, first_name, last_name, document_number, active, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, true, ?, ?)",
                workerId, companyId, "EMP-" + workerId.toString().substring(0, 8), "Técnico", "Prueba", "DOC-" + workerId.toString().substring(0, 6), Timestamp.from(now), Timestamp.from(now)
        );
    }

    @Test
    @DisplayName("Full lifecycle persistence roundtrip, pessimistic lock, and partial unique indexes")
    void fullLifecycleAndConstraints() {
        Instant t0 = Instant.now().minus(1, ChronoUnit.HOURS).truncatedTo(ChronoUnit.MILLIS);
        Instant t1 = t0.plus(10, ChronoUnit.MINUTES);
        Instant t2 = t0.plus(20, ChronoUnit.MINUTES);
        Instant t3 = t0.plus(40, ChronoUnit.MINUTES);

        FailureReport report = FailureReport.report(
                UUID.randomUUID(), companyId, plantId, areaId, workstationId, machineId,
                null, null, "FALLA-IT-" + UUID.randomUUID().toString().substring(0, 8),
                "Fuga en línea hidráulica", FailureCategory.HIDRAULICA, FailureSeverity.HIGH,
                true, t0, userId, workerId
        );
        FailureReportJpaEntity savedReport = failureReportRepo.saveAndFlush(mapper.toJpaEntity(report));

        // Partial unique index: second active blocking failure on same machine must fail
        FailureReport duplicateBlocking = FailureReport.report(
                UUID.randomUUID(), companyId, plantId, areaId, workstationId, machineId,
                null, null, "FALLA-IT-" + UUID.randomUUID().toString().substring(0, 8),
                "Segundo bloqueo simultáneo", FailureCategory.MECANICA, FailureSeverity.LOW,
                true, t1, userId, workerId
        );
        assertThatThrownBy(() -> failureReportRepo.saveAndFlush(mapper.toJpaEntity(duplicateBlocking)))
                .isInstanceOf(DataIntegrityViolationException.class);

        // Pessimistic lock read & transition inside a clean transaction
        FailureReportJpaEntity updatedReport = transactionTemplate.execute(status -> {
            FailureReportJpaEntity locked = failureReportRepo.findByIdForUpdate(savedReport.getId()).orElseThrow();
            FailureReport domainLocked = mapper.toDomain(locked);
            domainLocked.assignTechnician(workerId, userId, t1);
            domainLocked.startIntervention(t1);
            return failureReportRepo.saveAndFlush(mapper.toJpaEntity(domainLocked, locked.getVersion()));
        });
        assertThat(updatedReport).isNotNull();

        // Intervention persistence + active intervention unique index
        MaintenanceIntervention intervention = MaintenanceIntervention.start(
                UUID.randomUUID(), updatedReport.getId(), machineId, workerId, userId, t1, "Inicio"
        );
        MaintenanceInterventionJpaEntity savedInt = interventionRepo.saveAndFlush(mapper.toJpaEntity(intervention));

        MaintenanceIntervention duplicateActiveInt = MaintenanceIntervention.start(
                UUID.randomUUID(), updatedReport.getId(), machineId, workerId, userId, t1, "Duplicada"
        );
        assertThatThrownBy(() -> interventionRepo.saveAndFlush(mapper.toJpaEntity(duplicateActiveInt)))
                .isInstanceOf(DataIntegrityViolationException.class);

        transactionTemplate.executeWithoutResult(status -> {
            MaintenanceInterventionJpaEntity lockedInt = interventionRepo.findByIdForUpdate(savedInt.getId()).orElseThrow();
            MaintenanceIntervention loadedInt = mapper.toDomain(lockedInt);
            loadedInt.finish(InterventionResult.SUCCESSFUL, "Manguera dañada", "Cambio de manguera", "OK", t2);
            interventionRepo.saveAndFlush(mapper.toJpaEntity(loadedInt, lockedInt.getVersion()));

            FailureReportJpaEntity lockedRep = failureReportRepo.findByIdForUpdate(updatedReport.getId()).orElseThrow();
            FailureReport domainLocked = mapper.toDomain(lockedRep);
            domainLocked.finishIntervention(InterventionResult.SUCCESSFUL, userId, t2);
            failureReportRepo.saveAndFlush(mapper.toJpaEntity(domainLocked, lockedRep.getVersion()));
        });

        // MachineRelease 1:1 unique constraint
        MachineRelease release = MachineRelease.create(
                UUID.randomUUID(), updatedReport.getId(), machineId, userId, t3,
                "Pruebas de presión y seguridad verificadas correctamente", null,
                FailureReportStatus.RESOLVED
        );
        releaseRepo.saveAndFlush(mapper.toJpaEntity(release));
        assertThat(releaseRepo.existsByFailureReportId(updatedReport.getId())).isTrue();

        // Duplicate release on same failureReportId must fail
        MachineRelease duplicateRelease = MachineRelease.create(
                UUID.randomUUID(), updatedReport.getId(), machineId, userId, t3,
                "Segundo intento de liberación sobre el mismo reporte", null,
                FailureReportStatus.RESOLVED
        );
        assertThatThrownBy(() -> releaseRepo.saveAndFlush(mapper.toJpaEntity(duplicateRelease)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
