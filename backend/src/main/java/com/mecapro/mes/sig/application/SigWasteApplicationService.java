package com.mecapro.mes.sig.application;

import com.mecapro.mes.identity.infrastructure.UserRepository;
import com.mecapro.mes.organization.domain.Area;
import com.mecapro.mes.organization.domain.Plant;
import com.mecapro.mes.organization.infrastructure.AreaRepository;
import com.mecapro.mes.organization.infrastructure.CompanyRepository;
import com.mecapro.mes.organization.infrastructure.PlantRepository;
import com.mecapro.mes.sig.application.command.CreateWasteTypeCommand;
import com.mecapro.mes.sig.application.command.RecordWasteCommand;
import com.mecapro.mes.sig.application.command.UpdateWasteTypeCommand;
import com.mecapro.mes.sig.application.dto.SigWasteRecordDto;
import com.mecapro.mes.sig.application.dto.SigWasteTypeDto;
import com.mecapro.mes.sig.application.exception.SigConflictException;
import com.mecapro.mes.sig.application.exception.SigResourceNotFoundException;
import com.mecapro.mes.sig.application.exception.SigValidationException;
import com.mecapro.mes.sig.domain.SigWasteRecord;
import com.mecapro.mes.sig.domain.SigWasteStatus;
import com.mecapro.mes.sig.domain.SigWasteType;
import com.mecapro.mes.sig.infrastructure.persistence.SigPersistenceMapper;
import com.mecapro.mes.sig.infrastructure.persistence.SigWasteRecordJpaEntity;
import com.mecapro.mes.sig.infrastructure.persistence.SigWasteRecordJpaRepository;
import com.mecapro.mes.sig.infrastructure.persistence.SigWasteTypeJpaEntity;
import com.mecapro.mes.sig.infrastructure.persistence.SigWasteTypeJpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Service
@Transactional
public class SigWasteApplicationService {

    private final SigWasteTypeJpaRepository wasteTypeRepository;
    private final SigWasteRecordJpaRepository wasteRecordRepository;
    private final SigPersistenceMapper mapper;
    private final CompanyRepository companyRepository;
    private final PlantRepository plantRepository;
    private final AreaRepository areaRepository;
    private final UserRepository userRepository;
    private final Clock clock;

    public SigWasteApplicationService(
            SigWasteTypeJpaRepository wasteTypeRepository,
            SigWasteRecordJpaRepository wasteRecordRepository,
            SigPersistenceMapper mapper,
            CompanyRepository companyRepository,
            PlantRepository plantRepository,
            AreaRepository areaRepository,
            UserRepository userRepository,
            Clock clock
    ) {
        this.wasteTypeRepository = Objects.requireNonNull(wasteTypeRepository, "wasteTypeRepository must not be null");
        this.wasteRecordRepository = Objects.requireNonNull(wasteRecordRepository, "wasteRecordRepository must not be null");
        this.mapper = Objects.requireNonNull(mapper, "mapper must not be null");
        this.companyRepository = Objects.requireNonNull(companyRepository, "companyRepository must not be null");
        this.plantRepository = Objects.requireNonNull(plantRepository, "plantRepository must not be null");
        this.areaRepository = Objects.requireNonNull(areaRepository, "areaRepository must not be null");
        this.userRepository = Objects.requireNonNull(userRepository, "userRepository must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    public SigWasteTypeDto createWasteType(CreateWasteTypeCommand cmd) {
        Objects.requireNonNull(cmd, "command must not be null");

        if (!companyRepository.existsById(cmd.companyId())) {
            throw new SigResourceNotFoundException("Company not found: " + cmd.companyId());
        }

        if (wasteTypeRepository.existsByCompanyIdAndCode(cmd.companyId(), cmd.code())) {
            throw new SigConflictException("Waste type with code " + cmd.code() + " already exists for company " + cmd.companyId());
        }

        UUID id = UUID.randomUUID();
        SigWasteType wasteType = SigWasteType.create(
                id,
                cmd.companyId(),
                cmd.code(),
                cmd.name(),
                cmd.hazardous(),
                cmd.unitOfMeasure(),
                cmd.active()
        );

        Instant now = Instant.now(clock);
        SigWasteTypeJpaEntity entity = mapper.toJpaEntity(wasteType, now, now, null);
        entity = wasteTypeRepository.save(entity);
        return SigWasteTypeDto.fromDomain(mapper.toDomain(entity));
    }

    public SigWasteTypeDto updateWasteType(UpdateWasteTypeCommand cmd) {
        Objects.requireNonNull(cmd, "command must not be null");

        SigWasteTypeJpaEntity entity = wasteTypeRepository.findById(cmd.id())
                .orElseThrow(() -> new SigResourceNotFoundException("Waste type not found: " + cmd.id()));

        SigWasteType domain = mapper.toDomain(entity);
        domain.setName(cmd.name());
        domain.setHazardous(cmd.hazardous());
        domain.setActive(cmd.active());
        // unitOfMeasure is strictly immutable after creation to maintain historical record consistency

        Instant now = Instant.now(clock);
        SigWasteTypeJpaEntity updated = mapper.toJpaEntity(domain, entity.getCreatedAt(), now, entity.getVersion());
        updated = wasteTypeRepository.save(updated);
        return SigWasteTypeDto.fromDomain(mapper.toDomain(updated));
    }

    public SigWasteRecordDto recordWaste(RecordWasteCommand cmd) {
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

        // 4. Waste type existence & active status & company consistency
        SigWasteTypeJpaEntity typeEntity = wasteTypeRepository.findById(cmd.wasteTypeId())
                .orElseThrow(() -> new SigResourceNotFoundException("Waste type not found: " + cmd.wasteTypeId()));
        if (!typeEntity.isActive()) {
            throw new SigValidationException("Waste type " + cmd.wasteTypeId() + " is inactive");
        }
        if (!typeEntity.getCompanyId().equals(cmd.companyId())) {
            throw new SigValidationException("Waste type company mismatch");
        }

        // 5. Recorder existence
        userRepository.findById(cmd.recordedByUserId())
                .orElseThrow(() -> new SigResourceNotFoundException("User not found: " + cmd.recordedByUserId()));

        // 6. Domain instantiation & persistence
        Instant now = Instant.now(clock);
        UUID recordId = UUID.randomUUID();
        SigWasteRecord record = SigWasteRecord.create(
                recordId,
                cmd.companyId(),
                cmd.plantId(),
                cmd.areaId(),
                cmd.wasteTypeId(),
                cmd.quantity(),
                now,
                cmd.recordedByUserId(),
                cmd.notes()
        );

        SigWasteRecordJpaEntity entity = mapper.toJpaEntity(record, now, now, null);
        entity = wasteRecordRepository.save(entity);
        return SigWasteRecordDto.fromDomain(mapper.toDomain(entity));
    }

    public SigWasteRecordDto disposeWaste(UUID recordId, UUID actorUserId) {
        Objects.requireNonNull(recordId, "recordId must not be null");
        Objects.requireNonNull(actorUserId, "actorUserId must not be null");

        userRepository.findById(actorUserId)
                .orElseThrow(() -> new SigResourceNotFoundException("User not found: " + actorUserId));

        SigWasteRecordJpaEntity entity = wasteRecordRepository.findById(recordId)
                .orElseThrow(() -> new SigResourceNotFoundException("Waste record not found: " + recordId));

        SigWasteRecord domain = mapper.toDomain(entity);
        Instant now = Instant.now(clock);
        domain.recordDisposal(actorUserId, now);

        SigWasteRecordJpaEntity updated = mapper.toJpaEntity(domain, entity.getCreatedAt(), now, entity.getVersion());
        updated = wasteRecordRepository.save(updated);
        return SigWasteRecordDto.fromDomain(mapper.toDomain(updated));
    }

    public SigWasteRecordDto cancelWaste(UUID recordId, UUID actorUserId, String reason) {
        Objects.requireNonNull(recordId, "recordId must not be null");
        Objects.requireNonNull(actorUserId, "actorUserId must not be null");
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("reason must not be blank");
        }

        userRepository.findById(actorUserId)
                .orElseThrow(() -> new SigResourceNotFoundException("User not found: " + actorUserId));

        SigWasteRecordJpaEntity entity = wasteRecordRepository.findById(recordId)
                .orElseThrow(() -> new SigResourceNotFoundException("Waste record not found: " + recordId));

        SigWasteRecord domain = mapper.toDomain(entity);
        Instant now = Instant.now(clock);
        domain.cancel(actorUserId, now, reason.trim());

        SigWasteRecordJpaEntity updated = mapper.toJpaEntity(domain, entity.getCreatedAt(), now, entity.getVersion());
        updated = wasteRecordRepository.save(updated);
        return SigWasteRecordDto.fromDomain(mapper.toDomain(updated));
    }

    @Transactional(readOnly = true)
    public SigWasteTypeDto getWasteType(UUID id) {
        Objects.requireNonNull(id, "id must not be null");
        return wasteTypeRepository.findById(id)
                .map(mapper::toDomain)
                .map(SigWasteTypeDto::fromDomain)
                .orElseThrow(() -> new SigResourceNotFoundException("Waste type not found: " + id));
    }

    @Transactional(readOnly = true)
    public List<SigWasteTypeDto> listWasteTypes(UUID companyId) {
        Objects.requireNonNull(companyId, "companyId must not be null");
        return wasteTypeRepository.findByCompanyId(companyId).stream()
                .map(mapper::toDomain)
                .map(SigWasteTypeDto::fromDomain)
                .toList();
    }

    @Transactional(readOnly = true)
    public SigWasteRecordDto getWasteRecord(UUID id) {
        Objects.requireNonNull(id, "id must not be null");
        return wasteRecordRepository.findById(id)
                .map(mapper::toDomain)
                .map(SigWasteRecordDto::fromDomain)
                .orElseThrow(() -> new SigResourceNotFoundException("Waste record not found: " + id));
    }

    @Transactional(readOnly = true)
    public List<SigWasteRecordDto> listWasteRecordsByPlant(UUID plantId) {
        Objects.requireNonNull(plantId, "plantId must not be null");
        return wasteRecordRepository.findByPlantId(plantId).stream()
                .map(mapper::toDomain)
                .map(SigWasteRecordDto::fromDomain)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<SigWasteRecordDto> listWasteRecordsByPlantAndStatus(UUID plantId, SigWasteStatus status) {
        Objects.requireNonNull(plantId, "plantId must not be null");
        Objects.requireNonNull(status, "status must not be null");
        return wasteRecordRepository.findByPlantIdAndStatus(plantId, status).stream()
                .map(mapper::toDomain)
                .map(SigWasteRecordDto::fromDomain)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<SigWasteRecordDto> listWasteRecordsByCompany(UUID companyId) {
        Objects.requireNonNull(companyId, "companyId must not be null");
        return wasteRecordRepository.findByCompanyId(companyId).stream()
                .map(mapper::toDomain)
                .map(SigWasteRecordDto::fromDomain)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<SigWasteRecordDto> listWasteRecordsByArea(UUID areaId) {
        Objects.requireNonNull(areaId, "areaId must not be null");
        return wasteRecordRepository.findByAreaId(areaId).stream()
                .map(mapper::toDomain)
                .map(SigWasteRecordDto::fromDomain)
                .toList();
    }
}
