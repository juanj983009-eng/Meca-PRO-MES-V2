package com.mecapro.mes.quality.application;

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
import com.mecapro.mes.quality.application.exception.ActiveInspectionConflictException;
import com.mecapro.mes.quality.application.exception.InvalidQualityLifecycleStateException;
import com.mecapro.mes.quality.application.exception.NonConformityCoverageExceededException;
import com.mecapro.mes.quality.application.exception.QualityReleaseAlreadyExistsException;
import com.mecapro.mes.quality.domain.*;
import com.mecapro.mes.quality.domain.exception.NonConformityAlreadyDisposedException;
import com.mecapro.mes.quality.infrastructure.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Fase 7 — Quality Concurrency & Race Conditions Integration Tests")
class QualityConcurrencyIT extends PostgresContainerBase {

    @Autowired
    private QualityService qualityService;

    @Autowired
    private QualityInspectionRepository inspectionRepository;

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
    private JdbcTemplate jdbcTemplate;

    record TestContext(
            UUID companyId,
            UUID plantId,
            UUID areaId,
            UUID workstationId,
            UUID machineId,
            UUID deviceId,
            UUID workerId,
            UUID userId,
            UUID inspectorUserId,
            UUID supervisorUserId,
            UUID shiftId,
            UUID workOrderId,
            UUID hpId,
            UUID operationId,
            UUID scheduleId,
            UUID executionId
    ) {}

    private TestContext createTestContext(BigDecimal plannedQty, BigDecimal processedQty, HpStatus hpStatus) {
        UUID companyId = UUID.randomUUID();
        UUID plantId = UUID.randomUUID();
        UUID areaId = UUID.randomUUID();
        UUID workstationId = UUID.randomUUID();
        UUID machineId = UUID.randomUUID();
        UUID deviceId = UUID.randomUUID();
        UUID workerId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID inspectorUserId = UUID.randomUUID();
        UUID supervisorUserId = UUID.randomUUID();
        UUID shiftId = UUID.randomUUID();
        UUID itemId = UUID.randomUUID();
        UUID workOrderId = UUID.randomUUID();
        UUID hpId = UUID.randomUUID();
        UUID operationId = UUID.randomUUID();
        UUID scheduleId = UUID.randomUUID();
        UUID executionId = UUID.randomUUID();

        Instant now = Instant.now();
        String suffix = UUID.randomUUID().toString().substring(0, 8);

        jdbcTemplate.update(
                "INSERT INTO app.companies (id, code, name, active, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?)",
                companyId, "COMP-QC-" + suffix, "Empresa QC " + suffix, true, Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.items (id, company_id, code, name, item_type, unit_of_measure, lot_tracked, min_stock, active, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, ?, 'FINISHED_GOOD', 'UND', false, 0, true, ?, ?, 0)",
                itemId, companyId, "ITEM-QC-" + suffix, "Item QC " + suffix, Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.plants (id, company_id, code, name, status, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?)",
                plantId, companyId, "PL-QC-" + suffix, "Planta QC", "ACTIVA", Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.areas (id, plant_id, code, name, area_type, status, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                areaId, plantId, "AREA-QC-" + suffix, "Mecanizado QC", "MECANIZADO", "ACTIVA", Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.workstations (id, area_id, code, name, workstation_type, status, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                workstationId, areaId, "WS-QC-" + suffix, "Puesto CNC QC", "MAQUINA_CNC", "ACTIVA", Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.machines (id, company_id, code, name, machine_type, operational_status, active, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                machineId, companyId, "MAC-QC-" + suffix, "Torno CNC QC", "TORNO_CNC", "EN_PRODUCCION", true, Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.devices (id, company_id, code, name, device_type, status, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                deviceId, companyId, "DEV-QC-" + suffix, "Tablet QC", "TABLET", "ACTIVE", Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.workers (id, company_id, employee_code, first_name, last_name, active, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                workerId, companyId, "W-QC-" + suffix, "Carlos", "Calidad", true, Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.users (id, company_id, worker_id, username, password_hash, status, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                userId, companyId, workerId, "user.qc." + suffix, "hashed_pwd", "ACTIVE", Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.users (id, company_id, username, password_hash, status, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?)",
                inspectorUserId, companyId, "inspector.qc." + suffix, "hashed_pwd", "ACTIVE", Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.users (id, company_id, username, password_hash, status, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?)",
                supervisorUserId, companyId, "supervisor.qc." + suffix, "hashed_pwd", "ACTIVE", Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.shifts (id, company_id, code, name, start_time, end_time, active, created_at) VALUES (?, ?, ?, ?, '07:00:00', '15:30:00', true, ?)",
                shiftId, companyId, "TURNO-QC-" + suffix, "Turno QC", Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.work_orders (id, company_id, plant_id, item_id, code, origin, description, requested_qty, unit_of_measure, received_at, status, created_by, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, ?, ?, 'INTERNAL', 'OT QC', ?, 'UND', ?, 'CONFIRMED', ?, ?, ?, 0)",
                workOrderId, companyId, plantId, itemId, "OT-QC-" + suffix, plannedQty, Timestamp.from(now), userId, Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.hps (id, work_order_id, code, sequence_in_order, planned_qty, unit_of_measure, priority, status, created_by, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, 1, ?, 'UND', 'NORMAL', ?, ?, ?, ?, 0)",
                hpId, workOrderId, "HP-QC-" + suffix, plannedQty, hpStatus.name(), userId, Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.operations (id, hp_id, sequence_no, code, operation_type, description, status, created_by, created_at, updated_at, version) " +
                        "VALUES (?, ?, 10, 'OP-10', 'TORNEADO_CNC', 'Torneado QC', 'COMPLETED', ?, ?, ?, 0)",
                operationId, hpId, userId, Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.operation_schedules (id, operation_id, workstation_id, shift_id, scheduled_date, queue_position, status, scheduled_by_user_id, scheduled_at, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, ?, CURRENT_DATE, 1, 'STARTED', ?, ?, ?, ?, 0)",
                scheduleId, operationId, workstationId, shiftId, userId, Timestamp.from(now), Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.operation_executions (id, operation_id, operation_schedule_id, workstation_id, machine_id, device_id, worker_id, user_id, shift_id, started_at, completed_at, processed_qty, status, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'COMPLETED', ?, ?, 0)",
                executionId, operationId, scheduleId, workstationId, machineId, deviceId, workerId, userId, shiftId, Timestamp.from(now.minus(1, ChronoUnit.HOURS)), Timestamp.from(now), processedQty, Timestamp.from(now), Timestamp.from(now)
        );

        return new TestContext(
                companyId, plantId, areaId, workstationId, machineId, deviceId, workerId,
                userId, inspectorUserId, supervisorUserId, shiftId, workOrderId, hpId,
                operationId, scheduleId, executionId
        );
    }

    @Test
    @DisplayName("1. START vs START concurrente sobre la misma HP: exactamente 1 tiene éxito, 1 falla con ActiveInspectionConflictException")
    void doubleStart_sameHp_exactlyOneSucceeds() throws Exception {
        TestContext ctx = createTestContext(new BigDecimal("10.000"), new BigDecimal("10.000"), HpStatus.PRODUCTION_COMPLETED);

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch readyLatch = new CountDownLatch(2);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(2);

        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger conflictCount = new AtomicInteger(0);

        Runnable task = () -> {
            readyLatch.countDown();
            try {
                startLatch.await();
                qualityService.startInspection(new StartInspectionCommand(ctx.hpId, ctx.inspectorUserId, "Concurrente", Instant.now()));
                successCount.incrementAndGet();
            } catch (ActiveInspectionConflictException e) {
                conflictCount.incrementAndGet();
            } catch (Exception e) {
                // Unexpected error
            } finally {
                doneLatch.countDown();
            }
        };

        executor.submit(task);
        executor.submit(task);

        assertThat(readyLatch.await(5, TimeUnit.SECONDS)).isTrue();
        startLatch.countDown();
        assertThat(doneLatch.await(10, TimeUnit.SECONDS)).isTrue();
        executor.shutdown();

        assertThat(successCount.get()).isEqualTo(1);
        assertThat(conflictCount.get()).isEqualTo(1);

        List<QualityInspection> inspections = inspectionRepository.findByHpIdOrderByStartedAtAsc(ctx.hpId);
        assertThat(inspections).hasSize(1);
        assertThat(inspections.get(0).getStatus()).isEqualTo(InspectionStatus.IN_PROGRESS);
    }

    @Test
    @DisplayName("2. COMPLETE vs COMPLETE concurrente sobre la misma inspección: exactamente 1 tiene éxito, 1 falla con InvalidQualityLifecycleStateException")
    void doubleComplete_sameInspection_exactlyOneSucceeds() throws Exception {
        TestContext ctx = createTestContext(new BigDecimal("10.000"), new BigDecimal("10.000"), HpStatus.PRODUCTION_COMPLETED);

        QualityInspection inspection = qualityService.startInspection(
                new StartInspectionCommand(ctx.hpId, ctx.inspectorUserId, "Start", Instant.now())
        );

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch readyLatch = new CountDownLatch(2);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(2);

        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger failureCount = new AtomicInteger(0);

        Runnable task = () -> {
            readyLatch.countDown();
            try {
                startLatch.await();
                qualityService.completeInspection(new CompleteInspectionCommand(
                        inspection.getId(), new BigDecimal("10.000"), new BigDecimal("10.000"), BigDecimal.ZERO, "Complete concurrente", null, Instant.now()
                ));
                successCount.incrementAndGet();
            } catch (InvalidQualityLifecycleStateException e) {
                failureCount.incrementAndGet();
            } catch (Exception e) {
                // Unexpected
            } finally {
                doneLatch.countDown();
            }
        };

        executor.submit(task);
        executor.submit(task);

        assertThat(readyLatch.await(5, TimeUnit.SECONDS)).isTrue();
        startLatch.countDown();
        assertThat(doneLatch.await(10, TimeUnit.SECONDS)).isTrue();
        executor.shutdown();

        assertThat(successCount.get()).isEqualTo(1);
        assertThat(failureCount.get()).isEqualTo(1);

        QualityInspection reloaded = inspectionRepository.findById(inspection.getId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(InspectionStatus.COMPLETED);
    }

    @Test
    @DisplayName("3. RELEASE vs RELEASE concurrente sobre la misma inspección: exactamente 1 tiene éxito, 1 falla con QualityReleaseAlreadyExistsException")
    void doubleRelease_sameInspection_exactlyOneSucceeds() throws Exception {
        TestContext ctx = createTestContext(new BigDecimal("10.000"), new BigDecimal("10.000"), HpStatus.PRODUCTION_COMPLETED);

        QualityInspection inspection = qualityService.startInspection(
                new StartInspectionCommand(ctx.hpId, ctx.inspectorUserId, "Start", Instant.now())
        );
        qualityService.completeInspection(new CompleteInspectionCommand(
                inspection.getId(), new BigDecimal("10.000"), new BigDecimal("10.000"), BigDecimal.ZERO, "Complete", null, Instant.now()
        ));

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch readyLatch = new CountDownLatch(2);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(2);

        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger failureCount = new AtomicInteger(0);

        Runnable task = () -> {
            readyLatch.countDown();
            try {
                startLatch.await();
                qualityService.releaseInspection(new ReleaseInspectionCommand(
                        inspection.getId(), ctx.supervisorUserId, "Release concurrente", Instant.now()
                ));
                successCount.incrementAndGet();
            } catch (QualityReleaseAlreadyExistsException e) {
                failureCount.incrementAndGet();
            } catch (Exception e) {
                // Unexpected
            } finally {
                doneLatch.countDown();
            }
        };

        executor.submit(task);
        executor.submit(task);

        assertThat(readyLatch.await(5, TimeUnit.SECONDS)).isTrue();
        startLatch.countDown();
        assertThat(doneLatch.await(10, TimeUnit.SECONDS)).isTrue();
        executor.shutdown();

        assertThat(successCount.get()).isEqualTo(1);
        assertThat(failureCount.get()).isEqualTo(1);

        List<QualityRelease> releases = releaseRepository.findByHpIdOrderByReleasedAtAsc(ctx.hpId);
        assertThat(releases).hasSize(1);
        assertThat(releases.get(0).getReleasedQty()).isEqualByComparingTo("10.000");
    }

    @Test
    @DisplayName("4. CREATE NC vs CREATE NC excediendo cobertura: 3+3 con nonconforming=4 -> exactamente 1 tiene éxito, 1 falla con NonConformityCoverageExceededException")
    void concurrentCreateNc_exceedingCoverage_exactlyOneSucceeds() throws Exception {
        TestContext ctx = createTestContext(new BigDecimal("10.000"), new BigDecimal("10.000"), HpStatus.PRODUCTION_COMPLETED);

        QualityInspection inspection = qualityService.startInspection(
                new StartInspectionCommand(ctx.hpId, ctx.inspectorUserId, "Start", Instant.now())
        );
        qualityService.completeInspection(new CompleteInspectionCommand(
                inspection.getId(), new BigDecimal("10.000"), new BigDecimal("6.000"), new BigDecimal("4.000"), "Complete parcial", null, Instant.now()
        ));

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch readyLatch = new CountDownLatch(2);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(2);

        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger failureCount = new AtomicInteger(0);

        Runnable task = () -> {
            readyLatch.countDown();
            try {
                startLatch.await();
                qualityService.createNonConformity(new CreateNonConformityCommand(
                        inspection.getId(), new BigDecimal("3.000"), DefectCode.DIMENSION_FUERA_TOLERANCIA, "Cota excedida", ctx.inspectorUserId, Instant.now()
                ));
                successCount.incrementAndGet();
            } catch (NonConformityCoverageExceededException e) {
                failureCount.incrementAndGet();
            } catch (Exception e) {
                // Unexpected
            } finally {
                doneLatch.countDown();
            }
        };

        executor.submit(task);
        executor.submit(task);

        assertThat(readyLatch.await(5, TimeUnit.SECONDS)).isTrue();
        startLatch.countDown();
        assertThat(doneLatch.await(10, TimeUnit.SECONDS)).isTrue();
        executor.shutdown();

        assertThat(successCount.get()).isEqualTo(1);
        assertThat(failureCount.get()).isEqualTo(1);

        List<NonConformity> ncs = nonConformityRepository.findByInspectionIdOrderByCreatedAtAsc(inspection.getId());
        assertThat(ncs).hasSize(1);
        assertThat(ncs.get(0).getAffectedQty()).isEqualByComparingTo("3.000");
    }

    @Test
    @DisplayName("5. CREATE NC vs CREATE NC dentro de cobertura: 3+1 con nonconforming=4 -> ambos tienen éxito (total 4)")
    void concurrentCreateNc_withinCoverage_bothSucceed() throws Exception {
        TestContext ctx = createTestContext(new BigDecimal("10.000"), new BigDecimal("10.000"), HpStatus.PRODUCTION_COMPLETED);

        QualityInspection inspection = qualityService.startInspection(
                new StartInspectionCommand(ctx.hpId, ctx.inspectorUserId, "Start", Instant.now())
        );
        qualityService.completeInspection(new CompleteInspectionCommand(
                inspection.getId(), new BigDecimal("10.000"), new BigDecimal("6.000"), new BigDecimal("4.000"), "Complete parcial", null, Instant.now()
        ));

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch readyLatch = new CountDownLatch(2);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(2);

        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger failureCount = new AtomicInteger(0);

        executor.submit(() -> {
            readyLatch.countDown();
            try {
                startLatch.await();
                qualityService.createNonConformity(new CreateNonConformityCommand(
                        inspection.getId(), new BigDecimal("3.000"), DefectCode.DIMENSION_FUERA_TOLERANCIA, "Cota 3", ctx.inspectorUserId, Instant.now()
                ));
                successCount.incrementAndGet();
            } catch (Exception e) {
                failureCount.incrementAndGet();
            } finally {
                doneLatch.countDown();
            }
        });

        executor.submit(() -> {
            readyLatch.countDown();
            try {
                startLatch.await();
                qualityService.createNonConformity(new CreateNonConformityCommand(
                        inspection.getId(), new BigDecimal("1.000"), DefectCode.POROSIDAD_MATERIAL, "Porosidad 1", ctx.inspectorUserId, Instant.now()
                ));
                successCount.incrementAndGet();
            } catch (Exception e) {
                failureCount.incrementAndGet();
            } finally {
                doneLatch.countDown();
            }
        });

        assertThat(readyLatch.await(5, TimeUnit.SECONDS)).isTrue();
        startLatch.countDown();
        assertThat(doneLatch.await(10, TimeUnit.SECONDS)).isTrue();
        executor.shutdown();

        assertThat(successCount.get()).isEqualTo(2);
        assertThat(failureCount.get()).isEqualTo(0);

        List<NonConformity> ncs = nonConformityRepository.findByInspectionIdOrderByCreatedAtAsc(inspection.getId());
        assertThat(ncs).hasSize(2);
        BigDecimal sum = ncs.stream().map(NonConformity::getAffectedQty).reduce(BigDecimal.ZERO, BigDecimal::add);
        assertThat(sum).isEqualByComparingTo("4.000");
    }

    @Test
    @DisplayName("6. REWORK vs SCRAP sobre la misma NC: exactamente 1 tiene éxito, 1 falla con NonConformityAlreadyDisposedException")
    void concurrentReworkVsScrap_sameNc_exactlyOneSucceeds() throws Exception {
        TestContext ctx = createTestContext(new BigDecimal("10.000"), new BigDecimal("10.000"), HpStatus.PRODUCTION_COMPLETED);

        QualityInspection inspection = qualityService.startInspection(
                new StartInspectionCommand(ctx.hpId, ctx.inspectorUserId, "Start", Instant.now())
        );
        qualityService.completeInspection(new CompleteInspectionCommand(
                inspection.getId(), new BigDecimal("10.000"), new BigDecimal("8.000"), new BigDecimal("2.000"), "Complete", null, Instant.now()
        ));
        NonConformity nc = qualityService.createNonConformity(new CreateNonConformityCommand(
                inspection.getId(), new BigDecimal("2.000"), DefectCode.DIMENSION_FUERA_TOLERANCIA, "Cota", ctx.inspectorUserId, Instant.now()
        ));

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch readyLatch = new CountDownLatch(2);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(2);

        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger alreadyDisposedCount = new AtomicInteger(0);

        executor.submit(() -> {
            readyLatch.countDown();
            try {
                startLatch.await();
                qualityService.disposeNonConformityAsRework(new DisposeReworkCommand(
                        nc.getId(), "Reproceso", 30, ctx.supervisorUserId, Instant.now()
                ));
                successCount.incrementAndGet();
            } catch (NonConformityAlreadyDisposedException e) {
                alreadyDisposedCount.incrementAndGet();
            } catch (Exception e) {
                // Unexpected
            } finally {
                doneLatch.countDown();
            }
        });

        executor.submit(() -> {
            readyLatch.countDown();
            try {
                startLatch.await();
                qualityService.disposeNonConformityAsScrap(new DisposeScrapCommand(
                        nc.getId(), "DEFECTO_FATAL", "Chatarra", ctx.supervisorUserId, Instant.now()
                ));
                successCount.incrementAndGet();
            } catch (NonConformityAlreadyDisposedException e) {
                alreadyDisposedCount.incrementAndGet();
            } catch (Exception e) {
                // Unexpected
            } finally {
                doneLatch.countDown();
            }
        });

        assertThat(readyLatch.await(5, TimeUnit.SECONDS)).isTrue();
        startLatch.countDown();
        assertThat(doneLatch.await(10, TimeUnit.SECONDS)).isTrue();
        executor.shutdown();

        assertThat(successCount.get()).isEqualTo(1);
        assertThat(alreadyDisposedCount.get()).isEqualTo(1);

        NonConformity reloaded = nonConformityRepository.findById(nc.getId()).orElseThrow();
        assertThat(reloaded.getDisposition()).isIn(NonConformityDisposition.REWORK, NonConformityDisposition.SCRAP);

        if (reloaded.getDisposition() == NonConformityDisposition.REWORK) {
            assertThat(reworkCycleRepository.findByHpIdOrderByCycleNumberAsc(ctx.hpId)).hasSize(1);
            assertThat(scrapRecordRepository.findByHpIdOrderByCreatedAtAsc(ctx.hpId)).isEmpty();
        } else {
            assertThat(scrapRecordRepository.findByHpIdOrderByCreatedAtAsc(ctx.hpId)).hasSize(1);
            assertThat(reworkCycleRepository.findByHpIdOrderByCycleNumberAsc(ctx.hpId)).isEmpty();
        }
    }

    @Test
    @DisplayName("7. REWORK vs REWORK sobre la misma NC: exactamente 1 tiene éxito, 1 falla con NonConformityAlreadyDisposedException")
    void doubleRework_sameNc_exactlyOneSucceeds() throws Exception {
        TestContext ctx = createTestContext(new BigDecimal("10.000"), new BigDecimal("10.000"), HpStatus.PRODUCTION_COMPLETED);

        QualityInspection inspection = qualityService.startInspection(
                new StartInspectionCommand(ctx.hpId, ctx.inspectorUserId, "Start", Instant.now())
        );
        qualityService.completeInspection(new CompleteInspectionCommand(
                inspection.getId(), new BigDecimal("10.000"), new BigDecimal("8.000"), new BigDecimal("2.000"), "Complete", null, Instant.now()
        ));
        NonConformity nc = qualityService.createNonConformity(new CreateNonConformityCommand(
                inspection.getId(), new BigDecimal("2.000"), DefectCode.DIMENSION_FUERA_TOLERANCIA, "Cota", ctx.inspectorUserId, Instant.now()
        ));

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch readyLatch = new CountDownLatch(2);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(2);

        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger failureCount = new AtomicInteger(0);

        Runnable task = () -> {
            readyLatch.countDown();
            try {
                startLatch.await();
                qualityService.disposeNonConformityAsRework(new DisposeReworkCommand(
                        nc.getId(), "Reprocesar diámetro", 30, ctx.supervisorUserId, Instant.now()
                ));
                successCount.incrementAndGet();
            } catch (NonConformityAlreadyDisposedException e) {
                failureCount.incrementAndGet();
            } catch (Exception e) {
                // Unexpected
            } finally {
                doneLatch.countDown();
            }
        };

        executor.submit(task);
        executor.submit(task);

        assertThat(readyLatch.await(5, TimeUnit.SECONDS)).isTrue();
        startLatch.countDown();
        assertThat(doneLatch.await(10, TimeUnit.SECONDS)).isTrue();
        executor.shutdown();

        assertThat(successCount.get()).isEqualTo(1);
        assertThat(failureCount.get()).isEqualTo(1);

        assertThat(reworkCycleRepository.findByHpIdOrderByCycleNumberAsc(ctx.hpId)).hasSize(1);
    }

    @Test
    @DisplayName("8. Creación concurrente de Operation REWORK sobre diferentes NCs de la misma HP: distintos sequence_no (20 y 30), nunca dos 20")
    void concurrentRework_differentNcs_sameHp_distinctSequenceNumbers() throws Exception {
        TestContext ctx = createTestContext(new BigDecimal("10.000"), new BigDecimal("10.000"), HpStatus.PRODUCTION_COMPLETED);

        QualityInspection inspection = qualityService.startInspection(
                new StartInspectionCommand(ctx.hpId, ctx.inspectorUserId, "Start", Instant.now())
        );
        qualityService.completeInspection(new CompleteInspectionCommand(
                inspection.getId(), new BigDecimal("10.000"), new BigDecimal("6.000"), new BigDecimal("4.000"), "Complete", null, Instant.now()
        ));
        NonConformity nc1 = qualityService.createNonConformity(new CreateNonConformityCommand(
                inspection.getId(), new BigDecimal("2.000"), DefectCode.DIMENSION_FUERA_TOLERANCIA, "Cota 1", ctx.inspectorUserId, Instant.now()
        ));
        NonConformity nc2 = qualityService.createNonConformity(new CreateNonConformityCommand(
                inspection.getId(), new BigDecimal("2.000"), DefectCode.RUGOSIDAD_INSUFICIENTE, "Rugosidad 2", ctx.inspectorUserId, Instant.now()
        ));

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch readyLatch = new CountDownLatch(2);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(2);

        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger failureCount = new AtomicInteger(0);

        executor.submit(() -> {
            readyLatch.countDown();
            try {
                startLatch.await();
                qualityService.disposeNonConformityAsRework(new DisposeReworkCommand(
                        nc1.getId(), "Reproceso NC1", 30, ctx.supervisorUserId, Instant.now()
                ));
                successCount.incrementAndGet();
            } catch (Exception e) {
                failureCount.incrementAndGet();
            } finally {
                doneLatch.countDown();
            }
        });

        executor.submit(() -> {
            readyLatch.countDown();
            try {
                startLatch.await();
                qualityService.disposeNonConformityAsRework(new DisposeReworkCommand(
                        nc2.getId(), "Reproceso NC2", 45, ctx.supervisorUserId, Instant.now()
                ));
                successCount.incrementAndGet();
            } catch (Exception e) {
                failureCount.incrementAndGet();
            } finally {
                doneLatch.countDown();
            }
        });

        assertThat(readyLatch.await(5, TimeUnit.SECONDS)).isTrue();
        startLatch.countDown();
        assertThat(doneLatch.await(10, TimeUnit.SECONDS)).isTrue();
        executor.shutdown();

        assertThat(successCount.get()).isEqualTo(2);
        assertThat(failureCount.get()).isEqualTo(0);

        List<Operation> reworkOps = operationRepository.findByHpIdOrderBySequenceNoAsc(ctx.hpId).stream()
                .filter(op -> "REWORK".equals(op.getOperationType()))
                .toList();

        assertThat(reworkOps).hasSize(2);
        int seq1 = reworkOps.get(0).getSequenceNo();
        int seq2 = reworkOps.get(1).getSequenceNo();

        // Sequence numbers must be distinct (20 and 30, never duplicate)
        assertThat(seq1).isEqualTo(20);
        assertThat(seq2).isEqualTo(30);
        assertThat(reworkOps.get(0).getCode()).isEqualTo("OP-R20");
        assertThat(reworkOps.get(1).getCode()).isEqualTo("OP-R30");

        Hp hp = hpRepository.findById(ctx.hpId).orElseThrow();
        assertThat(hp.getStatus()).isEqualTo(HpStatus.IN_PRODUCTION);
    }

    @Test
    @DisplayName("9. START de reinspección concurrente sobre la misma HP: exactamente 1 tiene éxito (REWORK_REINSPECTION), 1 falla con ActiveInspectionConflictException")
    void doubleStartReinspection_sameHp_exactlyOneSucceeds() throws Exception {
        TestContext ctx = createTestContext(new BigDecimal("10.000"), new BigDecimal("10.000"), HpStatus.PRODUCTION_COMPLETED);

        QualityInspection inspection = qualityService.startInspection(
                new StartInspectionCommand(ctx.hpId, ctx.inspectorUserId, "Start", Instant.now())
        );
        qualityService.completeInspection(new CompleteInspectionCommand(
                inspection.getId(), new BigDecimal("10.000"), new BigDecimal("8.000"), new BigDecimal("2.000"), "Complete", null, Instant.now()
        ));
        NonConformity nc = qualityService.createNonConformity(new CreateNonConformityCommand(
                inspection.getId(), new BigDecimal("2.000"), DefectCode.DIMENSION_FUERA_TOLERANCIA, "Cota", ctx.inspectorUserId, Instant.now()
        ));
        ReworkCycle rc = qualityService.disposeNonConformityAsRework(new DisposeReworkCommand(
                nc.getId(), "Reproceso", 30, ctx.supervisorUserId, Instant.now()
        ));

        // Complete the rework operation and create completed execution
        Operation reworkOp = operationRepository.findByReworkCycleId(rc.getId()).orElseThrow();
        reworkOp.setStatus(OperationStatus.COMPLETED);
        operationRepository.save(reworkOp);

        Instant now = Instant.now();
        UUID reworkScheduleId = UUID.randomUUID();
        jdbcTemplate.update(
                "INSERT INTO app.operation_schedules (id, operation_id, workstation_id, shift_id, scheduled_date, queue_position, status, scheduled_by_user_id, scheduled_at, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, ?, CURRENT_DATE, 1, 'STARTED', ?, ?, ?, ?, 0)",
                reworkScheduleId, reworkOp.getId(), ctx.workstationId, ctx.shiftId, ctx.userId, Timestamp.from(now), Timestamp.from(now), Timestamp.from(now)
        );

        UUID reworkExecId = UUID.randomUUID();
        jdbcTemplate.update(
                "INSERT INTO app.operation_executions (id, operation_id, operation_schedule_id, workstation_id, machine_id, device_id, worker_id, user_id, shift_id, started_at, completed_at, processed_qty, status, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 2.000, 'COMPLETED', ?, ?, 0)",
                reworkExecId, reworkOp.getId(), reworkScheduleId, ctx.workstationId, ctx.machineId, ctx.deviceId, ctx.workerId, ctx.userId, ctx.shiftId, Timestamp.from(now.minus(30, ChronoUnit.MINUTES)), Timestamp.from(now), Timestamp.from(now), Timestamp.from(now)
        );

        // Transition HP status back to PRODUCTION_COMPLETED for reinspection
        Hp hp = hpRepository.findById(ctx.hpId).orElseThrow();
        hp.setStatus(HpStatus.PRODUCTION_COMPLETED);
        hpRepository.save(hp);

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch readyLatch = new CountDownLatch(2);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(2);

        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger conflictCount = new AtomicInteger(0);

        Runnable task = () -> {
            readyLatch.countDown();
            try {
                startLatch.await();
                qualityService.startInspection(new StartInspectionCommand(ctx.hpId, ctx.inspectorUserId, "Reinspección concurrente", Instant.now()));
                successCount.incrementAndGet();
            } catch (ActiveInspectionConflictException e) {
                conflictCount.incrementAndGet();
            } catch (Exception e) {
                // Unexpected
            } finally {
                doneLatch.countDown();
            }
        };

        executor.submit(task);
        executor.submit(task);

        assertThat(readyLatch.await(5, TimeUnit.SECONDS)).isTrue();
        startLatch.countDown();
        assertThat(doneLatch.await(10, TimeUnit.SECONDS)).isTrue();
        executor.shutdown();

        assertThat(successCount.get()).isEqualTo(1);
        assertThat(conflictCount.get()).isEqualTo(1);

        List<QualityInspection> inspections = inspectionRepository.findByHpIdOrderByStartedAtAsc(ctx.hpId);
        // Initial inspection (COMPLETED) + Reinspection (IN_PROGRESS) = 2
        assertThat(inspections).hasSize(2);
        QualityInspection reinspection = inspections.get(1);
        assertThat(reinspection.getInspectionType()).isEqualTo(InspectionType.REWORK_REINSPECTION);
        assertThat(reinspection.getStatus()).isEqualTo(InspectionStatus.IN_PROGRESS);
        assertThat(reinspection.getReworkCycle().getId()).isEqualTo(rc.getId());
    }

    @Test
    @DisplayName("10. REWORK vs SCRAP concurrente sobre diferentes NCs de la misma HP: ambos tienen éxito, uno crea ReworkCycle+Operation y otro crea ScrapRecord")
    void reworkVsScrap_differentNcs_sameHp_bothSucceed() throws Exception {
        TestContext ctx = createTestContext(new BigDecimal("10.000"), new BigDecimal("10.000"), HpStatus.PRODUCTION_COMPLETED);

        QualityInspection inspection = qualityService.startInspection(
                new StartInspectionCommand(ctx.hpId, ctx.inspectorUserId, "Start", Instant.now())
        );
        qualityService.completeInspection(new CompleteInspectionCommand(
                inspection.getId(), new BigDecimal("10.000"), new BigDecimal("6.000"), new BigDecimal("4.000"), "Complete", null, Instant.now()
        ));
        NonConformity nc1 = qualityService.createNonConformity(new CreateNonConformityCommand(
                inspection.getId(), new BigDecimal("2.000"), DefectCode.DIMENSION_FUERA_TOLERANCIA, "Cota", ctx.inspectorUserId, Instant.now()
        ));
        NonConformity nc2 = qualityService.createNonConformity(new CreateNonConformityCommand(
                inspection.getId(), new BigDecimal("2.000"), DefectCode.POROSIDAD_MATERIAL, "Porosidad", ctx.inspectorUserId, Instant.now()
        ));

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch readyLatch = new CountDownLatch(2);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(2);

        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger failureCount = new AtomicInteger(0);

        executor.submit(() -> {
            readyLatch.countDown();
            try {
                startLatch.await();
                qualityService.disposeNonConformityAsRework(new DisposeReworkCommand(
                        nc1.getId(), "Reprocesar NC1", 30, ctx.supervisorUserId, Instant.now()
                ));
                successCount.incrementAndGet();
            } catch (Exception e) {
                failureCount.incrementAndGet();
            } finally {
                doneLatch.countDown();
            }
        });

        executor.submit(() -> {
            readyLatch.countDown();
            try {
                startLatch.await();
                qualityService.disposeNonConformityAsScrap(new DisposeScrapCommand(
                        nc2.getId(), "DEFECTO_POROSIDAD", "Chatarra NC2", ctx.supervisorUserId, Instant.now()
                ));
                successCount.incrementAndGet();
            } catch (Exception e) {
                failureCount.incrementAndGet();
            } finally {
                doneLatch.countDown();
            }
        });

        assertThat(readyLatch.await(5, TimeUnit.SECONDS)).isTrue();
        startLatch.countDown();
        assertThat(doneLatch.await(10, TimeUnit.SECONDS)).isTrue();
        executor.shutdown();

        assertThat(successCount.get()).isEqualTo(2);
        assertThat(failureCount.get()).isEqualTo(0);

        NonConformity reloaded1 = nonConformityRepository.findById(nc1.getId()).orElseThrow();
        NonConformity reloaded2 = nonConformityRepository.findById(nc2.getId()).orElseThrow();
        assertThat(reloaded1.getDisposition()).isEqualTo(NonConformityDisposition.REWORK);
        assertThat(reloaded2.getDisposition()).isEqualTo(NonConformityDisposition.SCRAP);

        assertThat(reworkCycleRepository.findByHpIdOrderByCycleNumberAsc(ctx.hpId)).hasSize(1);
        assertThat(scrapRecordRepository.findByHpIdOrderByCreatedAtAsc(ctx.hpId)).hasSize(1);

        Hp hp = hpRepository.findById(ctx.hpId).orElseThrow();
        assertThat(hp.getStatus()).isEqualTo(HpStatus.IN_PRODUCTION);
    }
}
