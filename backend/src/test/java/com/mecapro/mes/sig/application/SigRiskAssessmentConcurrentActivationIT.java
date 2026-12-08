package com.mecapro.mes.sig.application;

import com.mecapro.mes.infrastructure.PostgresContainerBase;
import com.mecapro.mes.organization.domain.AreaType;
import com.mecapro.mes.sig.application.command.AddRiskAssessmentItemCommand;
import com.mecapro.mes.sig.application.command.CreateRiskAssessmentCommand;
import com.mecapro.mes.sig.application.dto.SigRiskAssessmentDto;
import com.mecapro.mes.sig.application.exception.SigConflictException;
import com.mecapro.mes.sig.domain.SigRiskAssessmentStatus;
import com.mecapro.mes.sig.infrastructure.persistence.SigRiskAssessmentJpaEntity;
import com.mecapro.mes.sig.infrastructure.persistence.SigRiskAssessmentJpaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Fase 9 — SIG: Concurrent IPERC Assessment Activation Integration Test")
class SigRiskAssessmentConcurrentActivationIT extends PostgresContainerBase {

    @Autowired
    private SigRiskAssessmentApplicationService assessmentService;

    @Autowired
    private SigRiskAssessmentJpaRepository assessmentRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private UUID companyId;
    private UUID plantId;
    private UUID areaId;
    private UUID userId1;
    private UUID userId2;

    @BeforeEach
    void setUpMasterData() {
        companyId = UUID.randomUUID();
        plantId = UUID.randomUUID();
        areaId = UUID.randomUUID();
        userId1 = UUID.randomUUID();
        userId2 = UUID.randomUUID();

        Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);

        // 1. Company
        jdbcTemplate.update(
                "INSERT INTO app.companies (id, code, name, active, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?)",
                companyId, "CMP-CONC-" + companyId.toString().substring(0, 8), "Empresa Concurrency Test", true, Timestamp.from(now), Timestamp.from(now)
        );

        // 2. Plant
        jdbcTemplate.update(
                "INSERT INTO app.plants (id, company_id, code, name, status, created_at, updated_at) VALUES (?, ?, ?, ?, 'ACTIVA', ?, ?)",
                plantId, companyId, "PLT-CONC-" + plantId.toString().substring(0, 8), "Planta Concurrency Test", Timestamp.from(now), Timestamp.from(now)
        );

        // 3. Area
        jdbcTemplate.update(
                "INSERT INTO app.areas (id, plant_id, code, name, area_type, status, created_at, updated_at) VALUES (?, ?, ?, ?, 'MECANIZADO', 'ACTIVA', ?, ?)",
                areaId, plantId, "AREA-CONC-" + areaId.toString().substring(0, 8), "Area Concurrency Test", Timestamp.from(now), Timestamp.from(now)
        );

        // 4. Users
        jdbcTemplate.update(
                "INSERT INTO app.users (id, company_id, username, password_hash, status, created_at, updated_at) VALUES (?, ?, ?, 'pwd', 'ACTIVE', ?, ?)",
                userId1, companyId, "usr1." + userId1.toString().substring(0, 8), Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.users (id, company_id, username, password_hash, status, created_at, updated_at) VALUES (?, ?, ?, 'pwd', 'ACTIVE', ?, ?)",
                userId2, companyId, "usr2." + userId2.toString().substring(0, 8), Timestamp.from(now), Timestamp.from(now)
        );
    }

    @Test
    @DisplayName("Race 1: Two concurrent transactions activating different DRAFTs with identical logical identity without prior ACTIVE")
    void concurrentActivation_noPriorActive_exactlyOneWinsAndOtherConflicts() throws Exception {
        String code = "IPERC-RACE1";

        // Create Draft 1
        SigRiskAssessmentDto draft1 = assessmentService.createRiskAssessment(
                new CreateRiskAssessmentCommand(companyId, plantId, areaId, code, "Draft A Matrix", userId1)
        );
        assessmentService.addRiskAssessmentItem(new AddRiskAssessmentItemCommand(
                draft1.id(), "Milling", "Facing", true, "Chips", "Eye injury", "Goggles", "Shield", 2, 3, userId1
        ));

        // Create Draft 2 (same logical identity: same company, plant, area, code)
        // Need direct repository save or separate code if code unique?
        // Wait, V9 constraint on draft code: uq_sig_risk_assessments_code_rev is (company_id, plant_id, COALESCE(area_id), code, revision_number)
        // Since revision_number would collide if both are rev 1, Draft 2 can have revision_number = 2 or separate draft ID:
        // Let's create Draft 2 with revision 2 to satisfy uq_sig_risk_assessments_code_rev:
        UUID draft2Id = UUID.randomUUID();
        Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
        jdbcTemplate.update(
                "INSERT INTO app.sig_risk_assessments (id, company_id, plant_id, area_id, code, name, revision_number, status, created_by_user_id, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, ?, ?, 'Draft B Matrix', 2, 'DRAFT', ?, ?, ?, 0)",
                draft2Id, companyId, plantId, areaId, code, userId2, Timestamp.from(now), Timestamp.from(now)
        );

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch startGate = new CountDownLatch(1);

        Callable<SigRiskAssessmentDto> task1 = () -> {
            startGate.await();
            return assessmentService.activateRiskAssessment(draft1.id(), userId1, LocalDate.of(2026, 10, 1));
        };

        Callable<SigRiskAssessmentDto> task2 = () -> {
            startGate.await();
            return assessmentService.activateRiskAssessment(draft2Id, userId2, LocalDate.of(2026, 10, 1));
        };

        Future<SigRiskAssessmentDto> future1 = executor.submit(task1);
        Future<SigRiskAssessmentDto> future2 = executor.submit(task2);

        // Fire both threads simultaneously
        startGate.countDown();

        SigRiskAssessmentDto result1 = null;
        SigRiskAssessmentDto result2 = null;
        Throwable error1 = null;
        Throwable error2 = null;

        try {
            result1 = future1.get(10, TimeUnit.SECONDS);
        } catch (ExecutionException e) {
            error1 = e.getCause();
        }

        try {
            result2 = future2.get(10, TimeUnit.SECONDS);
        } catch (ExecutionException e) {
            error2 = e.getCause();
        }

        executor.shutdown();

        // Exactly one must succeed and one must fail with SigConflictException
        boolean task1Won = result1 != null && error1 == null;
        boolean task2Won = result2 != null && error2 == null;

        assertThat(task1Won ^ task2Won)
                .as("Exactly one task must win (XOR): task1Won=%s, task2Won=%s", task1Won, task2Won)
                .isTrue();

        Throwable loserError = task1Won ? error2 : error1;
        assertThat(loserError)
                .isNotNull()
                .isInstanceOf(SigConflictException.class)
                .hasMessageContaining("Concurrent activation conflict");

        // Database assertions: Exactly 1 row in app.sig_risk_assessments has status = 'ACTIVE'
        Integer activeCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM app.sig_risk_assessments WHERE company_id = ? AND plant_id = ? AND area_id = ? AND code = ? AND status = 'ACTIVE'",
                Integer.class, companyId, plantId, areaId, code
        );
        assertThat(activeCount).isEqualTo(1);

        // The losing draft remains in DRAFT status (its transaction rolled back)
        UUID loserId = task1Won ? draft2Id : draft1.id();
        SigRiskAssessmentJpaEntity loserEntity = assessmentRepository.findById(loserId).orElseThrow();
        assertThat(loserEntity.getStatus()).isEqualTo(SigRiskAssessmentStatus.DRAFT);
    }

    @Test
    @DisplayName("Race 2: ACTIVE rev1 exists, two concurrent transactions activate rev2 and rev3: exactly one ACTIVE, rev1 superseded, loser rolled back")
    void concurrentActivation_existingActive_exactlyOneBecomesActiveAndPriorSuperseded() throws Exception {
        String code = "IPERC-RACE2";

        // 1. Create and activate initial revision 1
        SigRiskAssessmentDto rev1 = assessmentService.createRiskAssessment(
                new CreateRiskAssessmentCommand(companyId, plantId, areaId, code, "Rev 1 Matrix", userId1)
        );
        rev1 = assessmentService.activateRiskAssessment(rev1.id(), userId1, LocalDate.of(2026, 9, 1));
        assertThat(rev1.status()).isEqualTo(SigRiskAssessmentStatus.ACTIVE);

        // 2. Create Draft Rev 2
        SigRiskAssessmentDto rev2 = assessmentService.createRevision(rev1.id(), userId1);
        assertThat(rev2.revisionNumber()).isEqualTo(2);
        assertThat(rev2.status()).isEqualTo(SigRiskAssessmentStatus.DRAFT);

        // 3. Create Draft Rev 3 directly via SQL
        UUID rev3Id = UUID.randomUUID();
        Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
        jdbcTemplate.update(
                "INSERT INTO app.sig_risk_assessments (id, company_id, plant_id, area_id, code, name, revision_number, status, created_by_user_id, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, ?, ?, 'Rev 3 Matrix', 3, 'DRAFT', ?, ?, ?, 0)",
                rev3Id, companyId, plantId, areaId, code, userId2, Timestamp.from(now), Timestamp.from(now)
        );

        final UUID rev1Id = rev1.id();
        final UUID rev2Id = rev2.id();
        TransactionTemplate txTemplate = new TransactionTemplate(transactionManager);
        ExecutorService executor = Executors.newFixedThreadPool(3);
        CountDownLatch rev1Locked = new CountDownLatch(1);
        CountDownLatch releaseRev1 = new CountDownLatch(1);
        AtomicInteger holderPid = new AtomicInteger(-1);
        AtomicInteger task1Pid = new AtomicInteger(-1);
        AtomicInteger task2Pid = new AtomicInteger(-1);
        AtomicReference<Throwable> holderError = new AtomicReference<>();

        Future<?> holderFuture = executor.submit(() -> {
            try {
                txTemplate.executeWithoutResult(status -> {
                    jdbcTemplate.queryForObject(
                            "SELECT id FROM app.sig_risk_assessments WHERE id = ? FOR UPDATE",
                            UUID.class, rev1Id
                    );
                    Integer pid = jdbcTemplate.queryForObject("SELECT pg_backend_pid()", Integer.class);
                    holderPid.set(pid != null ? pid : -1);
                    rev1Locked.countDown();
                    try {
                        assertThat(releaseRev1.await(10, TimeUnit.SECONDS)).isTrue();
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        throw new RuntimeException(e);
                    }
                });
            } catch (Throwable t) {
                holderError.set(t);
                rev1Locked.countDown();
            }
        });

        assertThat(rev1Locked.await(5, TimeUnit.SECONDS)).isTrue();
        assertThat(holderError.get()).isNull();
        assertThat(holderPid.get()).isPositive();

        SigRiskAssessmentDto result1 = null;
        SigRiskAssessmentDto result2 = null;
        Throwable error1 = null;
        Throwable error2 = null;

        try {
            Callable<SigRiskAssessmentDto> task1 = () -> txTemplate.execute(status -> {
                Integer pid = jdbcTemplate.queryForObject("SELECT pg_backend_pid()", Integer.class);
                task1Pid.set(pid != null ? pid : -1);
                return assessmentService.activateRiskAssessment(rev2Id, userId1, LocalDate.of(2026, 10, 15));
            });

            Callable<SigRiskAssessmentDto> task2 = () -> txTemplate.execute(status -> {
                Integer pid = jdbcTemplate.queryForObject("SELECT pg_backend_pid()", Integer.class);
                task2Pid.set(pid != null ? pid : -1);
                return assessmentService.activateRiskAssessment(rev3Id, userId2, LocalDate.of(2026, 10, 15));
            });

            Future<SigRiskAssessmentDto> future1 = executor.submit(task1);
            Future<SigRiskAssessmentDto> future2 = executor.submit(task2);

            // Wait until PostgreSQL confirms BOTH task1's PID and task2's PID are
            // directly or transitively blocked by holderPid's row lock on rev1.
            awaitBothTasksBlockedByHolder(holderPid.get(), task1Pid, task2Pid, future1, future2);

            releaseRev1.countDown();
            holderFuture.get(10, TimeUnit.SECONDS);
            assertThat(holderError.get()).isNull();

            try {
                result1 = future1.get(10, TimeUnit.SECONDS);
            } catch (ExecutionException e) {
                error1 = e.getCause();
            }

            try {
                result2 = future2.get(10, TimeUnit.SECONDS);
            } catch (ExecutionException e) {
                error2 = e.getCause();
            }
        } finally {
            releaseRev1.countDown();
            executor.shutdownNow();
            executor.awaitTermination(5, TimeUnit.SECONDS);
        }

        boolean task1Won = result1 != null && error1 == null;
        boolean task2Won = result2 != null && error2 == null;

        assertThat(task1Won ^ task2Won)
                .as("Exactly one task must win: task1Won=%s, task2Won=%s", task1Won, task2Won)
                .isTrue();

        Throwable loserError = task1Won ? error2 : error1;
        assertThat(loserError)
                .isNotNull()
                .isInstanceOf(SigConflictException.class)
                .hasMessageContaining("Concurrent activation conflict");

        // DB Assertions:
        // Total ACTIVE must be EXACTLY 1
        Integer activeCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM app.sig_risk_assessments WHERE company_id = ? AND plant_id = ? AND area_id = ? AND code = ? AND status = 'ACTIVE'",
                Integer.class, companyId, plantId, areaId, code
        );
        assertThat(activeCount).isEqualTo(1);

        // rev1 MUST be SUPERSEDED
        SigRiskAssessmentJpaEntity rev1Entity = assessmentRepository.findById(rev1.id()).orElseThrow();
        assertThat(rev1Entity.getStatus()).isEqualTo(SigRiskAssessmentStatus.SUPERSEDED);

        // The losing draft MUST STILL be DRAFT (rolled back completely)
        UUID loserId = task1Won ? rev3Id : rev2Id;
        SigRiskAssessmentJpaEntity loserEntity = assessmentRepository.findById(loserId).orElseThrow();
        assertThat(loserEntity.getStatus()).isEqualTo(SigRiskAssessmentStatus.DRAFT);
    }

    @Test
    @DisplayName("Sequential activations: rev1 -> rev2 -> rev3 succeed in order and supersede prior ACTIVE per spec")
    void sequentialActivation_existingActive_bothSucceedInOrder() {
        String code = "IPERC-SEQ";

        SigRiskAssessmentDto rev1 = assessmentService.createRiskAssessment(
                new CreateRiskAssessmentCommand(companyId, plantId, areaId, code, "Rev 1", userId1)
        );
        rev1 = assessmentService.activateRiskAssessment(rev1.id(), userId1, LocalDate.of(2026, 9, 1));
        assertThat(rev1.status()).isEqualTo(SigRiskAssessmentStatus.ACTIVE);

        SigRiskAssessmentDto rev2 = assessmentService.createRevision(rev1.id(), userId1);
        UUID rev3Id = UUID.randomUUID();
        Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
        jdbcTemplate.update(
                "INSERT INTO app.sig_risk_assessments (id, company_id, plant_id, area_id, code, name, revision_number, status, created_by_user_id, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, ?, ?, 'Rev 3', 3, 'DRAFT', ?, ?, ?, 0)",
                rev3Id, companyId, plantId, areaId, code, userId2, Timestamp.from(now), Timestamp.from(now)
        );

        SigRiskAssessmentDto activatedRev2 = assessmentService.activateRiskAssessment(rev2.id(), userId1, LocalDate.of(2026, 10, 15));
        SigRiskAssessmentDto activatedRev3 = assessmentService.activateRiskAssessment(rev3Id, userId2, LocalDate.of(2026, 10, 16));

        assertThat(activatedRev2.status()).isEqualTo(SigRiskAssessmentStatus.ACTIVE);
        assertThat(activatedRev3.status()).isEqualTo(SigRiskAssessmentStatus.ACTIVE);

        assertThat(assessmentRepository.findById(rev1.id()).orElseThrow().getStatus())
                .isEqualTo(SigRiskAssessmentStatus.SUPERSEDED);
        assertThat(assessmentRepository.findById(rev2.id()).orElseThrow().getStatus())
                .isEqualTo(SigRiskAssessmentStatus.SUPERSEDED);
        assertThat(assessmentRepository.findById(rev3Id).orElseThrow().getStatus())
                .isEqualTo(SigRiskAssessmentStatus.ACTIVE);

        Integer activeCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM app.sig_risk_assessments WHERE company_id = ? AND plant_id = ? AND area_id = ? AND code = ? AND status = 'ACTIVE'",
                Integer.class, companyId, plantId, areaId, code
        );
        assertThat(activeCount).isEqualTo(1);
    }

    private void awaitBothTasksBlockedByHolder(
            int holderBackendPid,
            AtomicInteger task1Pid,
            AtomicInteger task2Pid,
            Future<?> f1,
            Future<?> f2) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        boolean p1Blocked = false;
        boolean p2Blocked = false;
        while (System.nanoTime() < deadline) {
            int p1 = task1Pid.get();
            int p2 = task2Pid.get();
            if (p1 > 0 && p2 > 0) {
                p1Blocked = isTransitivelyBlockedBy(p1, holderBackendPid);
                p2Blocked = isTransitivelyBlockedBy(p2, holderBackendPid);
                if (p1Blocked && p2Blocked) {
                    return;
                }
            }
            if (f1.isDone() || f2.isDone()) {
                break;
            }
            Thread.sleep(25);
        }
        String f1State = f1.isDone() ? "done" : "running";
        String f2State = f2.isDone() ? "done" : "running";
        if (f1.isDone()) {
            try { f1.get(); } catch (ExecutionException e) { f1State = "failed:" + e.getCause(); }
        }
        if (f2.isDone()) {
            try { f2.get(); } catch (ExecutionException e) { f2State = "failed:" + e.getCause(); }
        }
        throw new AssertionError("Timed out waiting for task1Pid=" + task1Pid.get() + " (blocked=" + p1Blocked
                + ") and task2Pid=" + task2Pid.get() + " (blocked=" + p2Blocked + ") to block on holderPid="
                + holderBackendPid + " (f1=" + f1State + ", f2=" + f2State + ")");
    }

    private boolean isTransitivelyBlockedBy(int waiterPid, int holderBackendPid) {
        Boolean blocked = jdbcTemplate.queryForObject(
                "WITH RECURSIVE chain(pid) AS (" +
                        "  SELECT unnest(pg_blocking_pids(?)) " +
                        "  UNION " +
                        "  SELECT unnest(pg_blocking_pids(c.pid)) FROM chain c" +
                        ") SELECT EXISTS(SELECT 1 FROM chain WHERE pid = ?)",
                Boolean.class, waiterPid, holderBackendPid
        );
        return Boolean.TRUE.equals(blocked);
    }
}
