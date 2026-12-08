package com.mecapro.mes.sig.application;

import com.mecapro.mes.identity.domain.Worker;
import com.mecapro.mes.identity.infrastructure.UserRepository;
import com.mecapro.mes.identity.infrastructure.WorkerRepository;
import com.mecapro.mes.organization.infrastructure.CompanyRepository;
import com.mecapro.mes.sig.application.command.CreatePpeDefinitionCommand;
import com.mecapro.mes.sig.application.command.DeliverPpeCommand;
import com.mecapro.mes.sig.application.command.UpdatePpeDefinitionCommand;
import com.mecapro.mes.sig.application.dto.SigPpeAssignmentDto;
import com.mecapro.mes.sig.application.dto.SigPpeDefinitionDto;
import com.mecapro.mes.sig.application.exception.SigConflictException;
import com.mecapro.mes.sig.application.exception.SigResourceNotFoundException;
import com.mecapro.mes.sig.application.exception.SigValidationException;
import com.mecapro.mes.sig.domain.SigPpeAssignment;
import com.mecapro.mes.sig.domain.SigPpeAssignmentStatus;
import com.mecapro.mes.sig.domain.SigPpeDefinition;
import com.mecapro.mes.sig.infrastructure.persistence.SigPersistenceMapper;
import com.mecapro.mes.sig.infrastructure.persistence.SigPpeAssignmentJpaEntity;
import com.mecapro.mes.sig.infrastructure.persistence.SigPpeAssignmentJpaRepository;
import com.mecapro.mes.sig.infrastructure.persistence.SigPpeDefinitionJpaEntity;
import com.mecapro.mes.sig.infrastructure.persistence.SigPpeDefinitionJpaRepository;
import com.mecapro.mes.warehouse.application.WarehouseService;
import com.mecapro.mes.warehouse.application.command.IssueCommand;
import com.mecapro.mes.warehouse.domain.InventoryMovement;
import com.mecapro.mes.warehouse.domain.Item;
import com.mecapro.mes.warehouse.infrastructure.ItemRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Transactional
public class SigPpeApplicationService {

    private final SigPpeDefinitionJpaRepository ppeDefinitionRepository;
    private final SigPpeAssignmentJpaRepository ppeAssignmentRepository;
    private final WarehouseService warehouseService;
    private final ItemRepository itemRepository;
    private final WorkerRepository workerRepository;
    private final UserRepository userRepository;
    private final CompanyRepository companyRepository;
    private final SigPersistenceMapper mapper;
    private final Clock clock;

    public SigPpeApplicationService(
            SigPpeDefinitionJpaRepository ppeDefinitionRepository,
            SigPpeAssignmentJpaRepository ppeAssignmentRepository,
            WarehouseService warehouseService,
            ItemRepository itemRepository,
            WorkerRepository workerRepository,
            UserRepository userRepository,
            CompanyRepository companyRepository,
            SigPersistenceMapper mapper,
            Clock clock
    ) {
        this.ppeDefinitionRepository = Objects.requireNonNull(ppeDefinitionRepository, "ppeDefinitionRepository must not be null");
        this.ppeAssignmentRepository = Objects.requireNonNull(ppeAssignmentRepository, "ppeAssignmentRepository must not be null");
        this.warehouseService = Objects.requireNonNull(warehouseService, "warehouseService must not be null");
        this.itemRepository = Objects.requireNonNull(itemRepository, "itemRepository must not be null");
        this.workerRepository = Objects.requireNonNull(workerRepository, "workerRepository must not be null");
        this.userRepository = Objects.requireNonNull(userRepository, "userRepository must not be null");
        this.companyRepository = Objects.requireNonNull(companyRepository, "companyRepository must not be null");
        this.mapper = Objects.requireNonNull(mapper, "mapper must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    public SigPpeDefinitionDto createPpeDefinition(CreatePpeDefinitionCommand cmd) {
        Objects.requireNonNull(cmd, "command must not be null");

        if (!companyRepository.existsById(cmd.companyId())) {
            throw new SigResourceNotFoundException("Company not found: " + cmd.companyId());
        }

        Item item = itemRepository.findById(cmd.itemId())
                .orElseThrow(() -> new SigResourceNotFoundException("Item not found: " + cmd.itemId()));
        if (!item.getCompanyId().equals(cmd.companyId())) {
            throw new SigValidationException("Item " + cmd.itemId() + " does not belong to company " + cmd.companyId());
        }

        if (ppeDefinitionRepository.existsByCompanyIdAndItemId(cmd.companyId(), cmd.itemId())) {
            throw new SigConflictException("PPE definition already exists for item " + cmd.itemId() + " in company " + cmd.companyId());
        }

        UUID id = UUID.randomUUID();
        SigPpeDefinition def = SigPpeDefinition.create(
                id,
                cmd.companyId(),
                cmd.itemId(),
                cmd.replacementDays(),
                cmd.requiresReturn(),
                cmd.active(),
                cmd.purpose(),
                cmd.characteristics(),
                cmd.usageRecommendations()
        );

        Instant now = Instant.now(clock);
        SigPpeDefinitionJpaEntity entity = mapper.toJpaEntity(def, now, now, null);
        entity = ppeDefinitionRepository.save(entity);
        return toDefinitionDto(entity, item);
    }

    public SigPpeDefinitionDto updatePpeDefinition(UpdatePpeDefinitionCommand cmd) {
        Objects.requireNonNull(cmd, "command must not be null");

        SigPpeDefinitionJpaEntity entity = ppeDefinitionRepository.findById(cmd.id())
                .orElseThrow(() -> new SigResourceNotFoundException("PPE definition not found: " + cmd.id()));

        SigPpeDefinition domain = mapper.toDomain(entity);
        domain.setReplacementDays(cmd.replacementDays());
        domain.setRequiresReturn(cmd.requiresReturn());
        domain.setActive(cmd.active());
        domain.setPurpose(cmd.purpose());
        domain.setCharacteristics(cmd.characteristics());
        domain.setUsageRecommendations(cmd.usageRecommendations());

        Instant now = Instant.now(clock);
        SigPpeDefinitionJpaEntity updated = mapper.toJpaEntity(domain, entity.getCreatedAt(), now, entity.getVersion());
        updated.setImageData(entity.getImageData());
        updated.setImageContentType(entity.getImageContentType());
        updated.setImageFilename(entity.getImageFilename());
        updated.setImageUpdatedAt(entity.getImageUpdatedAt());
        updated = ppeDefinitionRepository.save(updated);
        Item item = itemRepository.findById(updated.getItemId()).orElse(null);
        return toDefinitionDto(updated, item);
    }

    private static final long MAX_IMAGE_BYTES = 2L * 1024L * 1024L;
    private static final Set<String> ALLOWED_IMAGE_TYPES = Set.of(
            "image/png",
            "image/jpeg",
            "image/webp"
    );

    public record PpeImagePayload(byte[] data, String contentType, String filename) {
    }

    public SigPpeDefinitionDto uploadPpeDefinitionImage(
            UUID id,
            byte[] data,
            String contentType,
            String originalFilename
    ) {
        Objects.requireNonNull(id, "id must not be null");
        if (data == null || data.length == 0) {
            throw new SigValidationException("El archivo de imagen está vacío.");
        }
        if (data.length > MAX_IMAGE_BYTES) {
            throw new SigValidationException("La imagen excede el tamaño máximo permitido de 2 MB.");
        }
        String normalizedType = contentType != null ? contentType.trim().toLowerCase(Locale.ROOT) : "";
        if (!ALLOWED_IMAGE_TYPES.contains(normalizedType)) {
            throw new SigValidationException("Formato de imagen no soportado. Use PNG, JPEG o WebP.");
        }

        SigPpeDefinitionJpaEntity entity = ppeDefinitionRepository.findById(id)
                .orElseThrow(() -> new SigResourceNotFoundException("PPE definition not found: " + id));

        Instant now = Instant.now(clock);
        entity.setImageData(data);
        entity.setImageContentType(normalizedType);
        entity.setImageFilename(sanitizeFilename(originalFilename));
        entity.setImageUpdatedAt(now);
        entity = ppeDefinitionRepository.save(entity);
        Item item = itemRepository.findById(entity.getItemId()).orElse(null);
        return toDefinitionDto(entity, item);
    }

    @Transactional(readOnly = true)
    public PpeImagePayload getPpeDefinitionImage(UUID id) {
        Objects.requireNonNull(id, "id must not be null");
        SigPpeDefinitionJpaEntity entity = ppeDefinitionRepository.findById(id)
                .orElseThrow(() -> new SigResourceNotFoundException("PPE definition not found: " + id));
        if (entity.getImageData() == null || entity.getImageData().length == 0 || entity.getImageContentType() == null) {
            throw new SigResourceNotFoundException("PPE image not found for definition: " + id);
        }
        return new PpeImagePayload(entity.getImageData(), entity.getImageContentType(), entity.getImageFilename());
    }

    public SigPpeDefinitionDto deletePpeDefinitionImage(UUID id) {
        Objects.requireNonNull(id, "id must not be null");
        SigPpeDefinitionJpaEntity entity = ppeDefinitionRepository.findById(id)
                .orElseThrow(() -> new SigResourceNotFoundException("PPE definition not found: " + id));
        entity.setImageData(null);
        entity.setImageContentType(null);
        entity.setImageFilename(null);
        entity.setImageUpdatedAt(null);
        entity = ppeDefinitionRepository.save(entity);
        Item item = itemRepository.findById(entity.getItemId()).orElse(null);
        return toDefinitionDto(entity, item);
    }

    private static String sanitizeFilename(String raw) {
        if (raw == null || raw.isBlank()) {
            return "epp-imagen";
        }
        String base = raw.replace('\\', '/');
        int idx = base.lastIndexOf('/');
        String clean = (idx >= 0 ? base.substring(idx + 1) : base).trim();
        if (clean.isEmpty()) return "epp-imagen";
        return clean.length() > 255 ? clean.substring(0, 255) : clean;
    }

    public SigPpeAssignmentDto deliverPpe(DeliverPpeCommand cmd) {
        return deliverPpeInternal(cmd);
    }

    public SigPpeAssignmentDto replacePpe(UUID oldAssignmentId, DeliverPpeCommand newDeliveryCmd) {
        Objects.requireNonNull(oldAssignmentId, "oldAssignmentId must not be null");
        Objects.requireNonNull(newDeliveryCmd, "newDeliveryCmd must not be null");

        SigPpeAssignmentJpaEntity oldEntity = ppeAssignmentRepository.findByIdForUpdate(oldAssignmentId)
                .orElseThrow(() -> new SigResourceNotFoundException("Existing PPE assignment not found: " + oldAssignmentId));

        SigPpeAssignment oldDomain = mapper.toDomain(oldEntity);
        if (oldDomain.getStatus() != SigPpeAssignmentStatus.ACTIVE) {
            throw new SigConflictException("Cannot replace PPE assignment in status: " + oldDomain.getStatus());
        }

        oldDomain.markReplaced();
        Instant now = Instant.now(clock);
        SigPpeAssignmentJpaEntity updatedOld = mapper.toJpaEntity(oldDomain, oldEntity.getPpeDefinitionId(), oldEntity.getCreatedAt(), now, oldEntity.getVersion());
        ppeAssignmentRepository.save(updatedOld);

        return deliverPpeInternal(newDeliveryCmd);
    }

    public SigPpeAssignmentDto markReturned(UUID assignmentId) {
        Objects.requireNonNull(assignmentId, "assignmentId must not be null");

        SigPpeAssignmentJpaEntity entity = ppeAssignmentRepository.findByIdForUpdate(assignmentId)
                .orElseThrow(() -> new SigResourceNotFoundException("PPE assignment not found: " + assignmentId));

        SigPpeAssignment domain = mapper.toDomain(entity);
        domain.markReturned();

        Instant now = Instant.now(clock);
        SigPpeAssignmentJpaEntity updated = mapper.toJpaEntity(domain, entity.getPpeDefinitionId(), entity.getCreatedAt(), now, entity.getVersion());
        updated = ppeAssignmentRepository.save(updated);

        LocalDate today = LocalDate.ofInstant(now, clock.getZone());
        return SigPpeAssignmentDto.fromDomain(mapper.toDomain(updated), today);
    }

    private SigPpeAssignmentDto deliverPpeInternal(DeliverPpeCommand cmd) {
        Objects.requireNonNull(cmd, "command must not be null");

        // 1. Definition validation
        SigPpeDefinitionJpaEntity defEntity = ppeDefinitionRepository.findById(cmd.ppeDefinitionId())
                .orElseThrow(() -> new SigResourceNotFoundException("PPE definition not found: " + cmd.ppeDefinitionId()));

        if (!defEntity.isActive()) {
            throw new SigValidationException("PPE definition " + cmd.ppeDefinitionId() + " is inactive");
        }
        if (!defEntity.getCompanyId().equals(cmd.companyId())) {
            throw new SigValidationException("PPE definition company " + defEntity.getCompanyId() + " does not match command company " + cmd.companyId());
        }

        // 2. Worker validation
        Worker worker = workerRepository.findById(cmd.workerId())
                .orElseThrow(() -> new SigResourceNotFoundException("Worker not found: " + cmd.workerId()));
        if (!worker.getCompany().getId().equals(cmd.companyId())) {
            throw new SigValidationException("Worker " + cmd.workerId() + " does not belong to company " + cmd.companyId());
        }

        // 3. Authoritative item from PPE definition
        UUID authoritativeItemId = defEntity.getItemId();
        Item item = itemRepository.findById(authoritativeItemId)
                .orElseThrow(() -> new SigResourceNotFoundException("Warehouse Item not found: " + authoritativeItemId));
        if (!item.isActive()) {
            throw new SigValidationException("Item " + authoritativeItemId + " is not active");
        }
        if (!item.getCompanyId().equals(cmd.companyId())) {
            throw new SigValidationException("Item " + authoritativeItemId + " does not belong to company " + cmd.companyId());
        }

        // 4. Quantity validation
        if (cmd.quantity() <= 0) {
            throw new SigValidationException("Quantity must be greater than zero");
        }

        // 5. User validation
        userRepository.findById(cmd.deliveredByUserId())
                .orElseThrow(() -> new SigResourceNotFoundException("User not found: " + cmd.deliveredByUserId()));

        // 6. Pre-generate assignmentId before Warehouse invocation
        UUID assignmentId = UUID.randomUUID();

        // 7. Warehouse ISSUE integration within single transaction boundary
        IssueCommand issueCmd = new IssueCommand(
                cmd.companyId(),
                cmd.plantId(),
                cmd.sourceLocationId(),
                authoritativeItemId,
                BigDecimal.valueOf(cmd.quantity()),
                cmd.lotId(),
                "SIG_PPE_ASSIGNMENT",
                assignmentId,
                cmd.notes(),
                cmd.deliveredByUserId()
        );
        InventoryMovement movement = warehouseService.issueMaterials(issueCmd);

        // 8. Resolve expiration date
        LocalDate expiresAt = cmd.expiresAt();
        Instant now = Instant.now(clock);
        LocalDate today = LocalDate.ofInstant(now, clock.getZone());
        if (expiresAt == null && defEntity.getReplacementDays() != null) {
            expiresAt = today.plusDays(defEntity.getReplacementDays());
        }

        // 9. Create and persist SigPpeAssignment
        SigPpeAssignment assignment = SigPpeAssignment.create(
                assignmentId,
                cmd.companyId(),
                cmd.workerId(),
                authoritativeItemId,
                cmd.quantity(),
                now,
                expiresAt,
                cmd.deliveredByUserId(),
                movement.getId(),
                cmd.notes()
        );

        SigPpeAssignmentJpaEntity entity = mapper.toJpaEntity(assignment, cmd.ppeDefinitionId(), now, now, null);
        entity = ppeAssignmentRepository.save(entity);

        return SigPpeAssignmentDto.fromDomain(mapper.toDomain(entity), today);
    }

    @Transactional(readOnly = true)
    public SigPpeDefinitionDto getPpeDefinition(UUID id) {
        Objects.requireNonNull(id, "id must not be null");
        SigPpeDefinitionJpaEntity entity = ppeDefinitionRepository.findById(id)
                .orElseThrow(() -> new SigResourceNotFoundException("PPE definition not found: " + id));
        Item item = itemRepository.findById(entity.getItemId()).orElse(null);
        return toDefinitionDto(entity, item);
    }

    @Transactional(readOnly = true)
    public List<SigPpeDefinitionDto> listPpeDefinitions(UUID companyId) {
        Objects.requireNonNull(companyId, "companyId must not be null");
        List<SigPpeDefinitionJpaEntity> entities = ppeDefinitionRepository.findByCompanyId(companyId);
        if (entities.isEmpty()) {
            return List.of();
        }
        Set<UUID> itemIds = entities.stream().map(SigPpeDefinitionJpaEntity::getItemId).collect(Collectors.toSet());
        Map<UUID, Item> itemsById = itemRepository.findAllById(itemIds).stream()
                .collect(Collectors.toMap(Item::getId, Function.identity()));
        return entities.stream()
                .map(entity -> toDefinitionDto(entity, itemsById.get(entity.getItemId())))
                .toList();
    }

    private SigPpeDefinitionDto toDefinitionDto(SigPpeDefinitionJpaEntity entity, Item item) {
        SigPpeDefinition domain = mapper.toDomain(entity);
        boolean hasImage = entity.getImageData() != null && entity.getImageData().length > 0;
        return new SigPpeDefinitionDto(
                domain.getId(),
                domain.getCompanyId(),
                domain.getItemId(),
                domain.getReplacementDays(),
                domain.isRequiresReturn(),
                domain.isActive(),
                item != null ? item.getCode() : null,
                item != null ? item.getName() : null,
                item != null ? item.getDescription() : null,
                item != null ? item.getUnitOfMeasure() : null,
                domain.getPurpose(),
                domain.getCharacteristics(),
                domain.getUsageRecommendations(),
                hasImage,
                hasImage ? entity.getImageContentType() : null,
                hasImage ? entity.getImageFilename() : null,
                hasImage ? entity.getImageUpdatedAt() : null
        );
    }

    @Transactional(readOnly = true)
    public SigPpeAssignmentDto getAssignment(UUID id) {
        Objects.requireNonNull(id, "id must not be null");
        LocalDate today = LocalDate.ofInstant(Instant.now(clock), clock.getZone());
        return ppeAssignmentRepository.findById(id)
                .map(mapper::toDomain)
                .map(domain -> SigPpeAssignmentDto.fromDomain(domain, today))
                .orElseThrow(() -> new SigResourceNotFoundException("PPE assignment not found: " + id));
    }

    @Transactional(readOnly = true)
    public List<SigPpeAssignmentDto> listWorkerAssignments(UUID companyId, UUID workerId) {
        Objects.requireNonNull(companyId, "companyId must not be null");
        Objects.requireNonNull(workerId, "workerId must not be null");
        LocalDate today = LocalDate.ofInstant(Instant.now(clock), clock.getZone());
        return ppeAssignmentRepository.findByCompanyIdAndWorkerId(companyId, workerId).stream()
                .map(mapper::toDomain)
                .map(domain -> SigPpeAssignmentDto.fromDomain(domain, today))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<SigPpeAssignmentDto> listAssignmentsByCompany(UUID companyId) {
        Objects.requireNonNull(companyId, "companyId must not be null");
        LocalDate today = LocalDate.ofInstant(Instant.now(clock), clock.getZone());
        return ppeAssignmentRepository.findByCompanyId(companyId).stream()
                .map(mapper::toDomain)
                .map(domain -> SigPpeAssignmentDto.fromDomain(domain, today))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<SigPpeAssignmentDto> listAssignmentsByWorker(UUID workerId) {
        Objects.requireNonNull(workerId, "workerId must not be null");
        LocalDate today = LocalDate.ofInstant(Instant.now(clock), clock.getZone());
        return ppeAssignmentRepository.findByWorkerId(workerId).stream()
                .map(mapper::toDomain)
                .map(domain -> SigPpeAssignmentDto.fromDomain(domain, today))
                .toList();
    }
}
