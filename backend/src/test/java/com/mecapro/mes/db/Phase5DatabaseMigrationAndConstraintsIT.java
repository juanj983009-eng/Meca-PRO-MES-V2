package com.mecapro.mes.db;

import com.mecapro.mes.infrastructure.PostgresContainerBase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.Time;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class Phase5DatabaseMigrationAndConstraintsIT extends PostgresContainerBase {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private UUID companyId;
    private UUID plantId;
    private UUID areaId;
    private UUID workstation1Id;
    private UUID workstation2Id;
    private UUID machine1Id;
    private UUID machine2Id;
    private UUID device1Id;
    private UUID device2Id;
    private UUID worker1Id;
    private UUID worker2Id;
    private UUID userId;
    private UUID user2Id;
    private UUID shift1Id;
    private UUID shift2Id;
    private UUID workOrderId;
    private UUID hpId;
    private UUID operation1Id;
    private UUID operation2Id;
    private UUID operation3Id;
    private UUID schedule1Id;
    private UUID schedule2Id;
    private UUID schedule3Id;
    private UUID itemId;

    @BeforeEach
    void setUpTestData() {
        companyId = UUID.randomUUID();
        plantId = UUID.randomUUID();
        areaId = UUID.randomUUID();
        workstation1Id = UUID.randomUUID();
        workstation2Id = UUID.randomUUID();
        machine1Id = UUID.randomUUID();
        machine2Id = UUID.randomUUID();
        device1Id = UUID.randomUUID();
        device2Id = UUID.randomUUID();
        worker1Id = UUID.randomUUID();
        worker2Id = UUID.randomUUID();
        userId = UUID.randomUUID();
        user2Id = UUID.randomUUID();
        shift1Id = UUID.randomUUID();
        shift2Id = UUID.randomUUID();
        workOrderId = UUID.randomUUID();
        hpId = UUID.randomUUID();
        operation1Id = UUID.randomUUID();
        operation2Id = UUID.randomUUID();
        operation3Id = UUID.randomUUID();
        schedule1Id = UUID.randomUUID();
        schedule2Id = UUID.randomUUID();
        schedule3Id = UUID.randomUUID();
        itemId = UUID.randomUUID();

        Instant now = Instant.now();

        // 1. Company
        jdbcTemplate.update(
                "INSERT INTO app.companies (id, code, name, active, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?)",
                companyId, "COMP-P5-" + companyId.toString().substring(0, 8), "Empresa P5", true, Timestamp.from(now), Timestamp.from(now)
        );

        // 1.1 Item for Company
        jdbcTemplate.update(
                "INSERT INTO app.items (id, company_id, code, name, item_type, unit_of_measure, lot_tracked, min_stock, active, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, 'Item P5', 'FINISHED_GOOD', 'PIECE', FALSE, 0, TRUE, ?, ?, 0)",
                itemId, companyId, "ITM-P5-" + itemId.toString().substring(0, 8), Timestamp.from(now), Timestamp.from(now)
        );

        // 2. Plant
        jdbcTemplate.update(
                "INSERT INTO app.plants (id, company_id, code, name, status, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?)",
                plantId, companyId, "PL-P5", "Planta P5", "ACTIVA", Timestamp.from(now), Timestamp.from(now)
        );

        // 3. Area
        jdbcTemplate.update(
                "INSERT INTO app.areas (id, plant_id, code, name, area_type, status, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                areaId, plantId, "AREA-P5", "Mecanizado P5", "MECANIZADO", "ACTIVA", Timestamp.from(now), Timestamp.from(now)
        );

        // 4. Workstations
        jdbcTemplate.update(
                "INSERT INTO app.workstations (id, area_id, code, name, workstation_type, status, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                workstation1Id, areaId, "WS-P5-01", "Estación CNC 014", "MAQUINA_CNC", "ACTIVA", Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.workstations (id, area_id, code, name, workstation_type, status, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                workstation2Id, areaId, "WS-P5-02", "Estación CNC 015", "MAQUINA_CNC", "ACTIVA", Timestamp.from(now), Timestamp.from(now)
        );

        // 5. Machines
        jdbcTemplate.update(
                "INSERT INTO app.machines (id, company_id, code, name, machine_type, operational_status, active, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                machine1Id, companyId, "M-P5-01", "Torno CNC Haas ST-20 P5", "CNC", "OPERATIVA", true, Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.machines (id, company_id, code, name, machine_type, operational_status, active, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                machine2Id, companyId, "M-P5-02", "Centro Haas VF-2YT P5", "CNC", "OPERATIVA", true, Timestamp.from(now), Timestamp.from(now)
        );

        // 6. Devices
        jdbcTemplate.update(
                "INSERT INTO app.devices (id, company_id, code, name, device_type, status, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                device1Id, companyId, "TAB-P5-01", "Tablet 17 P5", "TABLET", "ACTIVE", Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.devices (id, company_id, code, name, device_type, status, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                device2Id, companyId, "TAB-P5-02", "Tablet 44 Reserva P5", "TABLET", "ACTIVE", Timestamp.from(now), Timestamp.from(now)
        );

        // 7. Workers
        jdbcTemplate.update(
                "INSERT INTO app.workers (id, company_id, employee_code, first_name, last_name, active, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                worker1Id, companyId, "W-P5-01", "Carlos", "Operario", true, Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.workers (id, company_id, employee_code, first_name, last_name, active, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                worker2Id, companyId, "W-P5-02", "Ana", "Operaria", true, Timestamp.from(now), Timestamp.from(now)
        );

        // 8. Users
        jdbcTemplate.update(
                "INSERT INTO app.users (id, company_id, worker_id, username, password_hash, status, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                userId, companyId, worker1Id, "carlos.p5." + userId.toString().substring(0, 8), "hash_p5", "ACTIVE", Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.users (id, company_id, worker_id, username, password_hash, status, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                user2Id, companyId, worker2Id, "ana.p5." + user2Id.toString().substring(0, 8), "hash_p5_2", "ACTIVE", Timestamp.from(now), Timestamp.from(now)
        );

        // 9. Shifts
        jdbcTemplate.update(
                "INSERT INTO app.shifts (id, company_id, code, name, start_time, end_time, active, created_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                shift1Id, companyId, "TURNO-M-P5", "Turno Mañana P5", Time.valueOf(LocalTime.of(6, 0)), Time.valueOf(LocalTime.of(14, 0)), true, Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.shifts (id, company_id, code, name, start_time, end_time, active, created_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                shift2Id, companyId, "TURNO-T-P5", "Turno Tarde P5", Time.valueOf(LocalTime.of(14, 0)), Time.valueOf(LocalTime.of(22, 0)), true, Timestamp.from(now)
        );

        // 10. WorkOrder, HP, Operations
        jdbcTemplate.update(
                "INSERT INTO app.work_orders (id, company_id, plant_id, code, item_id, origin, description, requested_qty, unit_of_measure, received_at, status, created_by, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, ?, ?, 'EXTERNAL', 'OT P5 Execution', 50.000, 'PIECE', ?, 'CONFIRMED', ?, ?, ?, 0)",
                workOrderId, companyId, plantId, "OT-P5-" + workOrderId.toString().substring(0, 8), itemId, Timestamp.from(now), userId, Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.hps (id, work_order_id, code, sequence_in_order, planned_qty, unit_of_measure, priority, status, created_by, created_at, updated_at, version) " +
                        "VALUES (?, ?, 'HP-P5-01', 1, 50.000, 'PIECE', 'NORMAL', 'PLANNED', ?, ?, ?, 0)",
                hpId, workOrderId, userId, Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.operations (id, hp_id, sequence_no, code, operation_type, description, status, created_by, created_at, updated_at, version) " +
                        "VALUES (?, ?, 10, 'OP-10-P5', 'MECANIZADO_CNC', 'Torneado CNC', 'READY', ?, ?, ?, 0)",
                operation1Id, hpId, userId, Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.operations (id, hp_id, sequence_no, code, operation_type, description, status, created_by, created_at, updated_at, version) " +
                        "VALUES (?, ?, 20, 'OP-20-P5', 'MECANIZADO_CNC', 'Fresado CNC', 'PENDING', ?, ?, ?, 0)",
                operation2Id, hpId, userId, Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.operations (id, hp_id, sequence_no, code, operation_type, description, status, created_by, created_at, updated_at, version) " +
                        "VALUES (?, ?, 30, 'OP-30-P5', 'ACABADO', 'Inspección banco', 'PENDING', ?, ?, ?, 0)",
                operation3Id, hpId, userId, Timestamp.from(now), Timestamp.from(now)
        );

        // 11. OperationSchedules
        insertScheduled(schedule1Id, operation1Id, workstation1Id, shift1Id, LocalDate.now(), 1);
        insertScheduled(schedule2Id, operation2Id, workstation2Id, shift1Id, LocalDate.now(), 1);
        insertScheduled(schedule3Id, operation3Id, workstation1Id, shift2Id, LocalDate.now(), 1);
    }

    private int insertScheduled(UUID scheduleId, UUID opId, UUID wsId, UUID shiftId, LocalDate date, int queuePos) {
        Instant now = Instant.now();
        return jdbcTemplate.update(
                "INSERT INTO app.operation_schedules (id, operation_id, workstation_id, shift_id, scheduled_date, queue_position, status, scheduled_by_user_id, scheduled_at, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, ?, ?, ?, 'SCHEDULED', ?, ?, ?, ?, 0)",
                scheduleId, opId, wsId, shiftId, Date.valueOf(date), queuePos, userId, Timestamp.from(now), Timestamp.from(now), Timestamp.from(now)
        );
    }

    private int insertExecution(UUID executionId, UUID opId, UUID schedId, UUID wsId, UUID machId,
                                UUID devId, UUID workId, UUID uId, UUID shId,
                                Instant startedAt, Instant completedAt, BigDecimal processedQty, String status) {
        Instant now = Instant.now();
        return jdbcTemplate.update(
                "INSERT INTO app.operation_executions (id, operation_id, operation_schedule_id, workstation_id, machine_id, device_id, worker_id, user_id, shift_id, started_at, completed_at, processed_qty, status, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 0)",
                executionId, opId, schedId, wsId, machId, devId, workId, uId, shId,
                Timestamp.from(startedAt),
                completedAt != null ? Timestamp.from(completedAt) : null,
                processedQty,
                status,
                Timestamp.from(now),
                Timestamp.from(now)
        );
    }

    // =========================================================================
    // A. Existencia de tabla
    // =========================================================================
    @Test
    @DisplayName("A. Debe verificar que la tabla app.operation_executions existe")
    void verifiesOperationExecutionsTableExists() {
        Integer tableCount = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM information_schema.tables WHERE table_schema = 'app' AND table_name = 'operation_executions'",
                Integer.class
        );
        assertThat(tableCount).isOne();
    }

    // =========================================================================
    // B. Columnas y Nullability
    // =========================================================================
    @Test
    @DisplayName("B. Debe verificar que las columnas y nullability coinciden con la especificación canónica")
    void verifiesColumnsAndNullability() {
        List<Map<String, Object>> columns = jdbcTemplate.queryForList(
                "SELECT column_name, is_nullable, data_type FROM information_schema.columns WHERE table_schema = 'app' AND table_name = 'operation_executions'"
        );

        assertThat(columns).extracting(m -> m.get("column_name")).containsExactlyInAnyOrder(
                "id",
                "operation_id",
                "operation_schedule_id",
                "workstation_id",
                "machine_id",
                "device_id",
                "worker_id",
                "user_id",
                "shift_id",
                "started_at",
                "completed_at",
                "processed_qty",
                "status",
                "created_at",
                "updated_at",
                "version"
        );

        for (Map<String, Object> col : columns) {
            String colName = (String) col.get("column_name");
            String isNullable = (String) col.get("is_nullable");

            if ("machine_id".equals(colName) || "completed_at".equals(colName) || "processed_qty".equals(colName)) {
                assertThat(isNullable).as("Column %s should be nullable", colName).isEqualTo("YES");
            } else {
                assertThat(isNullable).as("Column %s should NOT be nullable", colName).isEqualTo("NO");
            }
        }
    }

    // =========================================================================
    // C - J. Foreign Keys con ON DELETE RESTRICT
    // =========================================================================
    @Test
    @DisplayName("C-J. Debe verificar foreign keys hacia operations, schedules, workstations, machines, devices, workers, users, shifts con RESTRICT")
    void verifiesForeignKeysAndRestrictDeletePolicies() {
        UUID execId = UUID.randomUUID();
        Instant now = Instant.now();

        insertExecution(execId, operation1Id, schedule1Id, workstation1Id, machine1Id,
                device1Id, worker1Id, userId, shift1Id, now, null, null, "IN_PROGRESS");

        // C. FK operation_id RESTRICT
        assertThatThrownBy(() -> jdbcTemplate.update("DELETE FROM app.operations WHERE id = ?", operation1Id))
                .isInstanceOf(DataIntegrityViolationException.class);

        // D. FK operation_schedule_id RESTRICT
        assertThatThrownBy(() -> jdbcTemplate.update("DELETE FROM app.operation_schedules WHERE id = ?", schedule1Id))
                .isInstanceOf(DataIntegrityViolationException.class);

        // E. FK workstation_id RESTRICT
        assertThatThrownBy(() -> jdbcTemplate.update("DELETE FROM app.workstations WHERE id = ?", workstation1Id))
                .isInstanceOf(DataIntegrityViolationException.class);

        // F. FK machine_id RESTRICT
        assertThatThrownBy(() -> jdbcTemplate.update("DELETE FROM app.machines WHERE id = ?", machine1Id))
                .isInstanceOf(DataIntegrityViolationException.class);

        // G. FK device_id RESTRICT
        assertThatThrownBy(() -> jdbcTemplate.update("DELETE FROM app.devices WHERE id = ?", device1Id))
                .isInstanceOf(DataIntegrityViolationException.class);

        // H. FK worker_id RESTRICT
        assertThatThrownBy(() -> jdbcTemplate.update("DELETE FROM app.workers WHERE id = ?", worker1Id))
                .isInstanceOf(DataIntegrityViolationException.class);

        // I. FK user_id RESTRICT
        assertThatThrownBy(() -> jdbcTemplate.update("DELETE FROM app.users WHERE id = ?", userId))
                .isInstanceOf(DataIntegrityViolationException.class);

        // J. FK shift_id RESTRICT
        assertThatThrownBy(() -> jdbcTemplate.update("DELETE FROM app.shifts WHERE id = ?", shift1Id))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    // =========================================================================
    // K - L. Status Check
    // =========================================================================
    @Test
    @DisplayName("K. Status válido: IN_PROGRESS y COMPLETED son aceptados")
    void acceptsValidStatuses() {
        UUID exec1 = UUID.randomUUID();
        UUID exec2 = UUID.randomUUID();
        Instant now = Instant.now();

        int rows1 = insertExecution(exec1, operation1Id, schedule1Id, workstation1Id, machine1Id,
                device1Id, worker1Id, userId, shift1Id, now, null, null, "IN_PROGRESS");
        assertThat(rows1).isOne();

        int rows2 = insertExecution(exec2, operation2Id, schedule2Id, workstation2Id, machine2Id,
                device2Id, worker2Id, user2Id, shift1Id, now.minus(1, ChronoUnit.HOURS), now, new BigDecimal("50.000"), "COMPLETED");
        assertThat(rows2).isOne();
    }

    @Test
    @DisplayName("L. Status inválido: valores fuera de IN_PROGRESS y COMPLETED son rechazados")
    void rejectsInvalidStatus() {
        UUID execId = UUID.randomUUID();
        Instant now = Instant.now();

        assertThatThrownBy(() -> insertExecution(execId, operation1Id, schedule1Id, workstation1Id, machine1Id,
                device1Id, worker1Id, userId, shift1Id, now, null, null, "PAUSED"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("chk_op_exec_status");

        assertThatThrownBy(() -> insertExecution(execId, operation1Id, schedule1Id, workstation1Id, machine1Id,
                device1Id, worker1Id, userId, shift1Id, now, null, null, "CANCELLED"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("chk_op_exec_status");
    }

    // =========================================================================
    // M - O. IN_PROGRESS completion consistency
    // =========================================================================
    @Test
    @DisplayName("M. IN_PROGRESS con completed_at null y processed_qty null es aceptado")
    void inProgressWithNullCompletionFieldsAccepted() {
        UUID execId = UUID.randomUUID();
        Instant now = Instant.now();

        int rows = insertExecution(execId, operation1Id, schedule1Id, workstation1Id, machine1Id,
                device1Id, worker1Id, userId, shift1Id, now, null, null, "IN_PROGRESS");
        assertThat(rows).isOne();
    }

    @Test
    @DisplayName("N. IN_PROGRESS con completed_at no-null debe ser rechazado por chk_op_exec_completion_consistency")
    void inProgressWithNonNullCompletedAtRejected() {
        UUID execId = UUID.randomUUID();
        Instant now = Instant.now();

        assertThatThrownBy(() -> insertExecution(execId, operation1Id, schedule1Id, workstation1Id, machine1Id,
                device1Id, worker1Id, userId, shift1Id, now, now.plus(1, ChronoUnit.HOURS), null, "IN_PROGRESS"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("chk_op_exec_completion_consistency");
    }

    @Test
    @DisplayName("O. IN_PROGRESS con processed_qty no-null debe ser rechazado por chk_op_exec_completion_consistency")
    void inProgressWithNonNullProcessedQtyRejected() {
        UUID execId = UUID.randomUUID();
        Instant now = Instant.now();

        assertThatThrownBy(() -> insertExecution(execId, operation1Id, schedule1Id, workstation1Id, machine1Id,
                device1Id, worker1Id, userId, shift1Id, now, null, new BigDecimal("10.000"), "IN_PROGRESS"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("chk_op_exec_completion_consistency");
    }

    // =========================================================================
    // P - R. COMPLETED completion consistency
    // =========================================================================
    @Test
    @DisplayName("P. COMPLETED sin completed_at debe ser rechazado por chk_op_exec_completion_consistency")
    void completedWithoutCompletedAtRejected() {
        UUID execId = UUID.randomUUID();
        Instant now = Instant.now();

        assertThatThrownBy(() -> insertExecution(execId, operation1Id, schedule1Id, workstation1Id, machine1Id,
                device1Id, worker1Id, userId, shift1Id, now, null, new BigDecimal("50.000"), "COMPLETED"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("chk_op_exec_completion_consistency");
    }

    @Test
    @DisplayName("Q. COMPLETED sin processed_qty debe ser rechazado por chk_op_exec_completion_consistency")
    void completedWithoutProcessedQtyRejected() {
        UUID execId = UUID.randomUUID();
        Instant now = Instant.now();

        assertThatThrownBy(() -> insertExecution(execId, operation1Id, schedule1Id, workstation1Id, machine1Id,
                device1Id, worker1Id, userId, shift1Id, now, now.plus(1, ChronoUnit.HOURS), null, "COMPLETED"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("chk_op_exec_completion_consistency");
    }

    @Test
    @DisplayName("R. COMPLETED con processed_qty <= 0 debe ser rechazado")
    void completedWithNonPositiveProcessedQtyRejected() {
        UUID execId = UUID.randomUUID();
        Instant now = Instant.now();

        assertThatThrownBy(() -> insertExecution(execId, operation1Id, schedule1Id, workstation1Id, machine1Id,
                device1Id, worker1Id, userId, shift1Id, now, now.plus(1, ChronoUnit.HOURS), BigDecimal.ZERO, "COMPLETED"))
                .isInstanceOf(DataIntegrityViolationException.class);

        assertThatThrownBy(() -> insertExecution(execId, operation1Id, schedule1Id, workstation1Id, machine1Id,
                device1Id, worker1Id, userId, shift1Id, now, now.plus(1, ChronoUnit.HOURS), new BigDecimal("-5.000"), "COMPLETED"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    // =========================================================================
    // S. completed_at < started_at
    // =========================================================================
    @Test
    @DisplayName("S. completed_at < started_at debe ser rechazado por chk_op_exec_completed_at_valid")
    void completedAtBeforeStartedAtRejected() {
        UUID execId = UUID.randomUUID();
        Instant now = Instant.now();

        assertThatThrownBy(() -> insertExecution(execId, operation1Id, schedule1Id, workstation1Id, machine1Id,
                device1Id, worker1Id, userId, shift1Id, now, now.minus(10, ChronoUnit.MINUTES), new BigDecimal("50.000"), "COMPLETED"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("chk_op_exec_completed_at_valid");
    }

    // =========================================================================
    // T. UNIQUE total operation_schedule_id
    // =========================================================================
    @Test
    @DisplayName("T. UNIQUE total operation_schedule_id: segunda ejecución para mismo schedule rechazada aun si la primera está COMPLETED")
    void rejectsDuplicateExecutionForSameScheduleEvenIfFirstCompleted() {
        UUID exec1 = UUID.randomUUID();
        UUID exec2 = UUID.randomUUID();
        Instant now = Instant.now();

        insertExecution(exec1, operation1Id, schedule1Id, workstation1Id, machine1Id,
                device1Id, worker1Id, userId, shift1Id, now.minus(2, ChronoUnit.HOURS), now.minus(1, ChronoUnit.HOURS), new BigDecimal("50.000"), "COMPLETED");

        // Intentar crear una segunda ejecución con el mismo schedule1Id
        assertThatThrownBy(() -> insertExecution(exec2, operation1Id, schedule1Id, workstation1Id, machine1Id,
                device2Id, worker2Id, user2Id, shift1Id, now, null, null, "IN_PROGRESS"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("uq_op_exec_schedule_id");
    }

    // =========================================================================
    // U - Y. Exclusión mutua activa (status = 'IN_PROGRESS')
    // =========================================================================
    @Test
    @DisplayName("U. Active duplicate operation rechazado por uq_op_exec_active_op")
    void rejectsActiveDuplicateOperation() {
        UUID exec1 = UUID.randomUUID();
        UUID exec2 = UUID.randomUUID();
        Instant now = Instant.now();

        insertExecution(exec1, operation1Id, schedule1Id, workstation1Id, machine1Id,
                device1Id, worker1Id, userId, shift1Id, now, null, null, "IN_PROGRESS");

        // Misma operation1Id en otro schedule/workstation/device/worker
        assertThatThrownBy(() -> insertExecution(exec2, operation1Id, schedule2Id, workstation2Id, machine2Id,
                device2Id, worker2Id, user2Id, shift1Id, now, null, null, "IN_PROGRESS"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("uq_op_exec_active_op");
    }

    @Test
    @DisplayName("V. Active duplicate workstation rechazado por uq_op_exec_active_workstation")
    void rejectsActiveDuplicateWorkstation() {
        UUID exec1 = UUID.randomUUID();
        UUID exec2 = UUID.randomUUID();
        Instant now = Instant.now();

        insertExecution(exec1, operation1Id, schedule1Id, workstation1Id, machine1Id,
                device1Id, worker1Id, userId, shift1Id, now, null, null, "IN_PROGRESS");

        // Misma workstation1Id
        assertThatThrownBy(() -> insertExecution(exec2, operation2Id, schedule2Id, workstation1Id, machine2Id,
                device2Id, worker2Id, user2Id, shift1Id, now, null, null, "IN_PROGRESS"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("uq_op_exec_active_workstation");
    }

    @Test
    @DisplayName("W. Active duplicate device rechazado por uq_op_exec_active_device")
    void rejectsActiveDuplicateDevice() {
        UUID exec1 = UUID.randomUUID();
        UUID exec2 = UUID.randomUUID();
        Instant now = Instant.now();

        insertExecution(exec1, operation1Id, schedule1Id, workstation1Id, machine1Id,
                device1Id, worker1Id, userId, shift1Id, now, null, null, "IN_PROGRESS");

        // Mismo device1Id
        assertThatThrownBy(() -> insertExecution(exec2, operation2Id, schedule2Id, workstation2Id, machine2Id,
                device1Id, worker2Id, user2Id, shift1Id, now, null, null, "IN_PROGRESS"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("uq_op_exec_active_device");
    }

    @Test
    @DisplayName("X. Active duplicate worker rechazado por uq_op_exec_active_worker")
    void rejectsActiveDuplicateWorker() {
        UUID exec1 = UUID.randomUUID();
        UUID exec2 = UUID.randomUUID();
        Instant now = Instant.now();

        insertExecution(exec1, operation1Id, schedule1Id, workstation1Id, machine1Id,
                device1Id, worker1Id, userId, shift1Id, now, null, null, "IN_PROGRESS");

        // Mismo worker1Id
        assertThatThrownBy(() -> insertExecution(exec2, operation2Id, schedule2Id, workstation2Id, machine2Id,
                device2Id, worker1Id, user2Id, shift1Id, now, null, null, "IN_PROGRESS"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("uq_op_exec_active_worker");
    }

    @Test
    @DisplayName("Y. Active duplicate machine rechazado por uq_op_exec_active_machine")
    void rejectsActiveDuplicateMachine() {
        UUID exec1 = UUID.randomUUID();
        UUID exec2 = UUID.randomUUID();
        Instant now = Instant.now();

        insertExecution(exec1, operation1Id, schedule1Id, workstation1Id, machine1Id,
                device1Id, worker1Id, userId, shift1Id, now, null, null, "IN_PROGRESS");

        // Misma machine1Id
        assertThatThrownBy(() -> insertExecution(exec2, operation2Id, schedule2Id, workstation2Id, machine1Id,
                device2Id, worker2Id, user2Id, shift1Id, now, null, null, "IN_PROGRESS"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("uq_op_exec_active_machine");
    }

    // =========================================================================
    // Z. Múltiples COMPLETED históricas permitidas
    // =========================================================================
    @Test
    @DisplayName("Z. Múltiples COMPLETED históricas con mismo machine/workstation/device/worker permitidas en diferentes schedules")
    void allowsMultipleCompletedExecutionsForSameResources() {
        UUID exec1 = UUID.randomUUID();
        UUID exec2 = UUID.randomUUID();
        Instant now = Instant.now();

        int rows1 = insertExecution(exec1, operation1Id, schedule1Id, workstation1Id, machine1Id,
                device1Id, worker1Id, userId, shift1Id, now.minus(3, ChronoUnit.HOURS), now.minus(2, ChronoUnit.HOURS), new BigDecimal("50.000"), "COMPLETED");
        int rows2 = insertExecution(exec2, operation2Id, schedule2Id, workstation1Id, machine1Id,
                device1Id, worker1Id, userId, shift1Id, now.minus(2, ChronoUnit.HOURS), now.minus(1, ChronoUnit.HOURS), new BigDecimal("50.000"), "COMPLETED");

        assertThat(rows1).isOne();
        assertThat(rows2).isOne();
    }

    // =========================================================================
    // AA - AB. Null machine_id support
    // =========================================================================
    @Test
    @DisplayName("AA. machine_id null es permitido en INSERT de ejecución")
    void allowsNullableMachineId() {
        UUID execId = UUID.randomUUID();
        Instant now = Instant.now();

        int rows = insertExecution(execId, operation1Id, schedule1Id, workstation1Id, null,
                device1Id, worker1Id, userId, shift1Id, now, null, null, "IN_PROGRESS");
        assertThat(rows).isOne();
    }

    @Test
    @DisplayName("AB. Múltiples active rows con machine_id null son permitidas simultáneamente")
    void allowsMultipleActiveExecutionsWithNullMachineId() {
        UUID exec1 = UUID.randomUUID();
        UUID exec2 = UUID.randomUUID();
        Instant now = Instant.now();

        int rows1 = insertExecution(exec1, operation1Id, schedule1Id, workstation1Id, null,
                device1Id, worker1Id, userId, shift1Id, now, null, null, "IN_PROGRESS");

        int rows2 = insertExecution(exec2, operation2Id, schedule2Id, workstation2Id, null,
                device2Id, worker2Id, user2Id, shift1Id, now, null, null, "IN_PROGRESS");

        assertThat(rows1).isOne();
        assertThat(rows2).isOne();
    }

    // =========================================================================
    // AC - AE. OperationSchedule STARTED y salida de cola activa
    // =========================================================================
    @Test
    @DisplayName("AC. operation_schedules acepta status = 'STARTED'")
    void allowsOperationScheduleStatusStarted() {
        int updated = jdbcTemplate.update(
                "UPDATE app.operation_schedules SET status = 'STARTED' WHERE id = ?",
                schedule1Id
        );
        assertThat(updated).isOne();

        String status = jdbcTemplate.queryForObject(
                "SELECT status FROM app.operation_schedules WHERE id = ?",
                String.class,
                schedule1Id
        );
        assertThat(status).isEqualTo("STARTED");
    }

    @Test
    @DisplayName("AD. operation_schedules rechaza status inválido")
    void rejectsInvalidOperationScheduleStatus() {
        assertThatThrownBy(() ->
                jdbcTemplate.update(
                        "UPDATE app.operation_schedules SET status = 'IN_PROGRESS' WHERE id = ?",
                        schedule1Id
                )
        ).isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("chk_operation_schedules_status");

        assertThatThrownBy(() ->
                jdbcTemplate.update(
                        "UPDATE app.operation_schedules SET status = 'COMPLETED' WHERE id = ?",
                        schedule1Id
                )
        ).isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("chk_operation_schedules_status");
    }

    @Test
    @DisplayName("AE. Cola activa V4 (WHERE status = 'SCHEDULED') excluye STARTED y permite nuevo SCHEDULED en misma posición")
    void activeQueueExcludesStartedAllowingQueueReassignment() {
        LocalDate date = LocalDate.now();

        // schedule1Id está en (workstation1Id, date, shift1Id, queue_position = 1) como SCHEDULED
        // Pasar schedule1Id a STARTED
        jdbcTemplate.update("UPDATE app.operation_schedules SET status = 'STARTED' WHERE id = ?", schedule1Id);

        // Ahora insertar otro schedule en la misma workstation1Id, date, shift1Id y queue_position = 1 como SCHEDULED
        // Si el índice parcial uq_operation_schedules_active_queue_pos filtra WHERE status = 'SCHEDULED', esto debe funcionar
        UUID newOpId = UUID.randomUUID();
        jdbcTemplate.update(
                "INSERT INTO app.operations (id, hp_id, sequence_no, code, operation_type, description, status, created_by, created_at, updated_at, version) " +
                        "VALUES (?, ?, 99, 'OP-99-P5', 'MECANIZADO_CNC', 'Operación adicional', 'READY', ?, ?, ?, 0)",
                newOpId, hpId, userId, Timestamp.from(Instant.now()), Timestamp.from(Instant.now())
        );

        UUID newScheduleId = UUID.randomUUID();
        int rows = insertScheduled(newScheduleId, newOpId, workstation1Id, shift1Id, date, 1);
        assertThat(rows).isOne();
    }

    // =========================================================================
    // AF. Auditoría de catálogo de permisos
    // =========================================================================
    @Test
    @DisplayName("AF. Estrategia de permisos: catálogo relacional app.permissions se preserva intacto para gestión idempotente en seeder")
    void auditsPermissionCatalogStrategy() {
        Integer permissionCount = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM information_schema.tables WHERE table_schema = 'app' AND table_name = 'permissions'",
                Integer.class
        );
        assertThat(permissionCount).isOne();
    }
}
