package com.mecapro.mes.sig.application;

import com.mecapro.mes.identity.infrastructure.UserRepository;
import com.mecapro.mes.organization.domain.Area;
import com.mecapro.mes.organization.domain.Plant;
import com.mecapro.mes.organization.infrastructure.AreaRepository;
import com.mecapro.mes.organization.infrastructure.CompanyRepository;
import com.mecapro.mes.organization.infrastructure.PlantRepository;
import com.mecapro.mes.sig.application.command.AddRiskAssessmentItemCommand;
import com.mecapro.mes.sig.application.command.CreateRiskAssessmentCommand;
import com.mecapro.mes.sig.application.dto.SigRiskAssessmentDto;
import com.mecapro.mes.sig.application.dto.SigRiskAssessmentItemDto;
import com.mecapro.mes.sig.application.exception.SigConflictException;
import com.mecapro.mes.sig.application.exception.SigResourceNotFoundException;
import com.mecapro.mes.sig.application.exception.SigValidationException;
import com.mecapro.mes.sig.domain.SigRiskAssessment;
import com.mecapro.mes.sig.domain.SigRiskAssessmentItem;
import com.mecapro.mes.sig.domain.SigRiskAssessmentStatus;
import com.mecapro.mes.sig.infrastructure.persistence.SigPersistenceMapper;
import com.mecapro.mes.sig.infrastructure.persistence.SigRiskAssessmentItemJpaEntity;
import com.mecapro.mes.sig.infrastructure.persistence.SigRiskAssessmentItemJpaRepository;
import com.mecapro.mes.sig.infrastructure.persistence.SigRiskAssessmentJpaEntity;
import com.mecapro.mes.sig.infrastructure.persistence.SigRiskAssessmentJpaRepository;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Service
@Transactional
public class SigRiskAssessmentApplicationService {

    private final SigRiskAssessmentJpaRepository assessmentRepository;
    private final SigRiskAssessmentItemJpaRepository itemRepository;
    private final SigPersistenceMapper mapper;
    private final CompanyRepository companyRepository;
    private final PlantRepository plantRepository;
    private final AreaRepository areaRepository;
    private final UserRepository userRepository;
    private final Clock clock;

    public SigRiskAssessmentApplicationService(
            SigRiskAssessmentJpaRepository assessmentRepository,
            SigRiskAssessmentItemJpaRepository itemRepository,
            SigPersistenceMapper mapper,
            CompanyRepository companyRepository,
            PlantRepository plantRepository,
            AreaRepository areaRepository,
            UserRepository userRepository,
            Clock clock
    ) {
        this.assessmentRepository = Objects.requireNonNull(assessmentRepository, "assessmentRepository must not be null");
        this.itemRepository = Objects.requireNonNull(itemRepository, "itemRepository must not be null");
        this.mapper = Objects.requireNonNull(mapper, "mapper must not be null");
        this.companyRepository = Objects.requireNonNull(companyRepository, "companyRepository must not be null");
        this.plantRepository = Objects.requireNonNull(plantRepository, "plantRepository must not be null");
        this.areaRepository = Objects.requireNonNull(areaRepository, "areaRepository must not be null");
        this.userRepository = Objects.requireNonNull(userRepository, "userRepository must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    public SigRiskAssessmentDto createRiskAssessment(CreateRiskAssessmentCommand cmd) {
        Objects.requireNonNull(cmd, "command must not be null");

        // 1. Company existence
        if (!companyRepository.existsById(cmd.companyId())) {
            throw new SigResourceNotFoundException("Company not found: " + cmd.companyId());
        }

        // 2. Plant existence & company consistency
        Plant plant = plantRepository.findById(cmd.plantId())
                .orElseThrow(() -> new SigResourceNotFoundException("Plant not found: " + cmd.plantId()));
        if (!plant.getCompany().getId().equals(cmd.companyId())) {
            throw new SigValidationException("Plant " + cmd.plantId() + " does not belong to company " + cmd.companyId());
        }

        // 3. Area existence & plant consistency (if provided)
        if (cmd.areaId() != null) {
            Area area = areaRepository.findById(cmd.areaId())
                    .orElseThrow(() -> new SigResourceNotFoundException("Area not found: " + cmd.areaId()));
            if (!area.getPlant().getId().equals(cmd.plantId())) {
                throw new SigValidationException("Area " + cmd.areaId() + " does not belong to plant " + cmd.plantId());
            }
        }

        // 4. Creator existence
        userRepository.findById(cmd.createdByUserId())
                .orElseThrow(() -> new SigResourceNotFoundException("User not found: " + cmd.createdByUserId()));

        // 5. Initial revision is 1, status is DRAFT
        UUID id = UUID.randomUUID();
        SigRiskAssessment assessment = SigRiskAssessment.create(
                id,
                cmd.companyId(),
                cmd.plantId(),
                cmd.areaId(),
                cmd.code(),
                cmd.name(),
                1,
                cmd.createdByUserId()
        );

        Instant now = Instant.now(clock);
        SigRiskAssessmentJpaEntity entity = mapper.toJpaEntity(assessment, now, now, null);
        entity = assessmentRepository.save(entity);
        return SigRiskAssessmentDto.fromDomain(mapper.toDomain(entity));
    }

    public SigRiskAssessmentItemDto addRiskAssessmentItem(AddRiskAssessmentItemCommand cmd) {
        Objects.requireNonNull(cmd, "command must not be null");

        SigRiskAssessmentJpaEntity assessmentEntity = assessmentRepository.findById(cmd.assessmentId())
                .orElseThrow(() -> new SigResourceNotFoundException("Risk assessment not found: " + cmd.assessmentId()));

        if (assessmentEntity.getStatus() != SigRiskAssessmentStatus.DRAFT) {
            throw new SigConflictException("Cannot add item to assessment in status: " + assessmentEntity.getStatus());
        }

        if (cmd.responsibleUserId() != null) {
            userRepository.findById(cmd.responsibleUserId())
                    .orElseThrow(() -> new SigResourceNotFoundException("Responsible user not found: " + cmd.responsibleUserId()));
        }

        List<SigRiskAssessmentItemJpaEntity> existingItems = itemRepository.findByAssessmentIdOrderBySequenceNoAsc(cmd.assessmentId());
        int nextSeq = existingItems.isEmpty() ? 1 : existingItems.stream().mapToInt(SigRiskAssessmentItemJpaEntity::getSequenceNo).max().orElse(0) + 1;

        UUID itemId = UUID.randomUUID();
        SigRiskAssessmentItem item = SigRiskAssessmentItem.create(
                itemId,
                cmd.assessmentId(),
                nextSeq,
                cmd.processName(),
                cmd.activity(),
                cmd.routine(),
                cmd.hazard(),
                cmd.risk(),
                cmd.existingControls(),
                cmd.proposedControls(),
                cmd.probability(),
                cmd.severity(),
                cmd.responsibleUserId()
        );

        Instant now = Instant.now(clock);
        SigRiskAssessmentItemJpaEntity entity = mapper.toJpaEntity(item, now, now, null);
        entity = itemRepository.save(entity);
        return SigRiskAssessmentItemDto.fromDomain(mapper.toDomain(entity));
    }

    public SigRiskAssessmentDto createRevision(UUID activeAssessmentId, UUID actorUserId) {
        Objects.requireNonNull(activeAssessmentId, "activeAssessmentId must not be null");
        Objects.requireNonNull(actorUserId, "actorUserId must not be null");

        userRepository.findById(actorUserId)
                .orElseThrow(() -> new SigResourceNotFoundException("User not found: " + actorUserId));

        SigRiskAssessmentJpaEntity activeEntity = assessmentRepository.findById(activeAssessmentId)
                .orElseThrow(() -> new SigResourceNotFoundException("Risk assessment not found: " + activeAssessmentId));

        SigRiskAssessment activeDomain = mapper.toDomain(activeEntity);
        if (activeDomain.getStatus() != SigRiskAssessmentStatus.ACTIVE) {
            throw new SigConflictException("Can only create revision from ACTIVE assessment. Current status: " + activeDomain.getStatus());
        }

        UUID newDraftId = UUID.randomUUID();
        SigRiskAssessment newDraft = SigRiskAssessment.create(
                newDraftId,
                activeDomain.getCompanyId(),
                activeDomain.getPlantId(),
                activeDomain.getAreaId(),
                activeDomain.getCode(),
                activeDomain.getName(),
                activeDomain.getRevisionNumber() + 1,
                actorUserId
        );

        Instant now = Instant.now(clock);
        SigRiskAssessmentJpaEntity newDraftEntity = mapper.toJpaEntity(newDraft, now, now, null);
        newDraftEntity = assessmentRepository.save(newDraftEntity);

        List<SigRiskAssessmentItemJpaEntity> oldItems = itemRepository.findByAssessmentIdOrderBySequenceNoAsc(activeAssessmentId);
        for (SigRiskAssessmentItemJpaEntity oldItemEntity : oldItems) {
            SigRiskAssessmentItem oldItem = mapper.toDomain(oldItemEntity);
            SigRiskAssessmentItem newItem = SigRiskAssessmentItem.create(
                    UUID.randomUUID(),
                    newDraftId,
                    oldItem.getSequenceNo(),
                    oldItem.getProcessName(),
                    oldItem.getActivity(),
                    oldItem.isRoutine(),
                    oldItem.getHazard(),
                    oldItem.getRisk(),
                    oldItem.getExistingControls(),
                    oldItem.getProposedControls(),
                    oldItem.getProbability(),
                    oldItem.getSeverity(),
                    oldItem.getResponsibleUserId()
            );
            itemRepository.save(mapper.toJpaEntity(newItem, now, now, null));
        }

        return SigRiskAssessmentDto.fromDomain(mapper.toDomain(newDraftEntity));
    }

    public SigRiskAssessmentDto activateRiskAssessment(UUID assessmentId, UUID actorUserId, LocalDate effectiveFrom) {
        Objects.requireNonNull(assessmentId, "assessmentId must not be null");
        Objects.requireNonNull(actorUserId, "actorUserId must not be null");
        Objects.requireNonNull(effectiveFrom, "effectiveFrom must not be null");

        userRepository.findById(actorUserId)
                .orElseThrow(() -> new SigResourceNotFoundException("User not found: " + actorUserId));

        SigRiskAssessmentJpaEntity draftEntity = assessmentRepository.findByIdForUpdate(assessmentId)
                .orElseThrow(() -> new SigResourceNotFoundException("Risk assessment not found: " + assessmentId));

        SigRiskAssessment draft = mapper.toDomain(draftEntity);
        if (draft.getStatus() != SigRiskAssessmentStatus.DRAFT) {
            throw new SigConflictException("Can only activate DRAFT assessment. Current status: " + draft.getStatus());
        }

        Optional<SigRiskAssessmentJpaEntity> activeOpt = assessmentRepository.findActiveByLogicalIdentity(
                draft.getCompanyId(),
                draft.getPlantId(),
                draft.getAreaId(),
                draft.getCode()
        );

        Instant now = Instant.now(clock);
        try {
            if (activeOpt.isPresent()) {
                SigRiskAssessmentJpaEntity oldActiveEntity = activeOpt.get();
                if (!oldActiveEntity.getId().equals(draftEntity.getId())) {
                    SigRiskAssessment oldActive = mapper.toDomain(oldActiveEntity);
                    oldActive.supersede();
                    SigRiskAssessmentJpaEntity supersededEntity = mapper.toJpaEntity(
                            oldActive, oldActiveEntity.getCreatedAt(), now, oldActiveEntity.getVersion()
                    );
                    assessmentRepository.saveAndFlush(supersededEntity);
                }
            }

            draft.activate(actorUserId, effectiveFrom, now);
            SigRiskAssessmentJpaEntity activatedEntity = mapper.toJpaEntity(
                    draft, draftEntity.getCreatedAt(), now, draftEntity.getVersion()
            );
            activatedEntity = assessmentRepository.saveAndFlush(activatedEntity);
            return SigRiskAssessmentDto.fromDomain(mapper.toDomain(activatedEntity));
        } catch (DataIntegrityViolationException | ConcurrencyFailureException e) {
            throw new SigConflictException("Concurrent activation conflict: an active assessment already exists for this scope and code", e);
        }
    }

    public SigRiskAssessmentDto archiveRiskAssessment(UUID assessmentId) {
        Objects.requireNonNull(assessmentId, "assessmentId must not be null");

        SigRiskAssessmentJpaEntity entity = assessmentRepository.findByIdForUpdate(assessmentId)
                .orElseThrow(() -> new SigResourceNotFoundException("Risk assessment not found: " + assessmentId));

        SigRiskAssessment domain = mapper.toDomain(entity);
        domain.archive();

        Instant now = Instant.now(clock);
        SigRiskAssessmentJpaEntity updated = mapper.toJpaEntity(domain, entity.getCreatedAt(), now, entity.getVersion());
        updated = assessmentRepository.save(updated);
        return SigRiskAssessmentDto.fromDomain(mapper.toDomain(updated));
    }

    @Transactional(readOnly = true)
    public SigRiskAssessmentDto getAssessment(UUID id) {
        Objects.requireNonNull(id, "id must not be null");
        return assessmentRepository.findById(id)
                .map(mapper::toDomain)
                .map(SigRiskAssessmentDto::fromDomain)
                .orElseThrow(() -> new SigResourceNotFoundException("Risk assessment not found: " + id));
    }

    @Transactional(readOnly = true)
    public Optional<SigRiskAssessmentDto> getActiveAssessment(UUID companyId, UUID plantId, UUID areaId, String code) {
        Objects.requireNonNull(companyId, "companyId must not be null");
        Objects.requireNonNull(plantId, "plantId must not be null");
        Objects.requireNonNull(code, "code must not be null");
        return assessmentRepository.findActiveByLogicalIdentity(companyId, plantId, areaId, code.trim())
                .map(mapper::toDomain)
                .map(SigRiskAssessmentDto::fromDomain);
    }

    @Transactional(readOnly = true)
    public List<SigRiskAssessmentDto> listAssessmentsByPlant(UUID companyId, UUID plantId) {
        Objects.requireNonNull(companyId, "companyId must not be null");
        Objects.requireNonNull(plantId, "plantId must not be null");
        return assessmentRepository.findByCompanyIdAndPlantId(companyId, plantId).stream()
                .map(mapper::toDomain)
                .map(SigRiskAssessmentDto::fromDomain)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<SigRiskAssessmentDto> listAssessmentsByCompany(UUID companyId) {
        Objects.requireNonNull(companyId, "companyId must not be null");
        return assessmentRepository.findByCompanyId(companyId).stream()
                .map(mapper::toDomain)
                .map(SigRiskAssessmentDto::fromDomain)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<SigRiskAssessmentDto> listAssessmentsByArea(UUID areaId) {
        Objects.requireNonNull(areaId, "areaId must not be null");
        return assessmentRepository.findByAreaId(areaId).stream()
                .map(mapper::toDomain)
                .map(SigRiskAssessmentDto::fromDomain)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<SigRiskAssessmentItemDto> listItems(UUID assessmentId) {
        Objects.requireNonNull(assessmentId, "assessmentId must not be null");
        return itemRepository.findByAssessmentIdOrderBySequenceNoAsc(assessmentId).stream()
                .map(mapper::toDomain)
                .map(SigRiskAssessmentItemDto::fromDomain)
                .toList();
    }
}
