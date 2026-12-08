package com.mecapro.mes.sig.application;

import com.mecapro.mes.identity.domain.User;
import com.mecapro.mes.identity.infrastructure.UserRepository;
import com.mecapro.mes.organization.domain.Company;
import com.mecapro.mes.organization.domain.Plant;
import com.mecapro.mes.organization.infrastructure.AreaRepository;
import com.mecapro.mes.organization.infrastructure.CompanyRepository;
import com.mecapro.mes.organization.infrastructure.PlantRepository;
import com.mecapro.mes.sig.application.command.AddRiskAssessmentItemCommand;
import com.mecapro.mes.sig.application.command.CreateRiskAssessmentCommand;
import com.mecapro.mes.sig.application.dto.SigRiskAssessmentDto;
import com.mecapro.mes.sig.application.dto.SigRiskAssessmentItemDto;
import com.mecapro.mes.sig.application.exception.SigConflictException;
import com.mecapro.mes.sig.domain.SigRiskAssessment;
import com.mecapro.mes.sig.domain.SigRiskAssessmentItem;
import com.mecapro.mes.sig.domain.SigRiskAssessmentStatus;
import com.mecapro.mes.sig.domain.SigRiskLevel;
import com.mecapro.mes.sig.infrastructure.persistence.SigPersistenceMapper;
import com.mecapro.mes.sig.infrastructure.persistence.SigRiskAssessmentItemJpaEntity;
import com.mecapro.mes.sig.infrastructure.persistence.SigRiskAssessmentItemJpaRepository;
import com.mecapro.mes.sig.infrastructure.persistence.SigRiskAssessmentJpaEntity;
import com.mecapro.mes.sig.infrastructure.persistence.SigRiskAssessmentJpaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SigRiskAssessmentApplicationServiceTest {

    @Mock private SigRiskAssessmentJpaRepository assessmentRepository;
    @Mock private SigRiskAssessmentItemJpaRepository itemRepository;
    @Mock private CompanyRepository companyRepository;
    @Mock private PlantRepository plantRepository;
    @Mock private AreaRepository areaRepository;
    @Mock private UserRepository userRepository;

    private final SigPersistenceMapper mapper = new SigPersistenceMapper();
    private final Instant fixedInstant = Instant.parse("2026-09-22T10:00:00Z");
    private final Clock fixedClock = Clock.fixed(fixedInstant, ZoneOffset.UTC);

    private SigRiskAssessmentApplicationService service;

    private UUID companyId;
    private UUID plantId;
    private UUID userId;

    private Company company;
    private Plant plant;
    private User user;

    @BeforeEach
    void setUp() {
        service = new SigRiskAssessmentApplicationService(
                assessmentRepository,
                itemRepository,
                mapper,
                companyRepository,
                plantRepository,
                areaRepository,
                userRepository,
                fixedClock
        );

        companyId = UUID.randomUUID();
        plantId = UUID.randomUUID();
        userId = UUID.randomUUID();

        company = new Company(companyId, "ACME", "ACME Corp", "123456789", true, fixedInstant, fixedInstant);
        plant = new Plant(plantId, company, "PL01", "Main Plant", "Desc", "Loc",
                com.mecapro.mes.organization.domain.PlantStatus.ACTIVA, fixedInstant, fixedInstant);
        user = new User(userId, company, null, "jdoe", "hash",
                com.mecapro.mes.identity.domain.UserStatus.ACTIVE, fixedInstant, fixedInstant);
    }

    @Test
    @DisplayName("createRiskAssessment creates initial draft with revisionNumber 1")
    void createRiskAssessment_success() {
        when(companyRepository.existsById(companyId)).thenReturn(true);
        when(plantRepository.findById(plantId)).thenReturn(Optional.of(plant));
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(assessmentRepository.save(any(SigRiskAssessmentJpaEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        CreateRiskAssessmentCommand cmd = new CreateRiskAssessmentCommand(
                companyId, plantId, null, "IPERC-2026-001", "Machining Matrix", userId
        );

        SigRiskAssessmentDto dto = service.createRiskAssessment(cmd);

        assertThat(dto).isNotNull();
        assertThat(dto.revisionNumber()).isEqualTo(1);
        assertThat(dto.status()).isEqualTo(SigRiskAssessmentStatus.DRAFT);
        assertThat(dto.code()).isEqualTo("IPERC-2026-001");
    }

    @Test
    @DisplayName("addRiskAssessmentItem calculates next sequence deterministically and computes risk evaluation")
    void addRiskAssessmentItem_success() {
        UUID assessmentId = UUID.randomUUID();
        SigRiskAssessment draft = SigRiskAssessment.create(
                assessmentId, companyId, plantId, null, "IPERC-01", "Matrix", 1, userId
        );
        SigRiskAssessmentJpaEntity draftEntity = mapper.toJpaEntity(draft, fixedInstant, fixedInstant, 0L);

        when(assessmentRepository.findById(assessmentId)).thenReturn(Optional.of(draftEntity));
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(itemRepository.findByAssessmentIdOrderBySequenceNoAsc(assessmentId)).thenReturn(List.of());
        when(itemRepository.save(any(SigRiskAssessmentItemJpaEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        AddRiskAssessmentItemCommand cmd = new AddRiskAssessmentItemCommand(
                assessmentId, "Milling", "Facing operation", true, "Sharp chips",
                "Eye injury", "Safety glasses", "Polycarbonate shield", 3, 4, userId
        );

        SigRiskAssessmentItemDto dto = service.addRiskAssessmentItem(cmd);

        assertThat(dto).isNotNull();
        assertThat(dto.sequenceNo()).isEqualTo(1);
        assertThat(dto.riskScore()).isEqualTo(12);
        assertThat(dto.riskLevel()).isEqualTo(SigRiskLevel.HIGH);
    }

    @Test
    @DisplayName("createRevision clones ACTIVE assessment into DRAFT with revisionNumber+1 and copies all items")
    void createRevision_success() {
        UUID activeId = UUID.randomUUID();
        SigRiskAssessment active = SigRiskAssessment.create(
                activeId, companyId, plantId, null, "IPERC-01", "Matrix", 1, userId
        );
        active.activate(userId, LocalDate.of(2026, 1, 1), fixedInstant.minusSeconds(86400));
        SigRiskAssessmentJpaEntity activeEntity = mapper.toJpaEntity(active, fixedInstant, fixedInstant, 1L);

        SigRiskAssessmentItem item1 = SigRiskAssessmentItem.create(
                UUID.randomUUID(), activeId, 1, "Milling", "Facing", true, "Chips", "Injury",
                "Glasses", null, 2, 3, userId
        );
        SigRiskAssessmentItemJpaEntity itemEntity1 = mapper.toJpaEntity(item1, fixedInstant, fixedInstant, 0L);

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(assessmentRepository.findById(activeId)).thenReturn(Optional.of(activeEntity));
        when(assessmentRepository.save(any(SigRiskAssessmentJpaEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(itemRepository.findByAssessmentIdOrderBySequenceNoAsc(activeId)).thenReturn(List.of(itemEntity1));

        SigRiskAssessmentDto newDraftDto = service.createRevision(activeId, userId);

        assertThat(newDraftDto).isNotNull();
        assertThat(newDraftDto.revisionNumber()).isEqualTo(2);
        assertThat(newDraftDto.status()).isEqualTo(SigRiskAssessmentStatus.DRAFT);

        verify(itemRepository).save(any(SigRiskAssessmentItemJpaEntity.class));
    }

    @Test
    @DisplayName("activateRiskAssessment supersedes existing ACTIVE assessment and activates draft")
    void activateRiskAssessment_success_supersedesOldActive() {
        UUID activeId = UUID.randomUUID();
        SigRiskAssessment active = SigRiskAssessment.create(
                activeId, companyId, plantId, null, "IPERC-01", "Matrix", 1, userId
        );
        active.activate(userId, LocalDate.of(2026, 1, 1), fixedInstant.minusSeconds(86400));
        SigRiskAssessmentJpaEntity activeEntity = mapper.toJpaEntity(active, fixedInstant, fixedInstant, 1L);

        UUID draftId = UUID.randomUUID();
        SigRiskAssessment draft = SigRiskAssessment.create(
                draftId, companyId, plantId, null, "IPERC-01", "Matrix", 2, userId
        );
        SigRiskAssessmentJpaEntity draftEntity = mapper.toJpaEntity(draft, fixedInstant, fixedInstant, 0L);

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(assessmentRepository.findByIdForUpdate(draftId)).thenReturn(Optional.of(draftEntity));
        when(assessmentRepository.findActiveByLogicalIdentity(companyId, plantId, null, "IPERC-01"))
                .thenReturn(Optional.of(activeEntity));
        when(assessmentRepository.saveAndFlush(any(SigRiskAssessmentJpaEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        LocalDate effectiveFrom = LocalDate.of(2026, 10, 1);
        SigRiskAssessmentDto dto = service.activateRiskAssessment(draftId, userId, effectiveFrom);

        assertThat(dto).isNotNull();
        assertThat(dto.status()).isEqualTo(SigRiskAssessmentStatus.ACTIVE);
        assertThat(dto.effectiveFrom()).isEqualTo(effectiveFrom);
        assertThat(dto.approvedByUserId()).isEqualTo(userId);
    }

    @Test
    @DisplayName("activateRiskAssessment translates DataIntegrityViolationException to SigConflictException")
    void activateRiskAssessment_dataIntegrityViolation_translatesToConflict() {
        UUID draftId = UUID.randomUUID();
        SigRiskAssessment draft = SigRiskAssessment.create(
                draftId, companyId, plantId, null, "IPERC-01", "Matrix", 2, userId
        );
        SigRiskAssessmentJpaEntity draftEntity = mapper.toJpaEntity(draft, fixedInstant, fixedInstant, 0L);

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(assessmentRepository.findByIdForUpdate(draftId)).thenReturn(Optional.of(draftEntity));
        when(assessmentRepository.findActiveByLogicalIdentity(companyId, plantId, null, "IPERC-01"))
                .thenReturn(Optional.empty());
        when(assessmentRepository.saveAndFlush(any(SigRiskAssessmentJpaEntity.class)))
                .thenThrow(new DataIntegrityViolationException("duplicate key value violates unique constraint"));

        LocalDate effectiveFrom = LocalDate.of(2026, 10, 1);
        assertThatThrownBy(() -> service.activateRiskAssessment(draftId, userId, effectiveFrom))
                .isInstanceOf(SigConflictException.class)
                .hasMessageContaining("Concurrent activation conflict");
    }

    @Test
    @DisplayName("archiveRiskAssessment archives SUPERSEDED assessment")
    void archiveRiskAssessment_success() {
        UUID supersededId = UUID.randomUUID();
        SigRiskAssessment assessment = SigRiskAssessment.create(
                supersededId, companyId, plantId, null, "IPERC-01", "Matrix", 1, userId
        );
        assessment.activate(userId, LocalDate.of(2026, 1, 1), fixedInstant.minusSeconds(86400));
        assessment.supersede();
        SigRiskAssessmentJpaEntity entity = mapper.toJpaEntity(assessment, fixedInstant, fixedInstant, 2L);

        when(assessmentRepository.findByIdForUpdate(supersededId)).thenReturn(Optional.of(entity));
        when(assessmentRepository.save(any(SigRiskAssessmentJpaEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        SigRiskAssessmentDto dto = service.archiveRiskAssessment(supersededId);

        assertThat(dto.status()).isEqualTo(SigRiskAssessmentStatus.ARCHIVED);
    }
}
