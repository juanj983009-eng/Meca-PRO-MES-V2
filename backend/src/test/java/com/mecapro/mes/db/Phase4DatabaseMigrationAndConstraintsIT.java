package com.mecapro.mes.db;

import com.mecapro.mes.infrastructure.PostgresContainerBase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

import java.sql.Date;
import java.sql.Time;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class Phase4DatabaseMigrationAndConstraintsIT extends PostgresContainerBase {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private UUID companyId;
    private UUID plantId;
    private UUID areaId;
    private UUID workstation1Id;
    private UUID workstation2Id;
    private UUID shift1Id;
    private UUID shift2Id;
    private UUID userId;
    private UUID user2Id;
    private UUID workOrderId;
    private UUID hpId;
    private UUID operation1Id;
    private UUID operation2Id;
    private UUID itemId;

    @BeforeEach
    void setUpTestData() {
        companyId = UUID.randomUUID();
        plantId = UUID.randomUUID();
        areaId = UUID.randomUUID();
        workstation1Id = UUID.randomUUID();
        workstation2Id = UUID.randomUUID();
        shift1Id = UUID.randomUUID();
        shift2Id = UUID.randomUUID();
        userId = UUID.randomUUID();
        user2Id = UUID.randomUUID();
        workOrderId = UUID.randomUUID();
        hpId = UUID.randomUUID();
        operation1Id = UUID.randomUUID();
        operation2Id = UUID.randomUUID();
        itemId = UUID.randomUUID();

        Instant now = Instant.now();

        // 1. Company
        jdbcTemplate.update(
                "INSERT INTO app.companies (id, code, name, active, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?)",
                companyId, "CMP-P4-" + companyId.toString().substring(0, 8), "Empresa P4", true, Timestamp.from(now), Timestamp.from(now)
        );

        // 1.1 Item for Company
        jdbcTemplate.update(
                "INSERT INTO app.items (id, company_id, code, name, item_type, unit_of_measure, lot_tracked, min_stock, active, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, 'Item P4', 'FINISHED_GOOD', 'PIECE', FALSE, 0, TRUE, ?, ?, 0)",
                itemId, companyId, "ITM-P4-" + itemId.toString().substring(0, 8), Timestamp.from(now), Timestamp.from(now)
        );

        // 2. Plant
        jdbcTemplate.update(
                "INSERT INTO app.plants (id, company_id, code, name, status, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?)",
                plantId, companyId, "PL-P4", "Planta P4", "ACTIVA", Timestamp.from(now), Timestamp.from(now)
        );

        // 3. Area
        jdbcTemplate.update(
                "INSERT INTO app.areas (id, plant_id, code, name, area_type, status, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                areaId, plantId, "AREA-P4", "Area Mecanizado P4", "MECANIZADO", "ACTIVA", Timestamp.from(now), Timestamp.from(now)
        );

        // 4. Workstations
        jdbcTemplate.update(
                "INSERT INTO app.workstations (id, area_id, code, name, workstation_type, status, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                workstation1Id, areaId, "WS-P4-01", "Estación CNC 1", "MAQUINA_CNC", "ACTIVA", Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.workstations (id, area_id, code, name, workstation_type, status, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                workstation2Id, areaId, "WS-P4-02", "Estación CNC 2", "MAQUINA_CNC", "ACTIVA", Timestamp.from(now), Timestamp.from(now)
        );

        // 5. Shifts
        jdbcTemplate.update(
                "INSERT INTO app.shifts (id, company_id, code, name, start_time, end_time, active, created_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                shift1Id, companyId, "TURNO-M", "Turno Mañana", Time.valueOf(LocalTime.of(6, 0)), Time.valueOf(LocalTime.of(14, 0)), true, Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.shifts (id, company_id, code, name, start_time, end_time, active, created_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                shift2Id, companyId, "TURNO-T", "Turno Tarde", Time.valueOf(LocalTime.of(14, 0)), Time.valueOf(LocalTime.of(22, 0)), true, Timestamp.from(now)
        );

        // 6. Users
        jdbcTemplate.update(
                "INSERT INTO app.users (id, company_id, username, password_hash, status, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?)",
                userId, companyId, "supervisor.p4." + userId.toString().substring(0, 8), "hash_p4", "ACTIVE", Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.users (id, company_id, username, password_hash, status, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?)",
                user2Id, companyId, "supervisor2.p4." + user2Id.toString().substring(0, 8), "hash_p4_2", "ACTIVE", Timestamp.from(now), Timestamp.from(now)
        );

        // 7. WorkOrder, HP, Operations
        jdbcTemplate.update(
                "INSERT INTO app.work_orders (id, company_id, plant_id, code, item_id, origin, description, requested_qty, unit_of_measure, received_at, status, created_by, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, ?, ?, 'EXTERNAL', 'OT para Planning', 20.000, 'PIECE', ?, 'CONFIRMED', ?, ?, ?, 0)",
                workOrderId, companyId, plantId, "OT-P4-" + workOrderId.toString().substring(0, 8), itemId, Timestamp.from(now), userId, Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.hps (id, work_order_id, code, sequence_in_order, planned_qty, unit_of_measure, priority, status, created_by, created_at, updated_at, version) " +
                        "VALUES (?, ?, 'HP-P4-01', 1, 20.000, 'PIECE', 'NORMAL', 'PLANNED', ?, ?, ?, 0)",
                hpId, workOrderId, userId, Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.operations (id, hp_id, sequence_no, code, operation_type, description, status, created_by, created_at, updated_at, version) " +
                        "VALUES (?, ?, 10, 'OP-10', 'MECANIZADO_CNC', 'Torneado desbaste', 'READY', ?, ?, ?, 0)",
                operation1Id, hpId, userId, Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.operations (id, hp_id, sequence_no, code, operation_type, description, status, created_by, created_at, updated_at, version) " +
                        "VALUES (?, ?, 20, 'OP-20', 'MECANIZADO_CNC', 'Fresado acabado', 'PENDING', ?, ?, ?, 0)",
                operation2Id, hpId, userId, Timestamp.from(now), Timestamp.from(now)
        );
    }

    @Test
    @DisplayName("1. Debe verificar que la tabla operation_schedules existe en el esquema app")
    void verifiesOperationSchedulesTableExists() {
        Integer tableCount = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM information_schema.tables WHERE table_schema = 'app' AND table_name = 'operation_schedules'",
                Integer.class
        );
        assertThat(tableCount).isOne();

        List<String> tables = jdbcTemplate.queryForList(
                "SELECT table_name FROM information_schema.tables WHERE table_schema = 'app' AND table_type = 'BASE TABLE'",
                String.class
        );
        assertThat(tables).contains("operation_schedules");
        assertThat(tables).hasSizeGreaterThanOrEqualTo(25);
    }

    @Test
    @DisplayName("2. Debe verificar que operation_schedules contiene exactamente las columnas aprobadas y sin scope creep")
    void verifiesExpectedColumnsExistAndNoScopeCreep() {
        List<String> columns = jdbcTemplate.queryForList(
                "SELECT column_name FROM information_schema.columns WHERE table_schema = 'app' AND table_name = 'operation_schedules'",
                String.class
        );

        assertThat(columns).containsExactlyInAnyOrder(
                "id",
                "operation_id",
                "workstation_id",
                "shift_id",
                "previous_schedule_id",
                "scheduled_date",
                "queue_position",
                "status",
                "scheduled_by_user_id",
                "scheduled_at",
                "rescheduled_by_user_id",
                "rescheduled_at",
                "reschedule_reason",
                "cancelled_by_user_id",
                "cancelled_at",
                "cancellation_reason",
                "created_at",
                "updated_at",
                "version"
        );
    }

    @Test
    @DisplayName("3. Debe verificar que las foreign keys esperadas existen hacia operations, workstations, shifts, users y autoreferencia")
    void verifiesForeignKeysExist() {
        List<String> foreignKeys = jdbcTemplate.queryForList(
                "SELECT tc.constraint_name " +
                        "FROM information_schema.table_constraints tc " +
                        "WHERE tc.table_schema = 'app' AND tc.table_name = 'operation_schedules' AND tc.constraint_type = 'FOREIGN KEY'",
                String.class
        );

        assertThat(foreignKeys).hasSize(7);
    }

    @Test
    @DisplayName("4. Status: solo permite SCHEDULED, RESCHEDULED, CANCELLED; rechaza otros estados")
    void rejectsInvalidStatus() {
        UUID scheduleId = UUID.randomUUID();
        Instant now = Instant.now();

        assertThatThrownBy(() ->
                jdbcTemplate.update(
                        "INSERT INTO app.operation_schedules (id, operation_id, workstation_id, shift_id, scheduled_date, queue_position, status, scheduled_by_user_id, scheduled_at, created_at, updated_at, version) " +
                                "VALUES (?, ?, ?, ?, ?, 1, 'IN_PROGRESS', ?, ?, ?, ?, 0)",
                        scheduleId, operation1Id, workstation1Id, shift1Id, Date.valueOf(LocalDate.now()), userId, Timestamp.from(now), Timestamp.from(now), Timestamp.from(now)
                )
        ).isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("chk_operation_schedules_status");

        assertThatThrownBy(() ->
                jdbcTemplate.update(
                        "INSERT INTO app.operation_schedules (id, operation_id, workstation_id, shift_id, scheduled_date, queue_position, status, scheduled_by_user_id, scheduled_at, created_at, updated_at, version) " +
                                "VALUES (?, ?, ?, ?, ?, 1, 'PLANNED', ?, ?, ?, ?, 0)",
                        UUID.randomUUID(), operation1Id, workstation1Id, shift1Id, Date.valueOf(LocalDate.now()), userId, Timestamp.from(now), Timestamp.from(now), Timestamp.from(now)
                )
        ).isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("chk_operation_schedules_status");
    }

    @Test
    @DisplayName("5. Queue position: <= 0 debe ser rechazado por chk_operation_schedules_queue_position")
    void rejectsNonPositiveQueuePosition() {
        Instant now = Instant.now();

        assertThatThrownBy(() ->
                jdbcTemplate.update(
                        "INSERT INTO app.operation_schedules (id, operation_id, workstation_id, shift_id, scheduled_date, queue_position, status, scheduled_by_user_id, scheduled_at, created_at, updated_at, version) " +
                                "VALUES (?, ?, ?, ?, ?, 0, 'SCHEDULED', ?, ?, ?, ?, 0)",
                        UUID.randomUUID(), operation1Id, workstation1Id, shift1Id, Date.valueOf(LocalDate.now()), userId, Timestamp.from(now), Timestamp.from(now), Timestamp.from(now)
                )
        ).isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("chk_operation_schedules_queue_position");

        assertThatThrownBy(() ->
                jdbcTemplate.update(
                        "INSERT INTO app.operation_schedules (id, operation_id, workstation_id, shift_id, scheduled_date, queue_position, status, scheduled_by_user_id, scheduled_at, created_at, updated_at, version) " +
                                "VALUES (?, ?, ?, ?, ?, -5, 'SCHEDULED', ?, ?, ?, ?, 0)",
                        UUID.randomUUID(), operation1Id, workstation1Id, shift1Id, Date.valueOf(LocalDate.now()), userId, Timestamp.from(now), Timestamp.from(now), Timestamp.from(now)
                )
        ).isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("chk_operation_schedules_queue_position");
    }

    @Test
    @DisplayName("6. Schedule inicial válido: es aceptado correctamente con status SCHEDULED y previous_schedule_id NULL")
    void acceptsValidInitialSchedule() {
        UUID scheduleId = UUID.randomUUID();
        Instant now = Instant.now();
        LocalDate date = LocalDate.now().plusDays(1);

        int rows = insertScheduled(scheduleId, operation1Id, workstation1Id, shift1Id, date, 1);
        assertThat(rows).isEqualTo(1);

        String status = jdbcTemplate.queryForObject(
                "SELECT status FROM app.operation_schedules WHERE id = ?", String.class, scheduleId);
        assertThat(status).isEqualTo("SCHEDULED");
    }

    @Test
    @DisplayName("7. scheduled_date histórica: la base de datos permite fechas pasadas (sin CHECK CURRENT_DATE)")
    void acceptsHistoricalScheduledDateInDatabase() {
        UUID scheduleId = UUID.randomUUID();
        LocalDate pastDate = LocalDate.of(2020, 1, 15);

        int rows = insertScheduled(scheduleId, operation1Id, workstation1Id, shift1Id, pastDate, 1);
        assertThat(rows).isEqualTo(1);
    }

    @Test
    @DisplayName("8. Unicidad activa de operación: dos schedules SCHEDULED para la misma operación son rechazados por uq_operation_schedules_active_op")
    void rejectsTwoScheduledSchedulesForSameOperation() {
        LocalDate date = LocalDate.now().plusDays(1);
        insertScheduled(UUID.randomUUID(), operation1Id, workstation1Id, shift1Id, date, 1);

        assertThatThrownBy(() ->
                insertScheduled(UUID.randomUUID(), operation1Id, workstation2Id, shift1Id, date, 1)
        ).isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("uq_operation_schedules_active_op");
    }

    @Test
    @DisplayName("9. Historial y schedule activo: schedule histórico (RESCHEDULED) y nuevo schedule activo (SCHEDULED) para la misma operación son permitidos")
    void allowsHistoricalAndActiveScheduleForSameOperation() {
        LocalDate date = LocalDate.now().plusDays(1);
        UUID oldScheduleId = UUID.randomUUID();
        UUID newScheduleId = UUID.randomUUID();
        Instant now = Instant.now();

        // 1. Insertar schedule histórico RESCHEDULED
        jdbcTemplate.update(
                "INSERT INTO app.operation_schedules (id, operation_id, workstation_id, shift_id, scheduled_date, queue_position, status, scheduled_by_user_id, scheduled_at, rescheduled_by_user_id, rescheduled_at, reschedule_reason, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, ?, ?, 1, 'RESCHEDULED', ?, ?, ?, ?, 'Cambio de turno por supervisor', ?, ?, 0)",
                oldScheduleId, operation1Id, workstation1Id, shift1Id, Date.valueOf(date), userId, Timestamp.from(now), user2Id, Timestamp.from(now), Timestamp.from(now), Timestamp.from(now)
        );

        // 2. Insertar nuevo schedule activo SCHEDULED referenciando al anterior
        int rows = jdbcTemplate.update(
                "INSERT INTO app.operation_schedules (id, operation_id, workstation_id, shift_id, previous_schedule_id, scheduled_date, queue_position, status, scheduled_by_user_id, scheduled_at, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, ?, ?, ?, 1, 'SCHEDULED', ?, ?, ?, ?, 0)",
                newScheduleId, operation1Id, workstation1Id, shift2Id, oldScheduleId, Date.valueOf(date), user2Id, Timestamp.from(now), Timestamp.from(now), Timestamp.from(now)
        );

        assertThat(rows).isEqualTo(1);
    }

    @Test
    @DisplayName("10. Unicidad de posición en cola: dos posiciones activas iguales en misma workstation/date/shift son rechazadas")
    void rejectsTwoActiveSchedulesAtSameQueuePositionInSameWorkstationDateShift() {
        LocalDate date = LocalDate.now().plusDays(1);
        insertScheduled(UUID.randomUUID(), operation1Id, workstation1Id, shift1Id, date, 1);

        assertThatThrownBy(() ->
                insertScheduled(UUID.randomUUID(), operation2Id, workstation1Id, shift1Id, date, 1)
        ).isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("uq_operation_schedules_active_queue_pos");
    }

    @Test
    @DisplayName("11. Misma queue_position en otra workstation: permitida")
    void allowsSameQueuePositionInDifferentWorkstation() {
        LocalDate date = LocalDate.now().plusDays(1);
        insertScheduled(UUID.randomUUID(), operation1Id, workstation1Id, shift1Id, date, 1);

        int rows = insertScheduled(UUID.randomUUID(), operation2Id, workstation2Id, shift1Id, date, 1);
        assertThat(rows).isEqualTo(1);
    }

    @Test
    @DisplayName("12. Misma queue_position en otra fecha: permitida")
    void allowsSameQueuePositionInDifferentDate() {
        LocalDate date1 = LocalDate.now().plusDays(1);
        LocalDate date2 = LocalDate.now().plusDays(2);
        insertScheduled(UUID.randomUUID(), operation1Id, workstation1Id, shift1Id, date1, 1);

        int rows = insertScheduled(UUID.randomUUID(), operation2Id, workstation1Id, shift1Id, date2, 1);
        assertThat(rows).isEqualTo(1);
    }

    @Test
    @DisplayName("13. Misma queue_position en otro shift: permitida")
    void allowsSameQueuePositionInDifferentShift() {
        LocalDate date = LocalDate.now().plusDays(1);
        insertScheduled(UUID.randomUUID(), operation1Id, workstation1Id, shift1Id, date, 1);

        int rows = insertScheduled(UUID.randomUUID(), operation2Id, workstation1Id, shift2Id, date, 1);
        assertThat(rows).isEqualTo(1);
    }

    @Test
    @DisplayName("14. Histórico RESCHEDULED y CANCELLED no participan en índice único de cola")
    void historicalSchedulesDoNotParticipateInQueueUniqueness() {
        LocalDate date = LocalDate.now().plusDays(1);
        Instant now = Instant.now();

        // RESCHEDULED en pos 1
        jdbcTemplate.update(
                "INSERT INTO app.operation_schedules (id, operation_id, workstation_id, shift_id, scheduled_date, queue_position, status, scheduled_by_user_id, scheduled_at, rescheduled_by_user_id, rescheduled_at, reschedule_reason, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, ?, ?, 1, 'RESCHEDULED', ?, ?, ?, ?, 'Motivo 1', ?, ?, 0)",
                UUID.randomUUID(), operation1Id, workstation1Id, shift1Id, Date.valueOf(date), userId, Timestamp.from(now), user2Id, Timestamp.from(now), Timestamp.from(now), Timestamp.from(now)
        );

        // CANCELLED en pos 1
        jdbcTemplate.update(
                "INSERT INTO app.operation_schedules (id, operation_id, workstation_id, shift_id, scheduled_date, queue_position, status, scheduled_by_user_id, scheduled_at, cancelled_by_user_id, cancelled_at, cancellation_reason, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, ?, ?, 1, 'CANCELLED', ?, ?, ?, ?, 'Motivo cancelación', ?, ?, 0)",
                UUID.randomUUID(), operation2Id, workstation1Id, shift1Id, Date.valueOf(date), userId, Timestamp.from(now), user2Id, Timestamp.from(now), Timestamp.from(now), Timestamp.from(now)
        );

        // SCHEDULED en pos 1 (activo)
        int rows = insertScheduled(UUID.randomUUID(), operation1Id, workstation1Id, shift1Id, date, 1);
        assertThat(rows).isEqualTo(1);
    }

    @Test
    @DisplayName("15. previous_schedule_id: autorreferencia a sí mismo es rechazada por chk_operation_schedules_no_self_ref")
    void rejectsSelfReferenceInPreviousScheduleId() {
        UUID scheduleId = UUID.randomUUID();
        LocalDate date = LocalDate.now().plusDays(1);
        Instant now = Instant.now();

        assertThatThrownBy(() ->
                jdbcTemplate.update(
                        "INSERT INTO app.operation_schedules (id, operation_id, workstation_id, shift_id, previous_schedule_id, scheduled_date, queue_position, status, scheduled_by_user_id, scheduled_at, created_at, updated_at, version) " +
                                "VALUES (?, ?, ?, ?, ?, ?, 1, 'SCHEDULED', ?, ?, ?, ?, 0)",
                        scheduleId, operation1Id, workstation1Id, shift1Id, scheduleId, Date.valueOf(date), userId, Timestamp.from(now), Timestamp.from(now), Timestamp.from(now)
                )
        ).isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("chk_operation_schedules_no_self_ref");
    }

    @Test
    @DisplayName("16. Linealidad histórica: dos sucesores con el mismo previous_schedule_id son rechazados por uq_operation_schedules_previous_schedule")
    void rejectsTwoSuccessorsWithSamePreviousScheduleId() {
        LocalDate date = LocalDate.now().plusDays(1);
        Instant now = Instant.now();
        UUID oldScheduleId = UUID.randomUUID();

        // 1. Schedule histórico
        jdbcTemplate.update(
                "INSERT INTO app.operation_schedules (id, operation_id, workstation_id, shift_id, scheduled_date, queue_position, status, scheduled_by_user_id, scheduled_at, rescheduled_by_user_id, rescheduled_at, reschedule_reason, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, ?, ?, 1, 'RESCHEDULED', ?, ?, ?, ?, 'Reprogramación A', ?, ?, 0)",
                oldScheduleId, operation1Id, workstation1Id, shift1Id, Date.valueOf(date), userId, Timestamp.from(now), user2Id, Timestamp.from(now), Timestamp.from(now), Timestamp.from(now)
        );

        // 2. Primer sucesor
        jdbcTemplate.update(
                "INSERT INTO app.operation_schedules (id, operation_id, workstation_id, shift_id, previous_schedule_id, scheduled_date, queue_position, status, scheduled_by_user_id, scheduled_at, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, ?, ?, ?, 1, 'SCHEDULED', ?, ?, ?, ?, 0)",
                UUID.randomUUID(), operation1Id, workstation1Id, shift2Id, oldScheduleId, Date.valueOf(date), user2Id, Timestamp.from(now), Timestamp.from(now), Timestamp.from(now)
        );

        // 3. Segundo sucesor intentando apuntar al mismo anterior -> debe violar unicidad
        assertThatThrownBy(() ->
                jdbcTemplate.update(
                        "INSERT INTO app.operation_schedules (id, operation_id, workstation_id, shift_id, previous_schedule_id, scheduled_date, queue_position, status, scheduled_by_user_id, scheduled_at, created_at, updated_at, version) " +
                                "VALUES (?, ?, ?, ?, ?, ?, 1, 'SCHEDULED', ?, ?, ?, ?, 0)",
                        UUID.randomUUID(), operation2Id, workstation2Id, shift1Id, oldScheduleId, Date.valueOf(date), user2Id, Timestamp.from(now), Timestamp.from(now), Timestamp.from(now)
                )
        ).isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("uq_operation_schedules_previous_schedule");
    }

    @Test
    @DisplayName("17. previous_schedule_id inexistente: rechazado por foreign key")
    void rejectsNonExistentPreviousScheduleId() {
        LocalDate date = LocalDate.now().plusDays(1);
        Instant now = Instant.now();
        UUID nonExistentId = UUID.randomUUID();

        assertThatThrownBy(() ->
                jdbcTemplate.update(
                        "INSERT INTO app.operation_schedules (id, operation_id, workstation_id, shift_id, previous_schedule_id, scheduled_date, queue_position, status, scheduled_by_user_id, scheduled_at, created_at, updated_at, version) " +
                                "VALUES (?, ?, ?, ?, ?, ?, 1, 'SCHEDULED', ?, ?, ?, ?, 0)",
                        UUID.randomUUID(), operation1Id, workstation1Id, shift1Id, nonExistentId, Date.valueOf(date), userId, Timestamp.from(now), Timestamp.from(now), Timestamp.from(now)
                )
        ).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("18. Coherencia de auditoría: motivos y campos de auditoría incompletos o en blanco son rechazados")
    void rejectsInconsistentAuditFields() {
        LocalDate date = LocalDate.now().plusDays(1);
        Instant now = Instant.now();

        // RESCHEDULED con motivo vacío/espacios
        assertThatThrownBy(() ->
                jdbcTemplate.update(
                        "INSERT INTO app.operation_schedules (id, operation_id, workstation_id, shift_id, scheduled_date, queue_position, status, scheduled_by_user_id, scheduled_at, rescheduled_by_user_id, rescheduled_at, reschedule_reason, created_at, updated_at, version) " +
                                "VALUES (?, ?, ?, ?, ?, 1, 'RESCHEDULED', ?, ?, ?, ?, '   ', ?, ?, 0)",
                        UUID.randomUUID(), operation1Id, workstation1Id, shift1Id, Date.valueOf(date), userId, Timestamp.from(now), user2Id, Timestamp.from(now), Timestamp.from(now), Timestamp.from(now)
                )
        ).isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("chk_operation_schedules_audit_consistency");

        // RESCHEDULED sin rescheduled_by_user_id
        assertThatThrownBy(() ->
                jdbcTemplate.update(
                        "INSERT INTO app.operation_schedules (id, operation_id, workstation_id, shift_id, scheduled_date, queue_position, status, scheduled_by_user_id, scheduled_at, rescheduled_at, reschedule_reason, created_at, updated_at, version) " +
                                "VALUES (?, ?, ?, ?, ?, 1, 'RESCHEDULED', ?, ?, ?, 'Motivo válido', ?, ?, 0)",
                        UUID.randomUUID(), operation1Id, workstation1Id, shift1Id, Date.valueOf(date), userId, Timestamp.from(now), Timestamp.from(now), Timestamp.from(now), Timestamp.from(now)
                )
        ).isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("chk_operation_schedules_audit_consistency");

        // CANCELLED con motivo vacío
        assertThatThrownBy(() ->
                jdbcTemplate.update(
                        "INSERT INTO app.operation_schedules (id, operation_id, workstation_id, shift_id, scheduled_date, queue_position, status, scheduled_by_user_id, scheduled_at, cancelled_by_user_id, cancelled_at, cancellation_reason, created_at, updated_at, version) " +
                                "VALUES (?, ?, ?, ?, ?, 1, 'CANCELLED', ?, ?, ?, ?, '', ?, ?, 0)",
                        UUID.randomUUID(), operation1Id, workstation1Id, shift1Id, Date.valueOf(date), userId, Timestamp.from(now), user2Id, Timestamp.from(now), Timestamp.from(now), Timestamp.from(now)
                )
        ).isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("chk_operation_schedules_audit_consistency");

        // Estado híbrido incoherente: RESCHEDULED con datos de cancelación
        assertThatThrownBy(() ->
                jdbcTemplate.update(
                        "INSERT INTO app.operation_schedules (id, operation_id, workstation_id, shift_id, scheduled_date, queue_position, status, scheduled_by_user_id, scheduled_at, rescheduled_by_user_id, rescheduled_at, reschedule_reason, cancelled_by_user_id, cancelled_at, cancellation_reason, created_at, updated_at, version) " +
                                "VALUES (?, ?, ?, ?, ?, 1, 'RESCHEDULED', ?, ?, ?, ?, 'Motivo', ?, ?, 'Cancel reason', ?, ?, 0)",
                        UUID.randomUUID(), operation1Id, workstation1Id, shift1Id, Date.valueOf(date), userId, Timestamp.from(now), user2Id, Timestamp.from(now), user2Id, Timestamp.from(now), Timestamp.from(now), Timestamp.from(now)
                )
        ).isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("chk_operation_schedules_audit_consistency");
    }

    @Test
    @DisplayName("19. SCHEDULED con campos de cierre/reprogramación: rechazado por chk_operation_schedules_audit_consistency")
    void rejectsScheduledWithClosingFields() {
        LocalDate date = LocalDate.now().plusDays(1);
        Instant now = Instant.now();

        // SCHEDULED con rescheduled_by_user_id presente
        assertThatThrownBy(() ->
                jdbcTemplate.update(
                        "INSERT INTO app.operation_schedules (id, operation_id, workstation_id, shift_id, scheduled_date, queue_position, status, scheduled_by_user_id, scheduled_at, rescheduled_by_user_id, created_at, updated_at, version) " +
                                "VALUES (?, ?, ?, ?, ?, 1, 'SCHEDULED', ?, ?, ?, ?, ?, 0)",
                        UUID.randomUUID(), operation1Id, workstation1Id, shift1Id, Date.valueOf(date), userId, Timestamp.from(now), user2Id, Timestamp.from(now), Timestamp.from(now)
                )
        ).isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("chk_operation_schedules_audit_consistency");

        // SCHEDULED con cancellation_reason presente
        assertThatThrownBy(() ->
                jdbcTemplate.update(
                        "INSERT INTO app.operation_schedules (id, operation_id, workstation_id, shift_id, scheduled_date, queue_position, status, scheduled_by_user_id, scheduled_at, cancellation_reason, created_at, updated_at, version) " +
                                "VALUES (?, ?, ?, ?, ?, 1, 'SCHEDULED', ?, ?, 'Motivo indebido', ?, ?, 0)",
                        UUID.randomUUID(), operation1Id, workstation1Id, shift1Id, Date.valueOf(date), userId, Timestamp.from(now), Timestamp.from(now), Timestamp.from(now)
                )
        ).isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("chk_operation_schedules_audit_consistency");
    }

    @Test
    @DisplayName("20. RESCHEDULED válido: es aceptado con auditoría de creación y reprogramación completa")
    void acceptsValidRescheduledSchedule() {
        LocalDate date = LocalDate.now().plusDays(1);
        Instant now = Instant.now();
        UUID id = UUID.randomUUID();

        int rows = jdbcTemplate.update(
                "INSERT INTO app.operation_schedules (id, operation_id, workstation_id, shift_id, scheduled_date, queue_position, status, scheduled_by_user_id, scheduled_at, rescheduled_by_user_id, rescheduled_at, reschedule_reason, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, ?, ?, 1, 'RESCHEDULED', ?, ?, ?, ?, 'Ajuste de carga operativa', ?, ?, 0)",
                id, operation1Id, workstation1Id, shift1Id, Date.valueOf(date), userId, Timestamp.from(now), user2Id, Timestamp.from(now), Timestamp.from(now), Timestamp.from(now)
        );

        assertThat(rows).isEqualTo(1);
    }

    @Test
    @DisplayName("21. CANCELLED válido: es aceptado con auditoría de creación y cancelación completa")
    void acceptsValidCancelledSchedule() {
        LocalDate date = LocalDate.now().plusDays(1);
        Instant now = Instant.now();
        UUID id = UUID.randomUUID();

        int rows = jdbcTemplate.update(
                "INSERT INTO app.operation_schedules (id, operation_id, workstation_id, shift_id, scheduled_date, queue_position, status, scheduled_by_user_id, scheduled_at, cancelled_by_user_id, cancelled_at, cancellation_reason, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, ?, ?, 1, 'CANCELLED', ?, ?, ?, ?, 'Cancelación por prioridad comercial', ?, ?, 0)",
                id, operation1Id, workstation1Id, shift1Id, Date.valueOf(date), userId, Timestamp.from(now), user2Id, Timestamp.from(now), Timestamp.from(now), Timestamp.from(now)
        );

        assertThat(rows).isEqualTo(1);
    }

    @Test
    @DisplayName("22. Delete policies: Entidades referenciadas (Operation, Workstation, Shift, User) no pueden ser eliminadas (ON DELETE RESTRICT)")
    void rejectsDeletingReferencedEntitiesDueToRestrict() {
        UUID scheduleId = UUID.randomUUID();
        LocalDate date = LocalDate.now().plusDays(1);
        insertScheduled(scheduleId, operation1Id, workstation1Id, shift1Id, date, 1);

        // 1. Borrar Operation -> debe fallar por RESTRICT
        assertThatThrownBy(() ->
                jdbcTemplate.update("DELETE FROM app.operations WHERE id = ?", operation1Id)
        ).isInstanceOf(DataIntegrityViolationException.class);

        // 2. Borrar Workstation -> debe fallar por RESTRICT
        assertThatThrownBy(() ->
                jdbcTemplate.update("DELETE FROM app.workstations WHERE id = ?", workstation1Id)
        ).isInstanceOf(DataIntegrityViolationException.class);

        // 3. Borrar Shift -> debe fallar por RESTRICT
        assertThatThrownBy(() ->
                jdbcTemplate.update("DELETE FROM app.shifts WHERE id = ?", shift1Id)
        ).isInstanceOf(DataIntegrityViolationException.class);

        // 4. Borrar User -> debe fallar por RESTRICT
        assertThatThrownBy(() ->
                jdbcTemplate.update("DELETE FROM app.users WHERE id = ?", userId)
        ).isInstanceOf(DataIntegrityViolationException.class);
    }

    // --- Métodos de Ayuda ---

    private int insertScheduled(UUID id, UUID opId, UUID wsId, UUID shiftId, LocalDate date, int queuePos) {
        Instant now = Instant.now();
        return jdbcTemplate.update(
                "INSERT INTO app.operation_schedules (id, operation_id, workstation_id, shift_id, scheduled_date, queue_position, status, scheduled_by_user_id, scheduled_at, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, ?, ?, ?, 'SCHEDULED', ?, ?, ?, ?, 0)",
                id, opId, wsId, shiftId, Date.valueOf(date), queuePos, userId, Timestamp.from(now), Timestamp.from(now), Timestamp.from(now)
        );
    }
}
