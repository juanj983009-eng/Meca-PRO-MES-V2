package com.mecapro.mes.sig.application;

import com.mecapro.mes.identity.domain.Worker;
import com.mecapro.mes.identity.infrastructure.UserRepository;
import com.mecapro.mes.identity.infrastructure.WorkerRepository;
import com.mecapro.mes.organization.domain.Area;
import com.mecapro.mes.organization.domain.Plant;
import com.mecapro.mes.organization.domain.Workstation;
import com.mecapro.mes.organization.infrastructure.AreaRepository;
import com.mecapro.mes.organization.infrastructure.CompanyRepository;
import com.mecapro.mes.organization.infrastructure.PlantRepository;
import com.mecapro.mes.organization.infrastructure.WorkstationRepository;
import com.mecapro.mes.resources.domain.Machine;
import com.mecapro.mes.resources.infrastructure.MachineAssignmentRepository;
import com.mecapro.mes.resources.infrastructure.MachineRepository;
import com.mecapro.mes.sig.application.command.CreateEventCommand;
import com.mecapro.mes.sig.application.dto.SigEventDto;
import com.mecapro.mes.sig.application.exception.SigResourceNotFoundException;
import com.mecapro.mes.sig.application.exception.SigValidationException;
import com.mecapro.mes.sig.domain.SigCorrectiveAction;
import com.mecapro.mes.sig.domain.SigEvent;
import com.mecapro.mes.sig.domain.SigEventStatus;
import com.mecapro.mes.sig.infrastructure.persistence.SigCorrectiveActionJpaEntity;
import com.mecapro.mes.sig.infrastructure.persistence.SigCorrectiveActionJpaRepository;
import com.mecapro.mes.sig.infrastructure.persistence.SigEventJpaEntity;
import com.mecapro.mes.sig.infrastructure.persistence.SigEventJpaRepository;
import com.mecapro.mes.sig.infrastructure.persistence.SigPersistenceMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Service
@Transactional
public class SigEventApplicationService {

    private final SigEventJpaRepository eventRepository;
    private final SigCorrectiveActionJpaRepository correctiveActionRepository;
    private final SigPersistenceMapper mapper;
    private final CompanyRepository companyRepository;
    private final PlantRepository plantRepository;
    private final AreaRepository areaRepository;
    private final WorkstationRepository workstationRepository;
    private final MachineRepository machineRepository;
    private final MachineAssignmentRepository machineAssignmentRepository;
    private final WorkerRepository workerRepository;
    private final UserRepository userRepository;
    private final Clock clock;

    public SigEventApplicationService(
            SigEventJpaRepository eventRepository,
            SigCorrectiveActionJpaRepository correctiveActionRepository,
            SigPersistenceMapper mapper,
            CompanyRepository companyRepository,
            PlantRepository plantRepository,
            AreaRepository areaRepository,
            WorkstationRepository workstationRepository,
            MachineRepository machineRepository,
            MachineAssignmentRepository machineAssignmentRepository,
            WorkerRepository workerRepository,
            UserRepository userRepository,
            Clock clock
    ) {
        this.eventRepository = Objects.requireNonNull(eventRepository, "eventRepository must not be null");
        this.correctiveActionRepository = Objects.requireNonNull(correctiveActionRepository, "correctiveActionRepository must not be null");
        this.mapper = Objects.requireNonNull(mapper, "mapper must not be null");
        this.companyRepository = Objects.requireNonNull(companyRepository, "companyRepository must not be null");
        this.plantRepository = Objects.requireNonNull(plantRepository, "plantRepository must not be null");
        this.areaRepository = Objects.requireNonNull(areaRepository, "areaRepository must not be null");
        this.workstationRepository = Objects.requireNonNull(workstationRepository, "workstationRepository must not be null");
        this.machineRepository = Objects.requireNonNull(machineRepository, "machineRepository must not be null");
        this.machineAssignmentRepository = Objects.requireNonNull(machineAssignmentRepository, "machineAssignmentRepository must not be null");
        this.workerRepository = Objects.requireNonNull(workerRepository, "workerRepository must not be null");
        this.userRepository = Objects.requireNonNull(userRepository, "userRepository must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    public SigEventDto createEvent(CreateEventCommand cmd) {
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

        // 4. Workstation existence & hierarchical consistency (if provided)
        if (cmd.workstationId() != null) {
            Workstation ws = workstationRepository.findById(cmd.workstationId())
                    .orElseThrow(() -> new SigResourceNotFoundException("Workstation not found: " + cmd.workstationId()));
            if (!ws.getArea().getPlant().getId().equals(cmd.plantId())) {
                throw new SigValidationException("Workstation " + cmd.workstationId() + " does not belong to plant " + cmd.plantId());
            }
            if (cmd.areaId() != null && !ws.getArea().getId().equals(cmd.areaId())) {
                throw new SigValidationException("Workstation " + cmd.workstationId() + " does not belong to area " + cmd.areaId());
            }
        }

        // 5. Machine existence & company consistency (if provided)
        if (cmd.machineId() != null) {
            Machine machine = machineRepository.findById(cmd.machineId())
                    .orElseThrow(() -> new SigResourceNotFoundException("Machine not found: " + cmd.machineId()));
            if (!machine.getCompany().getId().equals(cmd.companyId())) {
                throw new SigValidationException("Machine " + cmd.machineId() + " does not belong to company " + cmd.companyId());
            }
            machineAssignmentRepository.findByMachineIdAndValidToIsNull(cmd.machineId()).ifPresent(assignment -> {
                if (cmd.workstationId() != null && !assignment.getWorkstation().getId().equals(cmd.workstationId())) {
                    throw new SigValidationException("Machine " + cmd.machineId() + " is assigned to workstation "
                            + assignment.getWorkstation().getId() + " but event workstation was " + cmd.workstationId());
                }
            });
        }

        // 6. Affected worker existence & company consistency (if provided)
        if (cmd.affectedWorkerId() != null) {
            Worker worker = workerRepository.findById(cmd.affectedWorkerId())
                    .orElseThrow(() -> new SigResourceNotFoundException("Worker not found: " + cmd.affectedWorkerId()));
            if (!worker.getCompany().getId().equals(cmd.companyId())) {
                throw new SigValidationException("Worker " + cmd.affectedWorkerId() + " does not belong to company " + cmd.companyId());
            }
        }

        // 7. Reporter user existence
        userRepository.findById(cmd.reportedByUserId())
                .orElseThrow(() -> new SigResourceNotFoundException("User not found: " + cmd.reportedByUserId()));

        // 8. Timestamps & domain instantiation
        Instant now = Instant.now(clock);
        UUID eventId = UUID.randomUUID();
        SigEvent event = SigEvent.create(
                eventId,
                cmd.companyId(),
                cmd.plantId(),
                cmd.areaId(),
                cmd.workstationId(),
                cmd.machineId(),
                cmd.affectedWorkerId(),
                cmd.reportedByUserId(),
                cmd.type(),
                cmd.severity(),
                cmd.occurredAt(),
                now,
                cmd.title(),
                cmd.description(),
                cmd.immediateAction()
        );

        SigEventJpaEntity entity = mapper.toJpaEntity(event, now, now, null);
        entity = eventRepository.save(entity);
        return SigEventDto.fromDomain(mapper.toDomain(entity));
    }

    public SigEventDto startInvestigation(UUID eventId, UUID actorUserId) {
        Objects.requireNonNull(eventId, "eventId must not be null");
        Objects.requireNonNull(actorUserId, "actorUserId must not be null");

        userRepository.findById(actorUserId)
                .orElseThrow(() -> new SigResourceNotFoundException("User not found: " + actorUserId));

        SigEventJpaEntity entity = eventRepository.findByIdForUpdate(eventId)
                .orElseThrow(() -> new SigResourceNotFoundException("Event not found: " + eventId));

        SigEvent domain = mapper.toDomain(entity);
        domain.startInvestigation(actorUserId);

        Instant now = Instant.now(clock);
        SigEventJpaEntity updated = mapper.toJpaEntity(domain, entity.getCreatedAt(), now, entity.getVersion());
        updated = eventRepository.save(updated);
        return SigEventDto.fromDomain(mapper.toDomain(updated));
    }

    public SigEventDto requireActions(UUID eventId) {
        Objects.requireNonNull(eventId, "eventId must not be null");

        SigEventJpaEntity entity = eventRepository.findByIdForUpdate(eventId)
                .orElseThrow(() -> new SigResourceNotFoundException("Event not found: " + eventId));

        SigEvent domain = mapper.toDomain(entity);
        domain.requireActions();

        Instant now = Instant.now(clock);
        SigEventJpaEntity updated = mapper.toJpaEntity(domain, entity.getCreatedAt(), now, entity.getVersion());
        updated = eventRepository.save(updated);
        return SigEventDto.fromDomain(mapper.toDomain(updated));
    }

    public SigEventDto dismissEvent(UUID eventId, UUID actorUserId, String reason) {
        Objects.requireNonNull(eventId, "eventId must not be null");
        Objects.requireNonNull(actorUserId, "actorUserId must not be null");
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("reason must not be blank");
        }

        userRepository.findById(actorUserId)
                .orElseThrow(() -> new SigResourceNotFoundException("User not found: " + actorUserId));

        SigEventJpaEntity entity = eventRepository.findByIdForUpdate(eventId)
                .orElseThrow(() -> new SigResourceNotFoundException("Event not found: " + eventId));

        SigEvent domain = mapper.toDomain(entity);
        Instant now = Instant.now(clock);
        domain.dismiss(reason.trim(), now);

        SigEventJpaEntity updated = mapper.toJpaEntity(domain, entity.getCreatedAt(), now, entity.getVersion());
        updated = eventRepository.save(updated);
        return SigEventDto.fromDomain(mapper.toDomain(updated));
    }

    public SigEventDto closeEvent(UUID eventId, UUID actorUserId) {
        Objects.requireNonNull(eventId, "eventId must not be null");
        Objects.requireNonNull(actorUserId, "actorUserId must not be null");

        userRepository.findById(actorUserId)
                .orElseThrow(() -> new SigResourceNotFoundException("User not found: " + actorUserId));

        SigEventJpaEntity entity = eventRepository.findByIdForUpdate(eventId)
                .orElseThrow(() -> new SigResourceNotFoundException("Event not found: " + eventId));

        SigEvent domain = mapper.toDomain(entity);

        List<SigCorrectiveActionJpaEntity> actionEntities = correctiveActionRepository.findByEventId(eventId);
        List<SigCorrectiveAction> actions = actionEntities.stream().map(mapper::toDomain).toList();

        Instant now = Instant.now(clock);
        domain.close(actions, now);

        SigEventJpaEntity updated = mapper.toJpaEntity(domain, entity.getCreatedAt(), now, entity.getVersion());
        updated = eventRepository.save(updated);
        return SigEventDto.fromDomain(mapper.toDomain(updated));
    }

    @Transactional(readOnly = true)
    public SigEventDto getEvent(UUID id) {
        Objects.requireNonNull(id, "id must not be null");
        return eventRepository.findById(id)
                .map(mapper::toDomain)
                .map(SigEventDto::fromDomain)
                .orElseThrow(() -> new SigResourceNotFoundException("Event not found: " + id));
    }

    @Transactional(readOnly = true)
    public List<SigEventDto> listEventsByCompany(UUID companyId) {
        Objects.requireNonNull(companyId, "companyId must not be null");
        return eventRepository.findByCompanyId(companyId).stream()
                .map(mapper::toDomain)
                .map(SigEventDto::fromDomain)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<SigEventDto> listEventsByPlant(UUID plantId) {
        Objects.requireNonNull(plantId, "plantId must not be null");
        return eventRepository.findByPlantId(plantId).stream()
                .map(mapper::toDomain)
                .map(SigEventDto::fromDomain)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<SigEventDto> listEventsByPlantAndStatus(UUID plantId, SigEventStatus status) {
        Objects.requireNonNull(plantId, "plantId must not be null");
        Objects.requireNonNull(status, "status must not be null");
        return eventRepository.findByPlantIdAndStatus(plantId, status).stream()
                .map(mapper::toDomain)
                .map(SigEventDto::fromDomain)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<SigEventDto> listEventsByArea(UUID areaId) {
        Objects.requireNonNull(areaId, "areaId must not be null");
        return eventRepository.findByAreaId(areaId).stream()
                .map(mapper::toDomain)
                .map(SigEventDto::fromDomain)
                .toList();
    }
}
