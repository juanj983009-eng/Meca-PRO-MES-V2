package com.mecapro.mes.sig.infrastructure.persistence;

import com.mecapro.mes.infrastructure.PostgresContainerBase;
import com.mecapro.mes.sig.domain.SigCorrectiveAction;
import com.mecapro.mes.sig.domain.SigCorrectiveActionStatus;
import com.mecapro.mes.sig.domain.SigEvent;
import com.mecapro.mes.sig.domain.SigEventStatus;
import com.mecapro.mes.sig.domain.SigEventType;
import com.mecapro.mes.sig.domain.SigPpeAssignment;
import com.mecapro.mes.sig.domain.SigPpeAssignmentStatus;
import com.mecapro.mes.sig.domain.SigPpeDefinition;
import com.mecapro.mes.sig.domain.SigRiskAssessment;
import com.mecapro.mes.sig.domain.SigRiskAssessmentItem;
import com.mecapro.mes.sig.domain.SigRiskAssessmentStatus;
import com.mecapro.mes.sig.domain.SigRiskLevel;
import com.mecapro.mes.sig.domain.SigSeverity;
import com.mecapro.mes.sig.domain.SigWasteRecord;
import com.mecapro.mes.sig.domain.SigWasteStatus;
import com.mecapro.mes.sig.domain.SigWasteType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Fase 9 — SIG: Database Migration V9, JPA Repositories & Relational Constraints Integration Tests")
class SigPersistenceIT extends PostgresContainerBase {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private SigEventJpaRepository eventRepo;

    @Autowired
    private SigCorrectiveActionJpaRepository actionRepo;

    @Autowired
    private SigRiskAssessmentJpaRepository assessmentRepo;

    @Autowired
    private SigRiskAssessmentItemJpaRepository itemRepo;

    @Autowired
    private SigPpeDefinitionJpaRepository ppeDefRepo;

    @Autowired
    private SigPpeAssignmentJpaRepository ppeAssignRepo;

    @Autowired
    private SigWasteTypeJpaRepository wasteTypeRepo;

    @Autowired
    private SigWasteRecordJpaRepository wasteRecordRepo;

    @Autowired
    private SigPersistenceMapper mapper;

    private UUID companyId;
    private UUID plantId;
    private UUID areaId;
    private UUID workstationId;
    private UUID machineId;
    private UUID workerId;
    private UUID userId;
    private UUID itemId;
    private UUID movementId;

    @BeforeEach
    void setUpMasterData() {
        companyId = UUID.randomUUID();
        plantId = UUID.randomUUID();
        areaId = UUID.randomUUID();
        workstationId = UUID.randomUUID();
        machineId = UUID.randomUUID();
        workerId = UUID.randomUUID();
        userId = UUID.randomUUID();
        itemId = UUID.randomUUID();
        movementId = UUID.randomUUID();

        Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);

        // 1. Company
        jdbcTemplate.update(
                "INSERT INTO app.companies (id, code, name, active, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?)",
                companyId, "CMP-SIG-" + companyId.toString().substring(0, 8), "Empresa SIG Test", true, Timestamp.from(now), Timestamp.from(now)
        );

        // 2. Plant
        jdbcTemplate.update(
                "INSERT INTO app.plants (id, company_id, code, name, status, created_at, updated_at) VALUES (?, ?, ?, ?, 'ACTIVA', ?, ?)",
                plantId, companyId, "PL-SIG-" + plantId.toString().substring(0, 8), "Planta SIG Test", Timestamp.from(now), Timestamp.from(now)
        );

        // 3. Area
        jdbcTemplate.update(
                "INSERT INTO app.areas (id, plant_id, code, name, area_type, status, created_at, updated_at) VALUES (?, ?, ?, ?, 'MECANIZADO', 'ACTIVA', ?, ?)",
                areaId, plantId, "AR-SIG-" + areaId.toString().substring(0, 8), "Area Mecanizado Test", Timestamp.from(now), Timestamp.from(now)
        );

        // 4. Workstation
        jdbcTemplate.update(
                "INSERT INTO app.workstations (id, area_id, code, name, workstation_type, status, created_at, updated_at) VALUES (?, ?, ?, ?, 'TORNO', 'ACTIVA', ?, ?)",
                workstationId, areaId, "WS-SIG-" + workstationId.toString().substring(0, 8), "Estacion Torno Test", Timestamp.from(now), Timestamp.from(now)
        );

        // 5. Machine
        jdbcTemplate.update(
                "INSERT INTO app.machines (id, company_id, code, name, machine_type, operational_status, active, created_at, updated_at) VALUES (?, ?, ?, ?, 'TORNO_CNC', 'OPERATIVA', true, ?, ?)",
                machineId, companyId, "MC-SIG-" + machineId.toString().substring(0, 8), "Torno CNC 01", Timestamp.from(now), Timestamp.from(now)
        );

        // 6. Worker
        jdbcTemplate.update(
                "INSERT INTO app.workers (id, company_id, employee_code, first_name, last_name, document_number, active, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, true, ?, ?)",
                workerId, companyId, "WRK-" + workerId.toString().substring(0, 8), "Carlos", "Operario", "DOC-" + workerId.toString().substring(0, 6), Timestamp.from(now), Timestamp.from(now)
        );

        // 7. User
        jdbcTemplate.update(
                "INSERT INTO app.users (id, company_id, username, password_hash, status, created_at, updated_at) VALUES (?, ?, ?, 'hash_dummy', 'ACTIVE', ?, ?)",
                userId, companyId, "sig.user." + userId.toString().substring(0, 8), Timestamp.from(now), Timestamp.from(now)
        );

        // 8. Item
        jdbcTemplate.update(
                "INSERT INTO app.items (id, company_id, code, name, item_type, unit_of_measure, lot_tracked, min_stock, active, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, 'Guantes Anticorte Nivel 5', 'CONSUMABLE', 'PAR', false, 10, true, ?, ?, 0)",
                itemId, companyId, "ITM-EPP-" + itemId.toString().substring(0, 8), Timestamp.from(now), Timestamp.from(now)
        );

        // 9. Inventory Movement
        jdbcTemplate.update(
                "INSERT INTO app.inventory_movements (id, company_id, plant_id, movement_number, movement_type, status, performed_by_user_id, occurred_at, created_at) " +
                        "VALUES (?, ?, ?, ?, 'ISSUE', 'POSTED', ?, ?, ?)",
                movementId, companyId, plantId, "MOV-SIG-" + movementId.toString().substring(0, 8), userId, Timestamp.from(now), Timestamp.from(now)
        );
    }

    // =========================================================================
    // 1. Schema & Migration V9 Verification (8 Tables)
    // =========================================================================
    @Test
    @DisplayName("1. Flyway V9 crea exactamente las 8 tablas de SIG en el schema app")
    void verifiesAllEightSigTablesExist() {
        List<String> tables = jdbcTemplate.queryForList(
                "SELECT table_name FROM information_schema.tables WHERE table_schema = 'app' AND table_type = 'BASE TABLE' AND table_name LIKE 'sig_%' ORDER BY table_name",
                String.class
        );

        assertThat(tables).containsExactlyInAnyOrder(
                "sig_events",
                "sig_corrective_actions",
                "sig_risk_assessments",
                "sig_risk_assessment_items",
                "sig_ppe_definitions",
                "sig_ppe_assignments",
                "sig_waste_types",
                "sig_waste_records"
        );
    }

    // =========================================================================
    // 2. SigEvent & SigCorrectiveAction Persistence & Constraints
    // =========================================================================
    @Test
    @DisplayName("2. SigEvent: CRUD roundtrip y restricciones de CHECK de type, severity y status")
    void verifiesSigEventCrudAndChecks() {
        UUID eventId = UUID.randomUUID();
        Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);

        SigEvent domainEvent = SigEvent.create(
                eventId, companyId, plantId, areaId, workstationId, machineId, workerId,
                userId, SigEventType.INCIDENT, SigSeverity.MEDIUM, now, now,
                "Derrame menor de refrigerante", "Fuga en manguera de torno CNC", "Limpieza inmediata con paño absorbente"
        );

        SigEventJpaEntity jpaEntity = mapper.toJpaEntity(domainEvent);
        eventRepo.save(jpaEntity);

        Optional<SigEventJpaEntity> fetched = eventRepo.findById(eventId);
        assertThat(fetched).isPresent();
        SigEvent reconstituted = mapper.toDomain(fetched.get());
        assertThat(reconstituted.getId()).isEqualTo(eventId);
        assertThat(reconstituted.getTitle()).isEqualTo("Derrame menor de refrigerante");
        assertThat(reconstituted.getStatus()).isEqualTo(SigEventStatus.REPORTED);

        // CHECK type constraint violation
        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO app.sig_events (id, company_id, plant_id, reported_by_user_id, type, severity, status, occurred_at, reported_at, title, description) " +
                        "VALUES (?, ?, ?, ?, 'INVALID_TYPE', 'LOW', 'REPORTED', ?, ?, 'Bad Type', 'Desc')",
                UUID.randomUUID(), companyId, plantId, userId, Timestamp.from(now), Timestamp.from(now)
        )).isInstanceOf(DataIntegrityViolationException.class);

        // CHECK severity constraint violation
        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO app.sig_events (id, company_id, plant_id, reported_by_user_id, type, severity, status, occurred_at, reported_at, title, description) " +
                        "VALUES (?, ?, ?, ?, 'INCIDENT', 'EXTREME', 'REPORTED', ?, ?, 'Bad Sev', 'Desc')",
                UUID.randomUUID(), companyId, plantId, userId, Timestamp.from(now), Timestamp.from(now)
        )).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("3. SigCorrectiveAction: Invariantes relacionales de VERIFIED y CANCELLED")
    void verifiesSigCorrectiveActionInvariants() {
        UUID eventId = UUID.randomUUID();
        Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);

        SigEvent domainEvent = SigEvent.create(
                eventId, companyId, plantId, areaId, null, null, null,
                userId, SigEventType.UNSAFE_CONDITION, SigSeverity.LOW, now, now,
                "Falta de señalética", "Zona de carga sin demarcación", null
        );
        eventRepo.save(mapper.toJpaEntity(domainEvent));

        UUID actionId = UUID.randomUUID();
        SigCorrectiveAction action = SigCorrectiveAction.create(
                actionId, eventId, "Pintar líneas amarillas de delimitación", workerId, userId, LocalDate.now().plusDays(7)
        );
        actionRepo.save(mapper.toJpaEntity(action));

        Optional<SigCorrectiveActionJpaEntity> fetched = actionRepo.findById(actionId);
        assertThat(fetched).isPresent();
        assertThat(fetched.get().getStatus()).isEqualTo(SigCorrectiveActionStatus.PENDING);

        // CHECK VERIFIED invariant: status = 'VERIFIED' without verified_at or verified_by_user_id fails
        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO app.sig_corrective_actions (id, event_id, description, assigned_by_user_id, status) " +
                        "VALUES (?, ?, 'Accion sin verificacion', ?, 'VERIFIED')",
                UUID.randomUUID(), eventId, userId
        )).isInstanceOf(DataIntegrityViolationException.class);

        // CHECK CANCELLED invariant: status = 'CANCELLED' without cancellation_reason, cancelled_at, cancelled_by fails
        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO app.sig_corrective_actions (id, event_id, description, assigned_by_user_id, status) " +
                        "VALUES (?, ?, 'Accion sin anulacion', ?, 'CANCELLED')",
                UUID.randomUUID(), eventId, userId
        )).isInstanceOf(DataIntegrityViolationException.class);
    }

    // =========================================================================
    // 3. SigRiskAssessment & SigRiskAssessmentItem Invariants
    // =========================================================================
    @Test
    @DisplayName("4. SigRiskAssessment: Unicidad de versión activa (idx_sig_assessments_one_active) e identidad lógica")
    void verifiesRiskAssessmentUniquenessAndOneActiveConstraint() {
        UUID draftId = UUID.randomUUID();
        UUID activeId1 = UUID.randomUUID();
        UUID activeId2 = UUID.randomUUID();
        Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);

        SigRiskAssessment draft = SigRiskAssessment.create(
                draftId, companyId, plantId, areaId, "IPERC-MEC", "Matriz Mecanizado 2026", 1, userId
        );
        assessmentRepo.save(mapper.toJpaEntity(draft));

        // Save ACTIVE assessment
        jdbcTemplate.update(
                "INSERT INTO app.sig_risk_assessments (id, company_id, plant_id, area_id, code, name, revision_number, status, created_by_user_id, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, ?, 'IPERC-MEC', 'Matriz Mecanizado Rev 2', 2, 'ACTIVE', ?, ?, ?, 0)",
                activeId1, companyId, plantId, areaId, userId, Timestamp.from(now), Timestamp.from(now)
        );

        // Attempt second ACTIVE assessment with same (company, plant, area, code) -> Must fail partial unique index
        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO app.sig_risk_assessments (id, company_id, plant_id, area_id, code, name, revision_number, status, created_by_user_id, created_at, updated_at, version) " +
                        "VALUES (?, ?, ?, ?, 'IPERC-MEC', 'Matriz Mecanizado Rev 3 Conflictiva', 3, 'ACTIVE', ?, ?, ?, 0)",
                activeId2, companyId, plantId, areaId, userId, Timestamp.from(now), Timestamp.from(now)
        )).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("5. SigRiskAssessmentItem: Validación estricta de cálculo (risk_score = P * S), rangos y bandas")
    void verifiesRiskAssessmentItemFormulaAndBandChecks() {
        UUID assessmentId = UUID.randomUUID();
        Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);

        SigRiskAssessment assessment = SigRiskAssessment.create(
                assessmentId, companyId, plantId, areaId, "IPERC-CALC", "Matriz Validacion Formulas", 1, userId
        );
        assessmentRepo.save(mapper.toJpaEntity(assessment));

        // Valid item roundtrip (3 * 4 = 12 -> HIGH)
        UUID itemId1 = UUID.randomUUID();
        SigRiskAssessmentItem item = new SigRiskAssessmentItem(
                itemId1, assessmentId, 1, "Mecanizado CNC", "Torneado de ejes", true,
                "Proyección de virutas metálicas", "Lesión ocular por impacto", "Lentes de seguridad", "Guarda retráctil",
                3, 4, userId
        );
        itemRepo.save(mapper.toJpaEntity(item));

        Optional<SigRiskAssessmentItemJpaEntity> fetched = itemRepo.findById(itemId1);
        assertThat(fetched).isPresent();
        assertThat(fetched.get().getRiskScore()).isEqualTo(12);
        assertThat(fetched.get().getRiskLevel()).isEqualTo(SigRiskLevel.HIGH);

        // 1. Violation: risk_score != probability * severity (3 * 4 != 10)
        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO app.sig_risk_assessment_items (id, assessment_id, sequence_no, process_name, activity, hazard, risk, existing_controls, probability, severity, risk_score, risk_level) " +
                        "VALUES (?, ?, 2, 'Proc', 'Act', 'Haz', 'Rsk', 'Ctrl', 3, 4, 10, 'HIGH')",
                UUID.randomUUID(), assessmentId
        )).isInstanceOf(DataIntegrityViolationException.class);

        // 2. Violation: risk_level band mismatch (score = 12 but band claimed = LOW)
        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO app.sig_risk_assessment_items (id, assessment_id, sequence_no, process_name, activity, hazard, risk, existing_controls, probability, severity, risk_score, risk_level) " +
                        "VALUES (?, ?, 3, 'Proc', 'Act', 'Haz', 'Rsk', 'Ctrl', 3, 4, 12, 'LOW')",
                UUID.randomUUID(), assessmentId
        )).isInstanceOf(DataIntegrityViolationException.class);

        // 3. Violation: probability out of range 1..5 (probability = 6)
        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO app.sig_risk_assessment_items (id, assessment_id, sequence_no, process_name, activity, hazard, risk, existing_controls, probability, severity, risk_score, risk_level) " +
                        "VALUES (?, ?, 4, 'Proc', 'Act', 'Haz', 'Rsk', 'Ctrl', 6, 2, 12, 'HIGH')",
                UUID.randomUUID(), assessmentId
        )).isInstanceOf(DataIntegrityViolationException.class);

        // 4. Violation: duplicate sequence_no per assessment
        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO app.sig_risk_assessment_items (id, assessment_id, sequence_no, process_name, activity, hazard, risk, existing_controls, probability, severity, risk_score, risk_level) " +
                        "VALUES (?, ?, 1, 'Proc Dup', 'Act', 'Haz', 'Rsk', 'Ctrl', 2, 2, 4, 'LOW')",
                UUID.randomUUID(), assessmentId
        )).isInstanceOf(DataIntegrityViolationException.class);
    }

    // =========================================================================
    // 4. SigPpeDefinition & SigPpeAssignment Invariants
    // =========================================================================
    @Test
    @DisplayName("6. SigPpeDefinition: Unicidad (company, item) y replacement_days > 0")
    void verifiesPpeDefinitionConstraints() {
        UUID defId = UUID.randomUUID();
        Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);

        SigPpeDefinition def = SigPpeDefinition.create(defId, companyId, itemId, 90, true, true);
        ppeDefRepo.save(mapper.toJpaEntity(def));

        Optional<SigPpeDefinitionJpaEntity> fetched = ppeDefRepo.findById(defId);
        assertThat(fetched).isPresent();
        assertThat(fetched.get().getReplacementDays()).isEqualTo(90);

        // Duplicate (company_id, item_id) fails
        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO app.sig_ppe_definitions (id, company_id, item_id, replacement_days, requires_return, active) " +
                        "VALUES (?, ?, ?, 60, false, true)",
                UUID.randomUUID(), companyId, itemId
        )).isInstanceOf(DataIntegrityViolationException.class);

        // Non-positive replacement days (replacement_days <= 0) fails
        UUID otherItemId = UUID.randomUUID();
        jdbcTemplate.update(
                "INSERT INTO app.items (id, company_id, code, name, item_type, unit_of_measure, active, created_at, updated_at) " +
                        "VALUES (?, ?, 'ITM-BAD-DAYS', 'Casco', 'CONSUMABLE', 'UND', true, ?, ?)",
                otherItemId, companyId, Timestamp.from(now), Timestamp.from(now)
        );

        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO app.sig_ppe_definitions (id, company_id, item_id, replacement_days, requires_return, active) " +
                        "VALUES (?, ?, ?, 0, false, true)",
                UUID.randomUUID(), companyId, otherItemId
        )).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("7. SigPpeAssignment: warehouse_movement_id obligatorio y único, cantidad > 0, estado no permite EXPIRED")
    void verifiesPpeAssignmentConstraints() {
        UUID defId = UUID.randomUUID();
        Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);

        SigPpeDefinition def = SigPpeDefinition.create(defId, companyId, itemId, 60, true, true);
        ppeDefRepo.save(mapper.toJpaEntity(def));

        UUID assignId = UUID.randomUUID();
        SigPpeAssignment assignment = SigPpeAssignment.create(
                assignId, companyId, workerId, itemId, 2, now, LocalDate.now().plusDays(60), userId, movementId, "Entrega de dotación trimestral"
        );
        ppeAssignRepo.save(mapper.toJpaEntity(assignment, defId));

        Optional<SigPpeAssignmentJpaEntity> fetched = ppeAssignRepo.findById(assignId);
        assertThat(fetched).isPresent();
        assertThat(fetched.get().getStatus()).isEqualTo(SigPpeAssignmentStatus.ACTIVE);
        assertThat(fetched.get().getWarehouseMovementId()).isEqualTo(movementId);

        // 1. Violation: duplicate warehouse_movement_id
        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO app.sig_ppe_assignments (id, company_id, worker_id, ppe_definition_id, item_id, warehouse_movement_id, quantity, delivered_at, delivered_by_user_id, status) " +
                        "VALUES (?, ?, ?, ?, ?, ?, 1, ?, ?, 'ACTIVE')",
                UUID.randomUUID(), companyId, workerId, defId, itemId, movementId, Timestamp.from(now), userId
        )).isInstanceOf(DataIntegrityViolationException.class);

        // 2. Violation: NULL warehouse_movement_id
        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO app.sig_ppe_assignments (id, company_id, worker_id, ppe_definition_id, item_id, warehouse_movement_id, quantity, delivered_at, delivered_by_user_id, status) " +
                        "VALUES (?, ?, ?, ?, ?, NULL, 1, ?, ?, 'ACTIVE')",
                UUID.randomUUID(), companyId, workerId, defId, itemId, Timestamp.from(now), userId
        )).isInstanceOf(DataIntegrityViolationException.class);

        // 3. Violation: quantity <= 0
        UUID otherMovementId = UUID.randomUUID();
        jdbcTemplate.update(
                "INSERT INTO app.inventory_movements (id, company_id, plant_id, movement_number, movement_type, status, performed_by_user_id, occurred_at, created_at) " +
                        "VALUES (?, ?, ?, 'MOV-QTY-ERR', 'ISSUE', 'POSTED', ?, ?, ?)",
                otherMovementId, companyId, plantId, userId, Timestamp.from(now), Timestamp.from(now)
        );

        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO app.sig_ppe_assignments (id, company_id, worker_id, ppe_definition_id, item_id, warehouse_movement_id, quantity, delivered_at, delivered_by_user_id, status) " +
                        "VALUES (?, ?, ?, ?, ?, ?, 0, ?, ?, 'ACTIVE')",
                UUID.randomUUID(), companyId, workerId, defId, itemId, otherMovementId, Timestamp.from(now), userId
        )).isInstanceOf(DataIntegrityViolationException.class);

        // 4. Violation: Status EXPIRED rejected at DB level (EXPIRED is dynamic in domain only)
        UUID otherMovementId2 = UUID.randomUUID();
        jdbcTemplate.update(
                "INSERT INTO app.inventory_movements (id, company_id, plant_id, movement_number, movement_type, status, performed_by_user_id, occurred_at, created_at) " +
                        "VALUES (?, ?, ?, 'MOV-EXP-ERR', 'ISSUE', 'POSTED', ?, ?, ?)",
                otherMovementId2, companyId, plantId, userId, Timestamp.from(now), Timestamp.from(now)
        );

        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO app.sig_ppe_assignments (id, company_id, worker_id, ppe_definition_id, item_id, warehouse_movement_id, quantity, delivered_at, delivered_by_user_id, status) " +
                        "VALUES (?, ?, ?, ?, ?, ?, 1, ?, ?, 'EXPIRED')",
                UUID.randomUUID(), companyId, workerId, defId, itemId, otherMovementId2, Timestamp.from(now), userId
        )).isInstanceOf(DataIntegrityViolationException.class);
    }

    // =========================================================================
    // 5. SigWasteType & SigWasteRecord Invariants
    // =========================================================================
    @Test
    @DisplayName("8. SigWasteType & SigWasteRecord: CRUD roundtrip y restricciones terminales (DISPOSED, CANCELLED)")
    void verifiesWasteTypeAndRecordConstraints() {
        UUID typeId = UUID.randomUUID();
        Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);

        SigWasteType wasteType = SigWasteType.create(typeId, companyId, "RES-VIR-ACEI", "Viruta metálica con refrigerante", true, "KG", true);
        wasteTypeRepo.save(mapper.toJpaEntity(wasteType));

        Optional<SigWasteTypeJpaEntity> fetchedType = wasteTypeRepo.findById(typeId);
        assertThat(fetchedType).isPresent();
        assertThat(fetchedType.get().getCode()).isEqualTo("RES-VIR-ACEI");
        assertThat(fetchedType.get().isHazardous()).isTrue();

        // Duplicate code per company fails
        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO app.sig_waste_types (id, company_id, code, name, hazardous, unit_of_measure) " +
                        "VALUES (?, ?, 'RES-VIR-ACEI', 'Viruta duplicada', true, 'KG')",
                UUID.randomUUID(), companyId
        )).isInstanceOf(DataIntegrityViolationException.class);

        // Valid waste record roundtrip (GENERATED)
        UUID recordId = UUID.randomUUID();
        SigWasteRecord record = SigWasteRecord.create(
                recordId, companyId, plantId, areaId, typeId, BigDecimal.valueOf(45.500), now, userId, "Turno mañana"
        );
        wasteRecordRepo.save(mapper.toJpaEntity(record));

        Optional<SigWasteRecordJpaEntity> fetchedRecord = wasteRecordRepo.findById(recordId);
        assertThat(fetchedRecord).isPresent();
        assertThat(fetchedRecord.get().getQuantity()).isEqualByComparingTo(BigDecimal.valueOf(45.500));
        assertThat(fetchedRecord.get().getStatus()).isEqualTo(SigWasteStatus.GENERATED);

        // Negative check: quantity <= 0 fails
        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO app.sig_waste_records (id, company_id, plant_id, waste_type_id, quantity, recorded_at, recorded_by_user_id, status) " +
                        "VALUES (?, ?, ?, ?, -5.0, ?, ?, 'GENERATED')",
                UUID.randomUUID(), companyId, plantId, typeId, Timestamp.from(now), userId
        )).isInstanceOf(DataIntegrityViolationException.class);

        // Negative check: DISPOSED without disposed_at / disposed_by fails
        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO app.sig_waste_records (id, company_id, plant_id, waste_type_id, quantity, recorded_at, recorded_by_user_id, status) " +
                        "VALUES (?, ?, ?, ?, 10.0, ?, ?, 'DISPOSED')",
                UUID.randomUUID(), companyId, plantId, typeId, Timestamp.from(now), userId
        )).isInstanceOf(DataIntegrityViolationException.class);

        // Negative check: CANCELLED without cancellation_reason / cancelled_at / cancelled_by fails
        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO app.sig_waste_records (id, company_id, plant_id, waste_type_id, quantity, recorded_at, recorded_by_user_id, status) " +
                        "VALUES (?, ?, ?, ?, 10.0, ?, ?, 'CANCELLED')",
                UUID.randomUUID(), companyId, plantId, typeId, Timestamp.from(now), userId
        )).isInstanceOf(DataIntegrityViolationException.class);
    }

    // =========================================================================
    // 6. ON DELETE RESTRICT on Master References
    // =========================================================================
    @Test
    @DisplayName("9. ON DELETE RESTRICT protege integridad referencial contra eliminaciones de maestros")
    void verifiesOnDeleteRestrictEnforcement() {
        UUID eventId = UUID.randomUUID();
        Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);

        SigEvent domainEvent = SigEvent.create(
                eventId, companyId, plantId, areaId, workstationId, machineId, workerId,
                userId, SigEventType.INCIDENT, SigSeverity.LOW, now, now,
                "Evento Restrict Test", "Descripcion", null
        );
        eventRepo.save(mapper.toJpaEntity(domainEvent));

        // Attempting to delete the company referenced by sig_events must fail
        assertThatThrownBy(() -> jdbcTemplate.update("DELETE FROM app.companies WHERE id = ?", companyId))
                .isInstanceOf(DataIntegrityViolationException.class);

        // Attempting to delete the plant referenced by sig_events must fail
        assertThatThrownBy(() -> jdbcTemplate.update("DELETE FROM app.plants WHERE id = ?", plantId))
                .isInstanceOf(DataIntegrityViolationException.class);

        // Attempting to delete the user referenced by sig_events must fail
        assertThatThrownBy(() -> jdbcTemplate.update("DELETE FROM app.users WHERE id = ?", userId))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
