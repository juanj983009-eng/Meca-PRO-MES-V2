package com.mecapro.mes.sig.application;

import com.mecapro.mes.identity.domain.User;
import com.mecapro.mes.identity.domain.Worker;
import com.mecapro.mes.identity.infrastructure.UserRepository;
import com.mecapro.mes.identity.infrastructure.WorkerRepository;
import com.mecapro.mes.sig.application.command.CreateCorrectiveActionCommand;
import com.mecapro.mes.sig.application.dto.SigCorrectiveActionDto;
import com.mecapro.mes.sig.application.exception.SigConflictException;
import com.mecapro.mes.sig.application.exception.SigValidationException;
import com.mecapro.mes.sig.domain.SigCorrectiveAction;
import com.mecapro.mes.sig.domain.SigCorrectiveActionStatus;
import com.mecapro.mes.sig.domain.SigEvent;
import com.mecapro.mes.sig.domain.SigEventStatus;
import com.mecapro.mes.sig.domain.SigEventType;
import com.mecapro.mes.sig.domain.SigSeverity;
import com.mecapro.mes.sig.domain.exception.InvalidSigStateTransitionException;
import com.mecapro.mes.sig.infrastructure.persistence.SigCorrectiveActionJpaEntity;
import com.mecapro.mes.sig.infrastructure.persistence.SigCorrectiveActionJpaRepository;
import com.mecapro.mes.sig.infrastructure.persistence.SigEventJpaEntity;
import com.mecapro.mes.sig.infrastructure.persistence.SigEventJpaRepository;
import com.mecapro.mes.sig.infrastructure.persistence.SigPersistenceMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SigCorrectiveActionApplicationServiceTest {

    @Mock private SigCorrectiveActionJpaRepository correctiveActionRepository;
    @Mock private SigEventJpaRepository eventRepository;
    @Mock private WorkerRepository workerRepository;
    @Mock private UserRepository userRepository;

    private final SigPersistenceMapper mapper = new SigPersistenceMapper();
    private final Instant fixedInstant = Instant.parse("2026-09-22T10:00:00Z");
    private final Clock fixedClock = Clock.fixed(fixedInstant, ZoneOffset.UTC);

    private SigCorrectiveActionApplicationService service;

    private UUID companyId;
    private UUID eventId;
    private UUID workerId;
    private UUID userId;

    private com.mecapro.mes.organization.domain.Company company;
    private Worker worker;
    private User user;
    private SigEventJpaEntity eventEntity;

    @BeforeEach
    void setUp() {
        service = new SigCorrectiveActionApplicationService(
                correctiveActionRepository,
                eventRepository,
                mapper,
                workerRepository,
                userRepository,
                fixedClock
        );

        companyId = UUID.randomUUID();
        eventId = UUID.randomUUID();
        workerId = UUID.randomUUID();
        userId = UUID.randomUUID();

        company = new com.mecapro.mes.organization.domain.Company(companyId, "ACME", "ACME Corp", "123456789", true, fixedInstant, fixedInstant);
        worker = new Worker(workerId, company, "EMP01", "John", "Doe", "12345678", true, fixedInstant, fixedInstant);
        user = new User(userId, company, worker, "jdoe", "hash",
                com.mecapro.mes.identity.domain.UserStatus.ACTIVE, fixedInstant, fixedInstant);

        SigEvent event = SigEvent.create(
                eventId, companyId, UUID.randomUUID(), null, null, null, null, userId,
                SigEventType.ACCIDENT, SigSeverity.HIGH, fixedInstant.minusSeconds(3600), fixedInstant.minusSeconds(1800),
                "Event title", "Event description", null
        );
        event.startInvestigation(userId);
        event.requireActions();
        eventEntity = mapper.toJpaEntity(event, fixedInstant, fixedInstant, 1L);
    }

    @Test
    @DisplayName("createAction should create action with status PENDING")
    void createAction_success() {
        when(eventRepository.findById(eventId)).thenReturn(Optional.of(eventEntity));
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(workerRepository.findById(workerId)).thenReturn(Optional.of(worker));
        when(correctiveActionRepository.save(any(SigCorrectiveActionJpaEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        CreateCorrectiveActionCommand cmd = new CreateCorrectiveActionCommand(
                eventId, "Fix machine guard", workerId, userId, LocalDate.of(2026, 9, 30)
        );

        SigCorrectiveActionDto dto = service.createAction(cmd);

        assertThat(dto).isNotNull();
        assertThat(dto.status()).isEqualTo(SigCorrectiveActionStatus.PENDING);
        assertThat(dto.eventId()).isEqualTo(eventId);
        assertThat(dto.description()).isEqualTo("Fix machine guard");
    }

    @Test
    @DisplayName("createAction should fail if event is CLOSED or DISMISSED")
    void createAction_eventClosed_throws() {
        SigEvent closedEvent = SigEvent.reconstitute(
                eventId, companyId, UUID.randomUUID(), null, null, null, null, userId, userId,
                SigEventType.ACCIDENT, SigSeverity.HIGH, SigEventStatus.CLOSED,
                fixedInstant.minusSeconds(7200), fixedInstant.minusSeconds(3600),
                "Title", "Desc", null, null, fixedInstant.minusSeconds(1000)
        );
        SigEventJpaEntity closedEntity = mapper.toJpaEntity(closedEvent, fixedInstant, fixedInstant, 2L);

        when(eventRepository.findById(eventId)).thenReturn(Optional.of(closedEntity));

        CreateCorrectiveActionCommand cmd = new CreateCorrectiveActionCommand(
                eventId, "Action after close", workerId, userId, LocalDate.of(2026, 9, 30)
        );

        assertThatThrownBy(() -> service.createAction(cmd))
                .isInstanceOf(SigConflictException.class)
                .hasMessageContaining("Cannot create corrective action for event in terminal status");
    }

    @Test
    @DisplayName("createAction should fail if worker belongs to different company")
    void createAction_workerCompanyMismatch_throws() {
        com.mecapro.mes.organization.domain.Company otherCompany =
                new com.mecapro.mes.organization.domain.Company(UUID.randomUUID(), "OTHER", "Other", "987654321", true, fixedInstant, fixedInstant);
        Worker otherWorker = new Worker(workerId, otherCompany, "EMP99", "Jane", "Smith", "999", true, fixedInstant, fixedInstant);

        when(eventRepository.findById(eventId)).thenReturn(Optional.of(eventEntity));
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(workerRepository.findById(workerId)).thenReturn(Optional.of(otherWorker));

        CreateCorrectiveActionCommand cmd = new CreateCorrectiveActionCommand(
                eventId, "Fix guard", workerId, userId, LocalDate.of(2026, 9, 30)
        );

        assertThatThrownBy(() -> service.createAction(cmd))
                .isInstanceOf(SigValidationException.class)
                .hasMessageContaining("does not belong to company");
    }

    @Test
    @DisplayName("startAction transitions PENDING to IN_PROGRESS")
    void startAction_success() {
        UUID actionId = UUID.randomUUID();
        SigCorrectiveAction action = SigCorrectiveAction.create(
                actionId, eventId, "Fix guard", workerId, userId, LocalDate.of(2026, 9, 30)
        );
        SigCorrectiveActionJpaEntity entity = mapper.toJpaEntity(action, fixedInstant, fixedInstant, 0L);

        when(correctiveActionRepository.findByIdForUpdate(actionId)).thenReturn(Optional.of(entity));
        when(correctiveActionRepository.save(any(SigCorrectiveActionJpaEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        SigCorrectiveActionDto dto = service.startAction(actionId);

        assertThat(dto.status()).isEqualTo(SigCorrectiveActionStatus.IN_PROGRESS);
    }

    @Test
    @DisplayName("completeAction transitions IN_PROGRESS to COMPLETED with server timestamp")
    void completeAction_success() {
        UUID actionId = UUID.randomUUID();
        SigCorrectiveAction action = SigCorrectiveAction.create(
                actionId, eventId, "Fix guard", workerId, userId, LocalDate.of(2026, 9, 30)
        );
        action.start();
        SigCorrectiveActionJpaEntity entity = mapper.toJpaEntity(action, fixedInstant, fixedInstant, 1L);

        when(correctiveActionRepository.findByIdForUpdate(actionId)).thenReturn(Optional.of(entity));
        when(correctiveActionRepository.save(any(SigCorrectiveActionJpaEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        SigCorrectiveActionDto dto = service.completeAction(actionId);

        assertThat(dto.status()).isEqualTo(SigCorrectiveActionStatus.COMPLETED);
        assertThat(dto.completedAt()).isEqualTo(fixedInstant);
    }

    @Test
    @DisplayName("verifyAction transitions COMPLETED to VERIFIED with verifiedAt from server clock")
    void verifyAction_success() {
        UUID actionId = UUID.randomUUID();
        SigCorrectiveAction action = SigCorrectiveAction.create(
                actionId, eventId, "Fix guard", workerId, userId, LocalDate.of(2026, 9, 30)
        );
        action.start();
        action.complete(fixedInstant.minusSeconds(1000));
        SigCorrectiveActionJpaEntity entity = mapper.toJpaEntity(action, fixedInstant, fixedInstant, 2L);

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(correctiveActionRepository.findByIdForUpdate(actionId)).thenReturn(Optional.of(entity));
        when(correctiveActionRepository.save(any(SigCorrectiveActionJpaEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        SigCorrectiveActionDto dto = service.verifyAction(actionId, userId, "Inspection passed");

        assertThat(dto.status()).isEqualTo(SigCorrectiveActionStatus.VERIFIED);
        assertThat(dto.verifiedAt()).isEqualTo(fixedInstant);
        assertThat(dto.verifiedByUserId()).isEqualTo(userId);
        assertThat(dto.verificationNotes()).isEqualTo("Inspection passed");
    }

    @Test
    @DisplayName("cancelAction transitions action to CANCELLED with reason and server timestamp")
    void cancelAction_success() {
        UUID actionId = UUID.randomUUID();
        SigCorrectiveAction action = SigCorrectiveAction.create(
                actionId, eventId, "Redundant check", workerId, userId, LocalDate.of(2026, 9, 30)
        );
        SigCorrectiveActionJpaEntity entity = mapper.toJpaEntity(action, fixedInstant, fixedInstant, 0L);

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(correctiveActionRepository.findByIdForUpdate(actionId)).thenReturn(Optional.of(entity));
        when(correctiveActionRepository.save(any(SigCorrectiveActionJpaEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        SigCorrectiveActionDto dto = service.cancelAction(actionId, userId, "Machine decommissioned");

        assertThat(dto.status()).isEqualTo(SigCorrectiveActionStatus.CANCELLED);
        assertThat(dto.cancelledAt()).isEqualTo(fixedInstant);
        assertThat(dto.cancelledByUserId()).isEqualTo(userId);
        assertThat(dto.cancellationReason()).isEqualTo("Machine decommissioned");
    }

    @Test
    @DisplayName("cancelAction on already VERIFIED action fails")
    void cancelAction_verified_throws() {
        UUID actionId = UUID.randomUUID();
        SigCorrectiveAction action = SigCorrectiveAction.create(
                actionId, eventId, "Fix guard", workerId, userId, LocalDate.of(2026, 9, 30)
        );
        action.start();
        action.complete(fixedInstant.minusSeconds(1000));
        action.verify(userId, fixedInstant.minusSeconds(500), "Verified");
        SigCorrectiveActionJpaEntity entity = mapper.toJpaEntity(action, fixedInstant, fixedInstant, 3L);

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(correctiveActionRepository.findByIdForUpdate(actionId)).thenReturn(Optional.of(entity));

        assertThatThrownBy(() -> service.cancelAction(actionId, userId, "Too late to cancel"))
                .isInstanceOf(InvalidSigStateTransitionException.class);
    }
}
