package com.mecapro.mes.sig.application;

import com.mecapro.mes.identity.domain.Worker;
import com.mecapro.mes.identity.infrastructure.UserRepository;
import com.mecapro.mes.identity.infrastructure.WorkerRepository;
import com.mecapro.mes.sig.application.command.CreateCorrectiveActionCommand;
import com.mecapro.mes.sig.application.dto.SigCorrectiveActionDto;
import com.mecapro.mes.sig.application.exception.SigConflictException;
import com.mecapro.mes.sig.application.exception.SigResourceNotFoundException;
import com.mecapro.mes.sig.application.exception.SigValidationException;
import com.mecapro.mes.sig.domain.SigCorrectiveAction;
import com.mecapro.mes.sig.domain.SigCorrectiveActionStatus;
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
public class SigCorrectiveActionApplicationService {

    private final SigCorrectiveActionJpaRepository correctiveActionRepository;
    private final SigEventJpaRepository eventRepository;
    private final SigPersistenceMapper mapper;
    private final WorkerRepository workerRepository;
    private final UserRepository userRepository;
    private final Clock clock;

    public SigCorrectiveActionApplicationService(
            SigCorrectiveActionJpaRepository correctiveActionRepository,
            SigEventJpaRepository eventRepository,
            SigPersistenceMapper mapper,
            WorkerRepository workerRepository,
            UserRepository userRepository,
            Clock clock
    ) {
        this.correctiveActionRepository = Objects.requireNonNull(correctiveActionRepository, "correctiveActionRepository must not be null");
        this.eventRepository = Objects.requireNonNull(eventRepository, "eventRepository must not be null");
        this.mapper = Objects.requireNonNull(mapper, "mapper must not be null");
        this.workerRepository = Objects.requireNonNull(workerRepository, "workerRepository must not be null");
        this.userRepository = Objects.requireNonNull(userRepository, "userRepository must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    public SigCorrectiveActionDto createAction(CreateCorrectiveActionCommand cmd) {
        Objects.requireNonNull(cmd, "command must not be null");

        // 1. Event existence & state validation
        SigEventJpaEntity eventEntity = eventRepository.findById(cmd.eventId())
                .orElseThrow(() -> new SigResourceNotFoundException("Event not found: " + cmd.eventId()));

        if (eventEntity.getStatus() == SigEventStatus.CLOSED || eventEntity.getStatus() == SigEventStatus.DISMISSED) {
            throw new SigConflictException("Cannot create corrective action for event in terminal status: " + eventEntity.getStatus());
        }

        // 2. Assigned-by user existence
        userRepository.findById(cmd.assignedByUserId())
                .orElseThrow(() -> new SigResourceNotFoundException("User not found: " + cmd.assignedByUserId()));

        // 3. Responsible worker existence & company consistency (if provided)
        if (cmd.responsibleWorkerId() != null) {
            Worker worker = workerRepository.findById(cmd.responsibleWorkerId())
                    .orElseThrow(() -> new SigResourceNotFoundException("Worker not found: " + cmd.responsibleWorkerId()));
            if (!worker.getCompany().getId().equals(eventEntity.getCompanyId())) {
                throw new SigValidationException("Responsible worker " + cmd.responsibleWorkerId()
                        + " does not belong to company " + eventEntity.getCompanyId());
            }
        }

        // 4. Domain instantiation & persistence
        UUID actionId = UUID.randomUUID();
        SigCorrectiveAction action = SigCorrectiveAction.create(
                actionId,
                cmd.eventId(),
                cmd.description(),
                cmd.responsibleWorkerId(),
                cmd.assignedByUserId(),
                cmd.dueDate()
        );

        Instant now = Instant.now(clock);
        SigCorrectiveActionJpaEntity entity = mapper.toJpaEntity(action, now, now, null);
        entity = correctiveActionRepository.save(entity);
        return SigCorrectiveActionDto.fromDomain(mapper.toDomain(entity));
    }

    public SigCorrectiveActionDto startAction(UUID actionId) {
        Objects.requireNonNull(actionId, "actionId must not be null");

        SigCorrectiveActionJpaEntity entity = correctiveActionRepository.findByIdForUpdate(actionId)
                .orElseThrow(() -> new SigResourceNotFoundException("Corrective action not found: " + actionId));

        SigCorrectiveAction domain = mapper.toDomain(entity);
        domain.start();

        Instant now = Instant.now(clock);
        SigCorrectiveActionJpaEntity updated = mapper.toJpaEntity(domain, entity.getCreatedAt(), now, entity.getVersion());
        updated = correctiveActionRepository.save(updated);
        return SigCorrectiveActionDto.fromDomain(mapper.toDomain(updated));
    }

    public SigCorrectiveActionDto completeAction(UUID actionId) {
        Objects.requireNonNull(actionId, "actionId must not be null");

        SigCorrectiveActionJpaEntity entity = correctiveActionRepository.findByIdForUpdate(actionId)
                .orElseThrow(() -> new SigResourceNotFoundException("Corrective action not found: " + actionId));

        SigCorrectiveAction domain = mapper.toDomain(entity);
        Instant now = Instant.now(clock);
        domain.complete(now);

        SigCorrectiveActionJpaEntity updated = mapper.toJpaEntity(domain, entity.getCreatedAt(), now, entity.getVersion());
        updated = correctiveActionRepository.save(updated);
        return SigCorrectiveActionDto.fromDomain(mapper.toDomain(updated));
    }

    public SigCorrectiveActionDto verifyAction(UUID actionId, UUID verifiedByUserId, String verificationNotes) {
        Objects.requireNonNull(actionId, "actionId must not be null");
        Objects.requireNonNull(verifiedByUserId, "verifiedByUserId must not be null");

        userRepository.findById(verifiedByUserId)
                .orElseThrow(() -> new SigResourceNotFoundException("User not found: " + verifiedByUserId));

        SigCorrectiveActionJpaEntity entity = correctiveActionRepository.findByIdForUpdate(actionId)
                .orElseThrow(() -> new SigResourceNotFoundException("Corrective action not found: " + actionId));

        SigCorrectiveAction domain = mapper.toDomain(entity);
        Instant now = Instant.now(clock);
        domain.verify(verifiedByUserId, now, verificationNotes);

        SigCorrectiveActionJpaEntity updated = mapper.toJpaEntity(domain, entity.getCreatedAt(), now, entity.getVersion());
        updated = correctiveActionRepository.save(updated);
        return SigCorrectiveActionDto.fromDomain(mapper.toDomain(updated));
    }

    public SigCorrectiveActionDto cancelAction(UUID actionId, UUID actorUserId, String reason) {
        Objects.requireNonNull(actionId, "actionId must not be null");
        Objects.requireNonNull(actorUserId, "actorUserId must not be null");
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("reason must not be blank");
        }

        userRepository.findById(actorUserId)
                .orElseThrow(() -> new SigResourceNotFoundException("User not found: " + actorUserId));

        SigCorrectiveActionJpaEntity entity = correctiveActionRepository.findByIdForUpdate(actionId)
                .orElseThrow(() -> new SigResourceNotFoundException("Corrective action not found: " + actionId));

        SigCorrectiveAction domain = mapper.toDomain(entity);
        Instant now = Instant.now(clock);
        domain.cancel(reason.trim(), actorUserId, now);

        SigCorrectiveActionJpaEntity updated = mapper.toJpaEntity(domain, entity.getCreatedAt(), now, entity.getVersion());
        updated = correctiveActionRepository.save(updated);
        return SigCorrectiveActionDto.fromDomain(mapper.toDomain(updated));
    }

    @Transactional(readOnly = true)
    public SigCorrectiveActionDto getAction(UUID id) {
        Objects.requireNonNull(id, "id must not be null");
        return correctiveActionRepository.findById(id)
                .map(mapper::toDomain)
                .map(SigCorrectiveActionDto::fromDomain)
                .orElseThrow(() -> new SigResourceNotFoundException("Corrective action not found: " + id));
    }

    @Transactional(readOnly = true)
    public List<SigCorrectiveActionDto> listActionsByEvent(UUID eventId) {
        Objects.requireNonNull(eventId, "eventId must not be null");
        return correctiveActionRepository.findByEventId(eventId).stream()
                .map(mapper::toDomain)
                .map(SigCorrectiveActionDto::fromDomain)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<SigCorrectiveActionDto> listActionsByEventAndStatus(UUID eventId, SigCorrectiveActionStatus status) {
        Objects.requireNonNull(eventId, "eventId must not be null");
        Objects.requireNonNull(status, "status must not be null");
        return correctiveActionRepository.findByEventIdAndStatus(eventId, status).stream()
                .map(mapper::toDomain)
                .map(SigCorrectiveActionDto::fromDomain)
                .toList();
    }
}
