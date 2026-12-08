package com.mecapro.mes.sig.application;

import com.mecapro.mes.infrastructure.PostgresContainerBase;
import com.mecapro.mes.sig.application.command.AddRiskAssessmentItemCommand;
import com.mecapro.mes.sig.application.command.CreateRiskAssessmentCommand;
import com.mecapro.mes.sig.application.dto.SigRiskAssessmentDto;
import com.mecapro.mes.sig.domain.SigRiskAssessmentStatus;
import com.mecapro.mes.sig.infrastructure.persistence.SigRiskAssessmentJpaEntity;
import com.mecapro.mes.sig.infrastructure.persistence.SigRiskAssessmentJpaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Fase 9 — SIG: IPERC Activation & Atomic Supersede Integration Test")
class SigRiskAssessmentActivationIT extends PostgresContainerBase {

    @Autowired
    private SigRiskAssessmentApplicationService assessmentService;

    @Autowired
    private SigRiskAssessmentJpaRepository assessmentRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private UUID companyId;
    private UUID plantId;
    private UUID areaId;
    private UUID userId;

    @BeforeEach
    void setUpTestData() {
        companyId = UUID.randomUUID();
        plantId = UUID.randomUUID();
        areaId = UUID.randomUUID();
        userId = UUID.randomUUID();

        Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);

        // 1. Company
        jdbcTemplate.update(
                "INSERT INTO app.companies (id, code, name, active, created_at, updated_at) VALUES (?, ?, ?, true, ?, ?)",
                companyId, "CMP-" + companyId.toString().substring(0, 8), "IPERC Test Co", Timestamp.from(now), Timestamp.from(now)
        );

        // 2. Plant
        jdbcTemplate.update(
                "INSERT INTO app.plants (id, company_id, code, name, status, created_at, updated_at) VALUES (?, ?, ?, ?, 'ACTIVA', ?, ?)",
                plantId, companyId, "PL-" + plantId.toString().substring(0, 8), "IPERC Plant", Timestamp.from(now), Timestamp.from(now)
        );

        // 3. Area
        jdbcTemplate.update(
                "INSERT INTO app.areas (id, plant_id, code, name, area_type, status, created_at, updated_at) VALUES (?, ?, ?, ?, 'MECANIZADO', 'ACTIVA', ?, ?)",
                areaId, plantId, "AR-" + areaId.toString().substring(0, 8), "Mecanizado Area", Timestamp.from(now), Timestamp.from(now)
        );

        // 4. User
        jdbcTemplate.update(
                "INSERT INTO app.users (id, company_id, username, password_hash, status, created_at, updated_at) " +
                        "VALUES (?, ?, ?, 'pwd_dummy', 'ACTIVE', ?, ?)",
                userId, companyId, "usr." + userId.toString().substring(0, 8), Timestamp.from(now), Timestamp.from(now)
        );
    }

    @Test
    @DisplayName("Activating revision 2 atomically supersedes revision 1, leaving exactly one ACTIVE assessment")
    void activateRiskAssessment_atomicSupersedeAndSingleActive() {
        String code = "IPERC-MECA-001";

        // Step 1: Create revision 1 DRAFT
        CreateRiskAssessmentCommand cmd1 = new CreateRiskAssessmentCommand(
                companyId, plantId, areaId, code, "Matriz Mecanizado 2026", userId
        );
        SigRiskAssessmentDto rev1Draft = assessmentService.createRiskAssessment(cmd1);
        assertThat(rev1Draft.revisionNumber()).isEqualTo(1);
        assertThat(rev1Draft.status()).isEqualTo(SigRiskAssessmentStatus.DRAFT);

        // Add item to rev 1
        assessmentService.addRiskAssessmentItem(new AddRiskAssessmentItemCommand(
                rev1Draft.id(), "Torneado", "Desbaste", true, "Viruta caliente",
                "Quemadura", "EPP guantes", "Extractor de viruta", 2, 3, userId
        ));

        // Step 2: Activate revision 1
        LocalDate eff1 = LocalDate.of(2026, 1, 1);
        SigRiskAssessmentDto rev1Active = assessmentService.activateRiskAssessment(rev1Draft.id(), userId, eff1);
        assertThat(rev1Active.status()).isEqualTo(SigRiskAssessmentStatus.ACTIVE);

        // Verify Rev 1 is the active assessment in DB
        Optional<SigRiskAssessmentJpaEntity> active1Opt = assessmentRepository.findActiveByLogicalIdentity(companyId, plantId, areaId, code);
        assertThat(active1Opt).isPresent();
        assertThat(active1Opt.get().getId()).isEqualTo(rev1Draft.id());

        // Step 3: Create revision 2 (clones to DRAFT revision 2)
        SigRiskAssessmentDto rev2Draft = assessmentService.createRevision(rev1Active.id(), userId);
        assertThat(rev2Draft.revisionNumber()).isEqualTo(2);
        assertThat(rev2Draft.status()).isEqualTo(SigRiskAssessmentStatus.DRAFT);

        // Add another item to rev 2
        assessmentService.addRiskAssessmentItem(new AddRiskAssessmentItemCommand(
                rev2Draft.id(), "Fresado", "Planeado", true, "Proyeccion particulas",
                "Lesion ocular", "Careta facial", null, 3, 4, userId
        ));

        // Step 4: Activate revision 2
        LocalDate eff2 = LocalDate.of(2026, 9, 22);
        SigRiskAssessmentDto rev2Active = assessmentService.activateRiskAssessment(rev2Draft.id(), userId, eff2);
        assertThat(rev2Active.status()).isEqualTo(SigRiskAssessmentStatus.ACTIVE);
        assertThat(rev2Active.revisionNumber()).isEqualTo(2);

        // Step 5: Verify Rev 1 is now SUPERSEDED
        SigRiskAssessmentJpaEntity rev1Entity = assessmentRepository.findById(rev1Draft.id()).orElseThrow();
        assertThat(rev1Entity.getStatus()).isEqualTo(SigRiskAssessmentStatus.SUPERSEDED);

        // Step 6: Verify exactly 1 ACTIVE assessment in DB for this logical identity
        Integer activeCount = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM app.sig_risk_assessments WHERE company_id = ? AND plant_id = ? AND area_id = ? AND code = ? AND status = 'ACTIVE'",
                Integer.class, companyId, plantId, areaId, code
        );
        assertThat(activeCount).isEqualTo(1);

        Optional<SigRiskAssessmentJpaEntity> currentActive = assessmentRepository.findActiveByLogicalIdentity(companyId, plantId, areaId, code);
        assertThat(currentActive).isPresent();
        assertThat(currentActive.get().getId()).isEqualTo(rev2Draft.id());
        assertThat(currentActive.get().getRevisionNumber()).isEqualTo(2);
    }
}
