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
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DatabaseMigrationAndConstraintsIT extends PostgresContainerBase {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private UUID companyId;
    private UUID plant1Id;
    private UUID plant2Id;
    private UUID area1Id;
    private UUID workstation1Id;
    private UUID workstation2Id;
    private UUID machine1Id;
    private UUID machine2Id;
    private UUID device1Id;
    private UUID device2Id;
    private UUID userId;

    @BeforeEach
    void setUpTestData() {
        companyId = UUID.randomUUID();
        plant1Id = UUID.randomUUID();
        plant2Id = UUID.randomUUID();
        area1Id = UUID.randomUUID();
        workstation1Id = UUID.randomUUID();
        workstation2Id = UUID.randomUUID();
        machine1Id = UUID.randomUUID();
        machine2Id = UUID.randomUUID();
        device1Id = UUID.randomUUID();
        device2Id = UUID.randomUUID();
        userId = UUID.randomUUID();

        Instant now = Instant.now();

        // 1. Company
        jdbcTemplate.update(
                "INSERT INTO app.companies (id, code, name, active, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?)",
                companyId, "COMP-" + companyId.toString().substring(0, 8), "Empresa Demo", true, Timestamp.from(now), Timestamp.from(now)
        );

        // 2. Plants
        jdbcTemplate.update(
                "INSERT INTO app.plants (id, company_id, code, name, status, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?)",
                plant1Id, companyId, "PL-01", "Planta 1", "ACTIVA", Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.plants (id, company_id, code, name, status, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?)",
                plant2Id, companyId, "PL-02", "Planta 2", "ACTIVA", Timestamp.from(now), Timestamp.from(now)
        );

        // 3. Area
        jdbcTemplate.update(
                "INSERT INTO app.areas (id, plant_id, code, name, area_type, status, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                area1Id, plant1Id, "MEC-01", "Mecanizado", "MECANIZADO", "ACTIVA", Timestamp.from(now), Timestamp.from(now)
        );

        // 4. Workstations
        jdbcTemplate.update(
                "INSERT INTO app.workstations (id, area_id, code, name, workstation_type, status, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                workstation1Id, area1Id, "EST-01", "Estación 1", "MAQUINA_CNC", "ACTIVA", Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.workstations (id, area_id, code, name, workstation_type, status, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                workstation2Id, area1Id, "EST-02", "Estación 2", "MAQUINA_CNC", "ACTIVA", Timestamp.from(now), Timestamp.from(now)
        );

        // 5. Machines
        jdbcTemplate.update(
                "INSERT INTO app.machines (id, company_id, code, name, machine_type, operational_status, active, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                machine1Id, companyId, "MAQ-01", "Haas VF2", "CNC", "OPERATIVA", true, Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.machines (id, company_id, code, name, machine_type, operational_status, active, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                machine2Id, companyId, "MAQ-02", "Torno CNC", "CNC", "OPERATIVA", true, Timestamp.from(now), Timestamp.from(now)
        );

        // 6. Devices
        jdbcTemplate.update(
                "INSERT INTO app.devices (id, company_id, code, name, device_type, status, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                device1Id, companyId, "TAB-01", "Tablet 1", "TABLET", "ACTIVE", Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.devices (id, company_id, code, name, device_type, status, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                device2Id, companyId, "TAB-02", "Tablet 2", "TABLET", "ACTIVE", Timestamp.from(now), Timestamp.from(now)
        );

        // 7. User
        jdbcTemplate.update(
                "INSERT INTO app.users (id, company_id, username, password_hash, status, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?)",
                userId, companyId, "test.user." + userId.toString().substring(0, 8), "hashed_pwd", "ACTIVE", Timestamp.from(now), Timestamp.from(now)
        );
    }

    @Test
    @DisplayName("Debe verificar que las 19 tablas de Fase 2 existen en el esquema app")
    void verifiesAll19TablesExistInAppSchema() {
        List<String> tables = jdbcTemplate.queryForList(
                "SELECT table_name FROM information_schema.tables WHERE table_schema = 'app' AND table_type = 'BASE TABLE' ORDER BY table_name",
                String.class
        );

        assertThat(tables).contains(
                "companies",
                "plants",
                "areas",
                "workstations",
                "shifts",
                "capabilities",
                "machines",
                "machine_capabilities",
                "workstation_capabilities",
                "machine_assignments",
                "devices",
                "device_assignments",
                "workers",
                "users",
                "roles",
                "permissions",
                "role_permissions",
                "user_roles",
                "user_scopes"
        );
    }

    @Test
    @DisplayName("MachineAssignment: debe impedir dos asignaciones activas para la misma máquina (Opción A)")
    void rejectsDuplicateActiveMachineAssignmentForSameMachine() {
        Instant now = Instant.now();
        UUID assignment1Id = UUID.randomUUID();
        UUID assignment2Id = UUID.randomUUID();

        // 1ra asignación activa: machine1 en workstation1
        jdbcTemplate.update(
                "INSERT INTO app.machine_assignments (id, machine_id, workstation_id, valid_from, valid_to, reason, assigned_by, created_at) " +
                        "VALUES (?, ?, ?, ?, NULL, 'Asignación 1', 'admin', ?)",
                assignment1Id, machine1Id, workstation1Id, Timestamp.from(now), Timestamp.from(now)
        );

        // 2da asignación activa para la misma machine1 (en workstation2): debe fallar por uq_machine_assignments_active_machine
        assertThatThrownBy(() ->
                jdbcTemplate.update(
                        "INSERT INTO app.machine_assignments (id, machine_id, workstation_id, valid_from, valid_to, reason, assigned_by, created_at) " +
                                "VALUES (?, ?, ?, ?, NULL, 'Asignación conflicto', 'admin', ?)",
                        assignment2Id, machine1Id, workstation2Id, Timestamp.from(now), Timestamp.from(now)
                )
        ).isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("uq_machine_assignments_active_machine");
    }

    @Test
    @DisplayName("MachineAssignment: debe impedir dos máquinas activas en la misma estación (Opción A)")
    void rejectsDuplicateActiveMachineAssignmentForSameWorkstation() {
        Instant now = Instant.now();
        UUID assignment1Id = UUID.randomUUID();
        UUID assignment2Id = UUID.randomUUID();

        // 1ra asignación activa: machine1 en workstation1
        jdbcTemplate.update(
                "INSERT INTO app.machine_assignments (id, machine_id, workstation_id, valid_from, valid_to, reason, assigned_by, created_at) " +
                        "VALUES (?, ?, ?, ?, NULL, 'Asignación 1', 'admin', ?)",
                assignment1Id, machine1Id, workstation1Id, Timestamp.from(now), Timestamp.from(now)
        );

        // 2da asignación activa en la misma workstation1 (con machine2): debe fallar por uq_machine_assignments_active_workstation
        assertThatThrownBy(() ->
                jdbcTemplate.update(
                        "INSERT INTO app.machine_assignments (id, machine_id, workstation_id, valid_from, valid_to, reason, assigned_by, created_at) " +
                                "VALUES (?, ?, ?, ?, NULL, 'Asignación conflicto estación', 'admin', ?)",
                        assignment2Id, machine2Id, workstation1Id, Timestamp.from(now), Timestamp.from(now)
                )
        ).isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("uq_machine_assignments_active_workstation");
    }

    @Test
    @DisplayName("MachineAssignment: permite múltiples asignaciones históricas inactivas (valid_to NOT NULL)")
    void allowsMultipleHistoricalMachineAssignments() {
        Instant t0 = Instant.now().minus(2, ChronoUnit.DAYS);
        Instant t1 = t0.plus(1, ChronoUnit.DAYS);
        Instant t2 = Instant.now();

        // Asignación 1: cerrada
        jdbcTemplate.update(
                "INSERT INTO app.machine_assignments (id, machine_id, workstation_id, valid_from, valid_to, reason, assigned_by, created_at) " +
                        "VALUES (?, ?, ?, ?, ?, 'Asignación anterior cerrada', 'admin', ?)",
                UUID.randomUUID(), machine1Id, workstation1Id, Timestamp.from(t0), Timestamp.from(t1), Timestamp.from(t0)
        );

        // Asignación 2: activa en workstation2
        jdbcTemplate.update(
                "INSERT INTO app.machine_assignments (id, machine_id, workstation_id, valid_from, valid_to, reason, assigned_by, created_at) " +
                        "VALUES (?, ?, ?, ?, NULL, 'Nueva asignación activa', 'admin', ?)",
                UUID.randomUUID(), machine1Id, workstation2Id, Timestamp.from(t1), Timestamp.from(t1)
        );

        // Ahora workstation1 (que ya no tiene a machine1) puede recibir a machine2
        jdbcTemplate.update(
                "INSERT INTO app.machine_assignments (id, machine_id, workstation_id, valid_from, valid_to, reason, assigned_by, created_at) " +
                        "VALUES (?, ?, ?, ?, NULL, 'Machine2 en workstation1', 'admin', ?)",
                UUID.randomUUID(), machine2Id, workstation1Id, Timestamp.from(t2), Timestamp.from(t2)
        );

        Integer activeCount = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM app.machine_assignments WHERE valid_to IS NULL AND machine_id IN (?, ?)",
                Integer.class, machine1Id, machine2Id);
        assertThat(activeCount).isEqualTo(2);
    }

    @Test
    @DisplayName("MachineAssignment: rechaza valid_to menor que valid_from")
    void rejectsInvalidDatesInMachineAssignment() {
        Instant from = Instant.now();
        Instant to = from.minus(1, ChronoUnit.HOURS);

        assertThatThrownBy(() ->
                jdbcTemplate.update(
                        "INSERT INTO app.machine_assignments (id, machine_id, workstation_id, valid_from, valid_to, reason, assigned_by, created_at) " +
                                "VALUES (?, ?, ?, ?, ?, 'Fecha inválida', 'admin', ?)",
                        UUID.randomUUID(), machine1Id, workstation1Id, Timestamp.from(from), Timestamp.from(to), Timestamp.from(from)
                )
        ).isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("chk_machine_assignment_dates");
    }

    @Test
    @DisplayName("DeviceAssignment: debe impedir dos asignaciones activas para el mismo dispositivo o estación")
    void rejectsDuplicateActiveDeviceAssignment() {
        Instant now = Instant.now();

        // device1 en workstation1
        jdbcTemplate.update(
                "INSERT INTO app.device_assignments (id, device_id, workstation_id, valid_from, valid_to, reason, assigned_by, created_at) " +
                        "VALUES (?, ?, ?, ?, NULL, 'Tablet 1 en Estación 1', 'admin', ?)",
                UUID.randomUUID(), device1Id, workstation1Id, Timestamp.from(now), Timestamp.from(now)
        );

        // Mismo device1 en workstation2 -> debe fallar
        assertThatThrownBy(() ->
                jdbcTemplate.update(
                        "INSERT INTO app.device_assignments (id, device_id, workstation_id, valid_from, valid_to, reason, assigned_by, created_at) " +
                                "VALUES (?, ?, ?, ?, NULL, 'Tablet 1 en Estación 2', 'admin', ?)",
                        UUID.randomUUID(), device1Id, workstation2Id, Timestamp.from(now), Timestamp.from(now)
                )
        ).isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("uq_device_assignments_active_device");

        // Otro device2 en la misma workstation1 -> debe fallar
        assertThatThrownBy(() ->
                jdbcTemplate.update(
                        "INSERT INTO app.device_assignments (id, device_id, workstation_id, valid_from, valid_to, reason, assigned_by, created_at) " +
                                "VALUES (?, ?, ?, ?, NULL, 'Tablet 2 en Estación 1', 'admin', ?)",
                        UUID.randomUUID(), device2Id, workstation1Id, Timestamp.from(now), Timestamp.from(now)
                )
        ).isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("uq_device_assignments_active_workstation");
    }

    @Test
    @DisplayName("Device: unicidad de token_hash cuando no es nulo, y soporte de múltiples nulos")
    void enforcesDeviceTokenHashUniqueness() {
        Instant now = Instant.now();
        String sampleHash = "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855";

        UUID devA = UUID.randomUUID();
        UUID devB = UUID.randomUUID();

        jdbcTemplate.update(
                "INSERT INTO app.devices (id, company_id, code, name, token_hash, created_at, updated_at) " +
                        "VALUES (?, ?, 'DEV-A', 'Terminal A', ?, ?, ?)",
                devA, companyId, sampleHash, Timestamp.from(now), Timestamp.from(now)
        );

        // Intentar insertar mismo token_hash -> debe fallar por uq_devices_token_hash
        assertThatThrownBy(() ->
                jdbcTemplate.update(
                        "INSERT INTO app.devices (id, company_id, code, name, token_hash, created_at, updated_at) " +
                                "VALUES (?, ?, 'DEV-B', 'Terminal B', ?, ?, ?)",
                        devB, companyId, sampleHash, Timestamp.from(now), Timestamp.from(now)
                )
        ).isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("uq_devices_token_hash");

        // Dispositivos con token_hash = NULL son permitidos
        UUID devC = UUID.randomUUID();
        UUID devD = UUID.randomUUID();
        jdbcTemplate.update(
                "INSERT INTO app.devices (id, company_id, code, name, token_hash, created_at, updated_at) VALUES (?, ?, 'DEV-C', 'Terminal C', NULL, ?, ?)",
                devC, companyId, Timestamp.from(now), Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.devices (id, company_id, code, name, token_hash, created_at, updated_at) VALUES (?, ?, 'DEV-D', 'Terminal D', NULL, ?, ?)",
                devD, companyId, Timestamp.from(now), Timestamp.from(now)
        );

        Integer nullTokensCount = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM app.devices WHERE token_hash IS NULL", Integer.class);
        assertThat(nullTokensCount).isGreaterThanOrEqualTo(2);
    }

    @Test
    @DisplayName("UserScope: valida constraints de exclusividad e integridad referencial")
    void enforcesUserScopeConstraints() {
        Instant now = Instant.now();

        // 1. COMPANY válido
        jdbcTemplate.update(
                "INSERT INTO app.user_scopes (id, user_id, scope_type, company_id, plant_id, area_id, created_at) " +
                        "VALUES (?, ?, 'COMPANY', ?, NULL, NULL, ?)",
                UUID.randomUUID(), userId, companyId, Timestamp.from(now)
        );

        // 2. PLANT válido
        jdbcTemplate.update(
                "INSERT INTO app.user_scopes (id, user_id, scope_type, company_id, plant_id, area_id, created_at) " +
                        "VALUES (?, ?, 'PLANT', NULL, ?, NULL, ?)",
                UUID.randomUUID(), userId, plant1Id, Timestamp.from(now)
        );

        // 3. AREA válido
        jdbcTemplate.update(
                "INSERT INTO app.user_scopes (id, user_id, scope_type, company_id, plant_id, area_id, created_at) " +
                        "VALUES (?, ?, 'AREA', NULL, NULL, ?, ?)",
                UUID.randomUUID(), userId, area1Id, Timestamp.from(now)
        );

        // Combinación inválida: COMPANY con plant_id no nulo -> debe fallar por chk_scope_reference
        assertThatThrownBy(() ->
                jdbcTemplate.update(
                        "INSERT INTO app.user_scopes (id, user_id, scope_type, company_id, plant_id, area_id, created_at) " +
                                "VALUES (?, ?, 'COMPANY', ?, ?, NULL, ?)",
                        UUID.randomUUID(), userId, companyId, plant1Id, Timestamp.from(now)
                )
        ).isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("chk_scope_reference");

        // Combinación inválida: PLANT con area_id no nulo -> debe fallar por chk_scope_reference
        assertThatThrownBy(() ->
                jdbcTemplate.update(
                        "INSERT INTO app.user_scopes (id, user_id, scope_type, company_id, plant_id, area_id, created_at) " +
                                "VALUES (?, ?, 'PLANT', NULL, ?, ?, ?)",
                        UUID.randomUUID(), userId, plant1Id, area1Id, Timestamp.from(now)
                )
        ).isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("chk_scope_reference");

        // Scope duplicado para el mismo usuario y planta -> debe fallar por uq_user_scope_plant
        assertThatThrownBy(() ->
                jdbcTemplate.update(
                        "INSERT INTO app.user_scopes (id, user_id, scope_type, company_id, plant_id, area_id, created_at) " +
                                "VALUES (?, ?, 'PLANT', NULL, ?, NULL, ?)",
                        UUID.randomUUID(), userId, plant1Id, Timestamp.from(now)
                )
        ).isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("uq_user_scope_plant");
    }

    @Test
    @DisplayName("Capabilities: vinculación independiente a Machine y a Workstation")
    void supportsMachineAndWorkstationCapabilities() {
        UUID cap1 = UUID.randomUUID();
        UUID cap2 = UUID.randomUUID();
        Instant now = Instant.now();

        jdbcTemplate.update(
                "INSERT INTO app.capabilities (id, code, name, created_at) VALUES (?, 'TURNING', 'Torneado', ?)",
                cap1, Timestamp.from(now)
        );
        jdbcTemplate.update(
                "INSERT INTO app.capabilities (id, code, name, created_at) VALUES (?, 'HYDRAULIC_TEST', 'Prueba Hidráulica', ?)",
                cap2, Timestamp.from(now)
        );

        // Capacidad asignada a Machine
        jdbcTemplate.update(
                "INSERT INTO app.machine_capabilities (machine_id, capability_id) VALUES (?, ?)",
                machine1Id, cap1
        );

        // Capacidad asignada a Workstation (puesto)
        jdbcTemplate.update(
                "INSERT INTO app.workstation_capabilities (workstation_id, capability_id) VALUES (?, ?)",
                workstation1Id, cap2
        );

        Integer machCapCount = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM app.machine_capabilities WHERE machine_id = ?", Integer.class, machine1Id);
        Integer wsCapCount = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM app.workstation_capabilities WHERE workstation_id = ?", Integer.class, workstation1Id);

        assertThat(machCapCount).isOne();
        assertThat(wsCapCount).isOne();
    }
}
