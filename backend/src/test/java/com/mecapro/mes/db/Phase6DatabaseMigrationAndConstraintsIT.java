package com.mecapro.mes.db;

import com.mecapro.mes.infrastructure.PostgresContainerBase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class Phase6DatabaseMigrationAndConstraintsIT extends PostgresContainerBase {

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
    private UUID user2Id;
    private UUID shiftId;
    private UUID workOrderId;
    private UUID hpId;
    private UUID operationId;
    private UUID scheduleId;
    private UUID executionId;
    private UUID execution2Id;
    private UUID itemId;

    @BeforeEach
    void setUpTestData() {
        companyId = UUID.randomUUID();
        plantId = UUID.randomUUID();
        areaId = UUID.randomUUID();
        workstationId = UUID.randomUUID();
        machineId = UUID.randomUUID();
        deviceId = UUID.randomUUID();
        workerId = UUID.randomUUID();
        userId = UUID.randomUUID();
        user2Id = UUID.randomUUID();
        shiftId = UUID.randomUUID();
        workOrderId = UUID.randomUUID();
        hpId = UUID.randomUUID();
        operationId = UUID.randomUUID();
        scheduleId = UUID.randomUUID();
        executionId = UUID.randomUUID();
        execution2Id = UUID.randomUUID();
        itemId = UUID.randomUUID();

        Instant now = Instant.now();

        // 1. Master Data hierarchy up to OperationExecution
        jdbcTemplate.update(
                "INSERT INTO app.companies (id, code, name, active, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?)",
                companyId, "COMP-P6-" + companyId.toString().substring(0, 8), "Empresa P6", true, Timestamp.from(now), Timestamp.from(now)
        );

        // 1.1 Item for Company
        jdbcTemplate.update(
                "INSERT INTO app.items (id, company_id, code, name, item_type, unit_of_measure, lot_tracked, min_stock, active, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, 'Item P6', 'FINISHED_GOOD', 'UND', FALSE, 0, TRUE, ?, ?, 0)",
                itemId, companyId, "ITM-P6-" + itemId.toString().substring(0, 8), Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.plants (id, company_id, code, name, status, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?)",
                plantId, companyId, "PL-P6", "Planta P6", "ACTIVA", Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.areas (id, plant_id, code, name, area_type, status, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                areaId, plantId, "AREA-P6", "Mecanizado P6", "MECANIZADO", "ACTIVA", Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.workstations (id, area_id, code, name, workstation_type, status, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                workstationId, areaId, "WS-P6", "Puesto CNC P6", "MAQUINA_CNC", "ACTIVA", Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.machines (id, company_id, code, name, machine_type, operational_status, active, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                machineId, companyId, "MAC-P6", "Torno CNC P6", "TORNO_CNC", "EN_PRODUCCION", true, Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.devices (id, company_id, code, name, device_type, status, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                deviceId, companyId, "DEV-P6", "Tablet P6", "TABLET", "ACTIVE", Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.workers (id, company_id, employee_code, first_name, last_name, active, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                workerId, companyId, "W-P6", "Carlos", "Meca", true, Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.users (id, company_id, worker_id, username, password_hash, status, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                userId, companyId, workerId, "user.p6." + userId.toString().substring(0, 8), "hashed_pwd", "ACTIVE", Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.users (id, company_id, username, password_hash, status, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?)",
                user2Id, companyId, "user2.p6." + user2Id.toString().substring(0, 8), "hashed_pwd", "ACTIVE", Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.shifts (id, company_id, code, name, start_time, end_time, active, created_at) VALUES (?, ?, ?, ?, '07:00:00', '15:30:00', true, ?)",
                shiftId, companyId, "TURNO-P6", "Turno P6", Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.work_orders (id, company_id, plant_id, code, item_id, origin, description, requested_qty, unit_of_measure, received_at, status, created_by, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, ?, ?, 'INTERNAL', 'OT P6', 10, 'UND', ?, 'CONFIRMED', ?, ?, ?, 0)",
                workOrderId, companyId, plantId, "OT-P6-" + workOrderId.toString().substring(0, 8), itemId, Timestamp.from(now), userId, Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.hps (id, work_order_id, code, sequence_in_order, planned_qty, unit_of_measure, priority, status, created_by, created_at, updated_at, version) " +
                        "VALUES (?, ?, 'HP-P6', 1, 10, 'UND', 'NORMAL', 'PLANNED', ?, ?, ?, 0)",
                hpId, workOrderId, userId, Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.operations (id, hp_id, sequence_no, code, operation_type, description, status, created_by, created_at, updated_at, version) " +
                        "VALUES (?, ?, 10, 'OP-10', 'TORNEADO_CNC', 'Torneado P6', 'IN_PROGRESS', ?, ?, ?, 0)",
                operationId, hpId, userId, Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.operation_schedules (id, operation_id, workstation_id, shift_id, scheduled_date, queue_position, status, scheduled_by_user_id, scheduled_at, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, ?, CURRENT_DATE, 1, 'STARTED', ?, ?, ?, ?, 0)",
                scheduleId, operationId, workstationId, shiftId, userId, Timestamp.from(now), Timestamp.from(now), Timestamp.from(now)
        );

        // Standard execution with machine
        jdbcTemplate.update(
                "INSERT INTO app.operation_executions (id, operation_id, operation_schedule_id, workstation_id, machine_id, device_id, worker_id, user_id, shift_id, started_at, status, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'IN_PROGRESS', ?, ?, 0)",
                executionId, operationId, scheduleId, workstationId, machineId, deviceId, workerId, userId, shiftId, Timestamp.from(now), Timestamp.from(now), Timestamp.from(now)
        );
    }

    @Test
    @DisplayName("Debe verificar que las tablas app.downtime_reasons y app.downtime_events existen y tienen las columnas correctas")
    void verifiesPhase6TablesAndColumnsExistInAppSchema() {
        List<String> tables = jdbcTemplate.queryForList(
                "SELECT table_name FROM information_schema.tables WHERE table_schema = 'app' AND table_type = 'BASE TABLE' ORDER BY table_name",
                String.class
        );

        assertThat(tables).contains("downtime_reasons", "downtime_events");

        List<String> eventColumns = jdbcTemplate.queryForList(
                "SELECT column_name FROM information_schema.columns WHERE table_schema = 'app' AND table_name = 'downtime_events'",
                String.class
        );
        assertThat(eventColumns).contains("reason_id");
        assertThat(eventColumns).doesNotContain("downtime_reason_id");

        Map<String, Object> noteCol = jdbcTemplate.queryForMap(
                "SELECT data_type, character_maximum_length FROM information_schema.columns WHERE table_schema = 'app' AND table_name = 'downtime_events' AND column_name = 'note'"
        );
        assertThat(noteCol.get("data_type")).isEqualTo("character varying");
        assertThat(noteCol.get("character_maximum_length")).isEqualTo(500);
    }

    @Test
    @DisplayName("Debe verificar que los 10 motivos canónicos de parada existen sembrados por Flyway V6 con atributos exactos")
    void verifies10CanonicalDowntimeReasonsSeededByFlyway() {
        List<Map<String, Object>> reasons = jdbcTemplate.queryForList(
                "SELECT code, name, category, planned, active FROM app.downtime_reasons ORDER BY code"
        );

        assertThat(reasons).hasSize(10);

        Map<String, Object[]> expected = Map.of(
                "CAMBIO_HERRAMIENTA_PROGRAMADO", new Object[]{"Cambio de Herramienta Programado", "OPERACIONAL", true, true},
                "DESCANSO_REFRIGERIO", new Object[]{"Descanso / Refrigerio Programado", "OPERACIONAL", true, true},
                "SETUP_CAMBIO_MODELO", new Object[]{"Setup / Cambio de Referencia Programado", "OPERACIONAL", true, true},
                "DESGASTE_ROTURA_HERRAMIENTA", new Object[]{"Desgaste o Rotura Imprevista de Herramienta", "TECNICA", false, true},
                "FALLA_MAQUINA", new Object[]{"Falla Mecánica / Eléctrica de Máquina", "TECNICA", false, true},
                "FALTA_MATERIAL", new Object[]{"Falta de Materia Prima o Insumos", "LOGISTICA", false, true},
                "ESPERA_CALIDAD", new Object[]{"Espera de Aprobación o Liberación de Calidad", "CALIDAD", false, true},
                "ESPERA_MANTENIMIENTO", new Object[]{"Espera de Personal de Mantenimiento", "TECNICA", false, true},
                "AJUSTE_PROCESO_NO_PROGRAMADO", new Object[]{"Ajuste de Proceso No Programado", "OPERACIONAL", false, true},
                "OTRO_NO_PROGRAMADO", new Object[]{"Otra Causa No Programada", "OPERACIONAL", false, true}
        );

        for (Map.Entry<String, Object[]> entry : expected.entrySet()) {
            Map<String, Object> found = reasons.stream()
                    .filter(r -> entry.getKey().equals(r.get("code")))
                    .findFirst()
                    .orElseThrow(() -> new AssertionError("Motivo faltante: " + entry.getKey()));
            assertThat(found.get("name")).isEqualTo(entry.getValue()[0]);
            assertThat(found.get("category")).isEqualTo(entry.getValue()[1]);
            assertThat(found.get("planned")).isEqualTo(entry.getValue()[2]);
            assertThat(found.get("active")).isEqualTo(entry.getValue()[3]);
        }
    }

    @Test
    @DisplayName("Debe verificar que los 3 permisos canónicos de Downtime existen sembrados en app.permissions")
    void verifiesPhase6PermissionsSeededByFlyway() {
        List<Map<String, Object>> perms = jdbcTemplate.queryForList(
                "SELECT code, name, module FROM app.permissions WHERE module = 'DOWNTIME' ORDER BY code"
        );

        assertThat(perms).hasSize(3);
        assertThat(perms).extracting(p -> p.get("code")).containsExactlyInAnyOrder(
                "PARADA_VER", "PARADA_INICIAR", "PARADA_FINALIZAR"
        );
    }

    @Test
    @DisplayName("Note VARCHAR(500): permite exactamente 500 caracteres")
    void allowsNoteUpTo500Characters() {
        UUID eventId = UUID.randomUUID();
        UUID reasonId = UUID.fromString("b2c5e931-ab6f-3ee2-96a6-a4688d693633");
        String note500 = "A".repeat(500);
        Instant now = Instant.now();

        jdbcTemplate.update(
                "INSERT INTO app.downtime_events (id, operation_execution_id, reason_id, started_at, ended_at, duration_seconds, note, started_by_user_id, ended_by_user_id, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, ?, NULL, NULL, ?, ?, NULL, ?, ?, 0)",
                eventId, executionId, reasonId, Timestamp.from(now), note500, userId, Timestamp.from(now), Timestamp.from(now)
        );

        String savedNote = jdbcTemplate.queryForObject(
                "SELECT note FROM app.downtime_events WHERE id = ?", String.class, eventId
        );
        assertThat(savedNote).hasSize(500);
    }

    @Test
    @DisplayName("Note VARCHAR(500): rechaza más de 500 caracteres a nivel de PostgreSQL")
    void rejectsNoteLongerThan500Characters() {
        UUID eventId = UUID.randomUUID();
        UUID reasonId = UUID.fromString("b2c5e931-ab6f-3ee2-96a6-a4688d693633");
        String note501 = "A".repeat(501);
        Instant now = Instant.now();

        assertThatThrownBy(() ->
                jdbcTemplate.update(
                        "INSERT INTO app.downtime_events (id, operation_execution_id, reason_id, started_at, ended_at, duration_seconds, note, started_by_user_id, ended_by_user_id, created_at, updated_at, version) " +
                                "VALUES (?, ?, ?, ?, NULL, NULL, ?, ?, NULL, ?, ?, 0)",
                        eventId, executionId, reasonId, Timestamp.from(now), note501, userId, Timestamp.from(now), Timestamp.from(now)
                )
        ).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("FK Constraints: rechaza claves foráneas inválidas en downtime_events")
    void rejectsInvalidForeignKeys() {
        UUID eventId = UUID.randomUUID();
        UUID validReasonId = UUID.fromString("b2c5e931-ab6f-3ee2-96a6-a4688d693633");
        UUID nonExistentId = UUID.randomUUID();
        Instant now = Instant.now();

        // 1. execution_id inexistente
        assertThatThrownBy(() ->
                jdbcTemplate.update(
                        "INSERT INTO app.downtime_events (id, operation_execution_id, reason_id, started_at, ended_at, duration_seconds, note, started_by_user_id, ended_by_user_id, created_at, updated_at, version) " +
                                "VALUES (?, ?, ?, ?, NULL, NULL, 'Nota', ?, NULL, ?, ?, 0)",
                        eventId, nonExistentId, validReasonId, Timestamp.from(now), userId, Timestamp.from(now), Timestamp.from(now)
                )
        ).isInstanceOf(DataIntegrityViolationException.class);

        // 2. reason_id inexistente
        assertThatThrownBy(() ->
                jdbcTemplate.update(
                        "INSERT INTO app.downtime_events (id, operation_execution_id, reason_id, started_at, ended_at, duration_seconds, note, started_by_user_id, ended_by_user_id, created_at, updated_at, version) " +
                                "VALUES (?, ?, ?, ?, NULL, NULL, 'Nota', ?, NULL, ?, ?, 0)",
                        eventId, executionId, nonExistentId, Timestamp.from(now), userId, Timestamp.from(now), Timestamp.from(now)
                )
        ).isInstanceOf(DataIntegrityViolationException.class);

        // 3. started_by_user_id inexistente
        assertThatThrownBy(() ->
                jdbcTemplate.update(
                        "INSERT INTO app.downtime_events (id, operation_execution_id, reason_id, started_at, ended_at, duration_seconds, note, started_by_user_id, ended_by_user_id, created_at, updated_at, version) " +
                                "VALUES (?, ?, ?, ?, NULL, NULL, 'Nota', ?, NULL, ?, ?, 0)",
                        eventId, executionId, validReasonId, Timestamp.from(now), nonExistentId, Timestamp.from(now), Timestamp.from(now)
                )
        ).isInstanceOf(DataIntegrityViolationException.class);

        // 4. ended_by_user_id inexistente (al cerrar)
        assertThatThrownBy(() ->
                jdbcTemplate.update(
                        "INSERT INTO app.downtime_events (id, operation_execution_id, reason_id, started_at, ended_at, duration_seconds, note, started_by_user_id, ended_by_user_id, created_at, updated_at, version) " +
                                "VALUES (?, ?, ?, ?, ?, 60, 'Nota', ?, ?, ?, ?, 0)",
                        eventId, executionId, validReasonId, Timestamp.from(now), Timestamp.from(now.plusSeconds(60)), userId, nonExistentId, Timestamp.from(now), Timestamp.from(now)
                )
        ).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("Lifecycle CHECK: parada abierta con ended_at, duration_seconds y ended_by_user_id nulos es válida")
    void allowsActiveDowntimeWithNullEndFields() {
        UUID eventId = UUID.randomUUID();
        UUID reasonId = UUID.fromString("b2c5e931-ab6f-3ee2-96a6-a4688d693633"); // FALLA_MAQUINA
        Instant now = Instant.now();

        jdbcTemplate.update(
                "INSERT INTO app.downtime_events (id, operation_execution_id, reason_id, started_at, ended_at, duration_seconds, note, started_by_user_id, ended_by_user_id, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, ?, NULL, NULL, 'Parada abierta test', ?, NULL, ?, ?, 0)",
                eventId, executionId, reasonId, Timestamp.from(now), userId, Timestamp.from(now), Timestamp.from(now)
        );

        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM app.downtime_events WHERE id = ?", Integer.class, eventId
        );
        assertThat(count).isEqualTo(1);
    }

    @Test
    @DisplayName("Lifecycle CHECK: parada cerrada con ended_at, duration_seconds y ended_by_user_id consistentes es válida")
    void allowsClosedDowntimeWithConsistentEndFields() {
        UUID eventId = UUID.randomUUID();
        UUID reasonId = UUID.fromString("b2c5e931-ab6f-3ee2-96a6-a4688d693633");
        Instant startedAt = Instant.now().minus(15, ChronoUnit.MINUTES);
        Instant endedAt = Instant.now();

        jdbcTemplate.update(
                "INSERT INTO app.downtime_events (id, operation_execution_id, reason_id, started_at, ended_at, duration_seconds, note, started_by_user_id, ended_by_user_id, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, ?, ?, 900, 'Parada cerrada test', ?, ?, ?, ?, 0)",
                eventId, executionId, reasonId, Timestamp.from(startedAt), Timestamp.from(endedAt), userId, user2Id, Timestamp.from(startedAt), Timestamp.from(endedAt)
        );

        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM app.downtime_events WHERE id = ?", Integer.class, eventId
        );
        assertThat(count).isEqualTo(1);
    }

    @Test
    @DisplayName("Lifecycle CHECK: rechaza parada con ended_at presente pero duration_seconds nulo")
    void rejectsClosedDowntimeWithNullDuration() {
        UUID eventId = UUID.randomUUID();
        UUID reasonId = UUID.fromString("b2c5e931-ab6f-3ee2-96a6-a4688d693633");
        Instant startedAt = Instant.now().minus(10, ChronoUnit.MINUTES);
        Instant endedAt = Instant.now();

        assertThatThrownBy(() ->
                jdbcTemplate.update(
                        "INSERT INTO app.downtime_events (id, operation_execution_id, reason_id, started_at, ended_at, duration_seconds, note, started_by_user_id, ended_by_user_id, created_at, updated_at, version) " +
                                "VALUES (?, ?, ?, ?, ?, NULL, 'Test inválido', ?, ?, ?, ?, 0)",
                        eventId, executionId, reasonId, Timestamp.from(startedAt), Timestamp.from(endedAt), userId, user2Id, Timestamp.from(startedAt), Timestamp.from(endedAt)
                )
        ).isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("chk_downtime_event_lifecycle");
    }

    @Test
    @DisplayName("Lifecycle CHECK: rechaza parada con ended_at presente pero ended_by_user_id nulo")
    void rejectsClosedDowntimeWithNullEndedByUser() {
        UUID eventId = UUID.randomUUID();
        UUID reasonId = UUID.fromString("b2c5e931-ab6f-3ee2-96a6-a4688d693633");
        Instant startedAt = Instant.now().minus(10, ChronoUnit.MINUTES);
        Instant endedAt = Instant.now();

        assertThatThrownBy(() ->
                jdbcTemplate.update(
                        "INSERT INTO app.downtime_events (id, operation_execution_id, reason_id, started_at, ended_at, duration_seconds, note, started_by_user_id, ended_by_user_id, created_at, updated_at, version) " +
                                "VALUES (?, ?, ?, ?, ?, 600, 'Test inválido', ?, NULL, ?, ?, 0)",
                        eventId, executionId, reasonId, Timestamp.from(startedAt), Timestamp.from(endedAt), userId, Timestamp.from(startedAt), Timestamp.from(endedAt)
                )
        ).isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("chk_downtime_event_lifecycle");
    }

    @Test
    @DisplayName("Lifecycle CHECK: rechaza ended_at anterior a started_at")
    void rejectsEndedAtBeforeStartedAt() {
        UUID eventId = UUID.randomUUID();
        UUID reasonId = UUID.fromString("b2c5e931-ab6f-3ee2-96a6-a4688d693633");
        Instant startedAt = Instant.now();
        Instant endedAt = startedAt.minus(10, ChronoUnit.MINUTES);

        assertThatThrownBy(() ->
                jdbcTemplate.update(
                        "INSERT INTO app.downtime_events (id, operation_execution_id, reason_id, started_at, ended_at, duration_seconds, note, started_by_user_id, ended_by_user_id, created_at, updated_at, version) " +
                                "VALUES (?, ?, ?, ?, ?, 600, 'Test inválido', ?, ?, ?, ?, 0)",
                        eventId, executionId, reasonId, Timestamp.from(startedAt), Timestamp.from(endedAt), userId, user2Id, Timestamp.from(startedAt), Timestamp.from(startedAt)
                )
        ).isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("chk_downtime_event_lifecycle");
    }

    @Test
    @DisplayName("Partial Unique Index: rechaza dos paradas activas para la misma execution")
    void rejectsDuplicateActiveDowntimeForSameExecution() {
        UUID event1Id = UUID.randomUUID();
        UUID event2Id = UUID.randomUUID();
        UUID reasonId = UUID.fromString("b2c5e931-ab6f-3ee2-96a6-a4688d693633");
        Instant now = Instant.now();

        // 1ra parada activa
        jdbcTemplate.update(
                "INSERT INTO app.downtime_events (id, operation_execution_id, reason_id, started_at, ended_at, duration_seconds, note, started_by_user_id, ended_by_user_id, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, ?, NULL, NULL, 'Parada 1', ?, NULL, ?, ?, 0)",
                event1Id, executionId, reasonId, Timestamp.from(now), userId, Timestamp.from(now), Timestamp.from(now)
        );

        // 2da parada activa sobre la misma executionId -> debe fallar por uq_downtime_active_execution
        assertThatThrownBy(() ->
                jdbcTemplate.update(
                        "INSERT INTO app.downtime_events (id, operation_execution_id, reason_id, started_at, ended_at, duration_seconds, note, started_by_user_id, ended_by_user_id, created_at, updated_at, version) " +
                                "VALUES (?, ?, ?, ?, NULL, NULL, 'Parada 2 duplicada', ?, NULL, ?, ?, 0)",
                        event2Id, executionId, reasonId, Timestamp.from(now), userId, Timestamp.from(now), Timestamp.from(now)
                )
        ).isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("uq_downtime_active_execution");
    }

    @Test
    @DisplayName("Partial Unique Index: permite múltiples paradas cerradas para la misma execution")
    void allowsMultipleClosedDowntimesForSameExecution() {
        UUID event1Id = UUID.randomUUID();
        UUID event2Id = UUID.randomUUID();
        UUID reasonId = UUID.fromString("b2c5e931-ab6f-3ee2-96a6-a4688d693633");
        Instant t1 = Instant.now().minus(60, ChronoUnit.MINUTES);
        Instant t2 = Instant.now().minus(45, ChronoUnit.MINUTES);
        Instant t3 = Instant.now().minus(30, ChronoUnit.MINUTES);
        Instant t4 = Instant.now().minus(15, ChronoUnit.MINUTES);

        // 1ra parada cerrada
        jdbcTemplate.update(
                "INSERT INTO app.downtime_events (id, operation_execution_id, reason_id, started_at, ended_at, duration_seconds, note, started_by_user_id, ended_by_user_id, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, ?, ?, 900, 'Parada histórica 1', ?, ?, ?, ?, 0)",
                event1Id, executionId, reasonId, Timestamp.from(t1), Timestamp.from(t2), userId, user2Id, Timestamp.from(t1), Timestamp.from(t2)
        );

        // 2da parada cerrada
        jdbcTemplate.update(
                "INSERT INTO app.downtime_events (id, operation_execution_id, reason_id, started_at, ended_at, duration_seconds, note, started_by_user_id, ended_by_user_id, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, ?, ?, 900, 'Parada histórica 2', ?, ?, ?, ?, 0)",
                event2Id, executionId, reasonId, Timestamp.from(t3), Timestamp.from(t4), userId, user2Id, Timestamp.from(t3), Timestamp.from(t4)
        );

        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM app.downtime_events WHERE operation_execution_id = ?", Integer.class, executionId
        );
        assertThat(count).isEqualTo(2);
    }

    @Test
    @DisplayName("Machine-less: permite registrar paradas en ejecuciones cuyo machine_id es NULL")
    void allowsDowntimeForExecutionWithoutMachine() {
        UUID manualWorkstationId = UUID.randomUUID();
        UUID manualDeviceId = UUID.randomUUID();
        UUID manualWorkerId = UUID.randomUUID();
        UUID manualUserId = UUID.randomUUID();
        UUID manualExecutionId = UUID.randomUUID();
        UUID manualScheduleId = UUID.randomUUID();
        UUID manualOperationId = UUID.randomUUID();
        UUID reasonId = UUID.fromString("64ecbcc2-01ee-339c-b9d0-3d1c3ecf897b"); // FALTA_MATERIAL
        Instant now = Instant.now();

        jdbcTemplate.update(
                "INSERT INTO app.workstations (id, area_id, code, name, workstation_type, status, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                manualWorkstationId, areaId, "WS-MANUAL", "Puesto Ensamble Manual", "PUESTO_ACABADO", "ACTIVA", Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.devices (id, company_id, code, name, device_type, status, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                manualDeviceId, companyId, "DEV-MANUAL", "Tablet Manual", "TABLET", "ACTIVE", Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.workers (id, company_id, employee_code, first_name, last_name, active, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                manualWorkerId, companyId, "W-MANUAL", "Pedro", "Manual", true, Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.users (id, company_id, worker_id, username, password_hash, status, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                manualUserId, companyId, manualWorkerId, "pedro.manual." + manualUserId.toString().substring(0, 8), "hashed_pwd", "ACTIVE", Timestamp.from(now), Timestamp.from(now)
        );

        // Operación y schedule manual
        jdbcTemplate.update(
                "INSERT INTO app.operations (id, hp_id, sequence_no, code, operation_type, description, status, created_by, created_at, updated_at, version) " +
                        "VALUES (?, ?, 20, 'OP-20-MANUAL', 'ENSAMBLE', 'Ensamble Manual', 'IN_PROGRESS', ?, ?, ?, 0)",
                manualOperationId, hpId, manualUserId, Timestamp.from(now), Timestamp.from(now)
        );

        jdbcTemplate.update(
                "INSERT INTO app.operation_schedules (id, operation_id, workstation_id, shift_id, scheduled_date, queue_position, status, scheduled_by_user_id, scheduled_at, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, ?, CURRENT_DATE, 2, 'STARTED', ?, ?, ?, ?, 0)",
                manualScheduleId, manualOperationId, manualWorkstationId, shiftId, manualUserId, Timestamp.from(now), Timestamp.from(now), Timestamp.from(now)
        );

        // Execution SIN máquina (machine_id NULL)
        jdbcTemplate.update(
                "INSERT INTO app.operation_executions (id, operation_id, operation_schedule_id, workstation_id, machine_id, device_id, worker_id, user_id, shift_id, started_at, status, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, ?, NULL, ?, ?, ?, ?, ?, 'IN_PROGRESS', ?, ?, 0)",
                manualExecutionId, manualOperationId, manualScheduleId, manualWorkstationId, manualDeviceId, manualWorkerId, manualUserId, shiftId, Timestamp.from(now), Timestamp.from(now), Timestamp.from(now)
        );

        // Downtime para ejecución sin máquina -> debe funcionar perfectamente porque DowntimeEvent no tiene FK a machine
        UUID eventId = UUID.randomUUID();
        jdbcTemplate.update(
                "INSERT INTO app.downtime_events (id, operation_execution_id, reason_id, started_at, ended_at, duration_seconds, note, started_by_user_id, ended_by_user_id, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, ?, NULL, NULL, 'Parada en puesto manual', ?, NULL, ?, ?, 0)",
                eventId, manualExecutionId, reasonId, Timestamp.from(now), manualUserId, Timestamp.from(now), Timestamp.from(now)
        );

        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM app.downtime_events WHERE id = ?", Integer.class, eventId
        );
        assertThat(count).isEqualTo(1);
    }
}
