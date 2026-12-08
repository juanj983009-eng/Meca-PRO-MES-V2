package com.mecapro.mes.audit;

import com.mecapro.mes.audit.application.AuditMetadata;
import com.mecapro.mes.audit.application.AuditService;
import com.mecapro.mes.audit.domain.AuditAction;
import com.mecapro.mes.audit.domain.AuditLog;
import com.mecapro.mes.audit.infrastructure.AuditLogRepository;
import com.mecapro.mes.infrastructure.PostgresContainerBase;
import com.mecapro.mes.organization.domain.Company;
import com.mecapro.mes.organization.domain.Plant;
import com.mecapro.mes.organization.domain.PlantStatus;
import com.mecapro.mes.organization.infrastructure.CompanyRepository;
import com.mecapro.mes.organization.infrastructure.PlantRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Fase 11 — AuditService Transactional & V11 Append-Only Integration Tests")
class AuditServiceIT extends PostgresContainerBase {

    @Autowired
    private AuditService auditService;

    @Autowired
    private AuditLogRepository auditLogRepository;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private PlantRepository plantRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private Company company;
    private Plant plant;

    @BeforeEach
    void setUp() {
        String suffix = UUID.randomUUID().toString().substring(0, 6);
        Instant now = Instant.now();
        company = companyRepository.save(new Company(
                UUID.randomUUID(), "AUD-" + suffix, "Audit Co " + suffix, "TAX-AUD-" + suffix, true, now, now
        ));
        plant = plantRepository.save(new Plant(
                UUID.randomUUID(), company, "PL-AUD-" + suffix, "Planta Audit", "Desc", "Loc", PlantStatus.ACTIVA, now, now
        ));
    }

    @Test
    @DisplayName("Records audit log with template summary and structured metadata without free text or secrets")
    void recordsStructuredAuditEventsWithoutFreeTextOrSecrets() {
        UUID entityId = UUID.randomUUID();
        UUID assignmentId = UUID.randomUUID();

        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        tx.executeWithoutResult(status -> {
            auditService.record(
                    company.getId(),
                    plant.getId(),
                    null,
                    "admin.demo",
                    AuditAction.MACHINE_TRANSFERRED,
                    "Machine",
                    entityId,
                    AuditMetadata.forMachineTransfer(assignmentId, "VF2YT-01", "EST-CNC-014", "EST-CNC-015")
            );
            auditService.record(
                    company.getId(),
                    null,
                    null,
                    "admin.demo",
                    AuditAction.DEVICE_PROVISIONED,
                    "Device",
                    UUID.randomUUID(),
                    AuditMetadata.forDeviceCredential("TAB-017")
            );
            auditService.record(
                    company.getId(),
                    null,
                    null,
                    "admin.demo",
                    AuditAction.USER_CREATED,
                    "User",
                    UUID.randomUUID(),
                    AuditMetadata.forUserCreated("calidad.ana", List.of("CALIDAD"))
            );
        });

        List<AuditLog> logs = auditLogRepository.findByCompanyIdOrderByOccurredAtDesc(company.getId());
        assertThat(logs).hasSize(3);

        AuditLog transferLog = logs.stream()
                .filter(l -> l.getAction() == AuditAction.MACHINE_TRANSFERRED)
                .findFirst()
                .orElseThrow();
        assertThat(transferLog.getSummary()).isEqualTo("Traslado de máquina VF2YT-01 de EST-CNC-014 a EST-CNC-015");
        assertThat(transferLog.getMetadataJson())
                .containsEntry("assignmentId", assignmentId.toString())
                .containsEntry("machineCode", "VF2YT-01")
                .doesNotContainKey("reason");

        AuditLog deviceLog = logs.stream()
                .filter(l -> l.getAction() == AuditAction.DEVICE_PROVISIONED)
                .findFirst()
                .orElseThrow();
        assertThat(deviceLog.getMetadataJson()).containsOnlyKeys("deviceCode");
        assertThat(deviceLog.getSummary()).doesNotContain("token", "secret", "password");
    }

    @Test
    @DisplayName("Business transaction rollback reverts audit log atomically (0 rows persisted)")
    void rollbackRevertsAuditLogAtomically() {
        TransactionTemplate tx = new TransactionTemplate(transactionManager);

        assertThatThrownBy(() -> tx.executeWithoutResult(status -> {
            auditService.record(
                    company.getId(),
                    plant.getId(),
                    null,
                    "admin.demo",
                    AuditAction.PLANT_CREATED,
                    "Plant",
                    plant.getId(),
                    AuditMetadata.forResourceCode(plant.getCode())
            );
            throw new IllegalStateException("Simulated business failure");
        })).isInstanceOf(IllegalStateException.class);

        List<AuditLog> logs = auditLogRepository.findByCompanyIdOrderByOccurredAtDesc(company.getId());
        assertThat(logs).isEmpty();
    }

    @Test
    @DisplayName("V11 PostgreSQL trigger rejects UPDATE and DELETE on app.audit_logs")
    void postgresTriggerRejectsUpdateAndDelete() {
        UUID entityId = UUID.randomUUID();
        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        UUID logId = tx.execute(status -> auditService.record(
                company.getId(),
                plant.getId(),
                null,
                "admin.demo",
                AuditAction.MACHINE_CREATED,
                "Machine",
                entityId,
                AuditMetadata.forResourceCode("MC-01")
        ).getId());

        assertThat(logId).isNotNull();

        assertThatThrownBy(() -> jdbcTemplate.update(
                "UPDATE app.audit_logs SET summary = 'tampered' WHERE id = ?",
                logId
        ))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("audit_logs is append-only");

        assertThatThrownBy(() -> jdbcTemplate.update(
                "DELETE FROM app.audit_logs WHERE id = ?",
                logId
        ))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("audit_logs is append-only");

        assertThat(auditLogRepository.findByCompanyIdOrderByOccurredAtDesc(company.getId())).hasSize(1);
    }

    @Test
    @DisplayName("Calling save on an existing AuditLog ID does not alter the persisted record")
    void saveOnExistingIdDoesNotAlterPersistedRecord() {
        UUID entityId = UUID.randomUUID();
        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        AuditLog original = tx.execute(status -> auditService.record(
                company.getId(),
                plant.getId(),
                null,
                "admin.demo",
                AuditAction.MACHINE_CREATED,
                "Machine",
                entityId,
                AuditMetadata.forResourceCode("MC-02")
        ));

        assertThat(original).isNotNull();
        AuditLog tamperedAttempt = new AuditLog(
                original.getId(),
                original.getCompanyId(),
                original.getPlantId(),
                original.getActorUserId(),
                original.getActorUsername(),
                original.getAction(),
                original.getEntityType(),
                original.getEntityId(),
                "Tampered summary attempt",
                original.getMetadataJson(),
                original.getOccurredAt()
        );

        tx.executeWithoutResult(status -> auditLogRepository.save(tamperedAttempt));

        List<AuditLog> persisted = auditLogRepository.findByCompanyIdOrderByOccurredAtDesc(company.getId());
        assertThat(persisted).hasSize(1);
        assertThat(persisted.get(0).getSummary()).isEqualTo("Creación de máquina MC-02");
    }
}
