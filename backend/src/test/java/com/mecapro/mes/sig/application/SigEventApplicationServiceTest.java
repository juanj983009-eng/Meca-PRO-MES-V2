package com.mecapro.mes.sig.application;

import com.mecapro.mes.identity.domain.User;
import com.mecapro.mes.identity.domain.Worker;
import com.mecapro.mes.identity.infrastructure.UserRepository;
import com.mecapro.mes.identity.infrastructure.WorkerRepository;
import com.mecapro.mes.organization.domain.Area;
import com.mecapro.mes.organization.domain.Company;
import com.mecapro.mes.organization.domain.Plant;
import com.mecapro.mes.organization.domain.Workstation;
import com.mecapro.mes.organization.infrastructure.AreaRepository;
import com.mecapro.mes.organization.infrastructure.CompanyRepository;
import com.mecapro.mes.organization.infrastructure.PlantRepository;
import com.mecapro.mes.organization.infrastructure.WorkstationRepository;
import com.mecapro.mes.resources.domain.Machine;
import com.mecapro.mes.resources.domain.MachineAssignment;
import com.mecapro.mes.resources.infrastructure.MachineAssignmentRepository;
import com.mecapro.mes.resources.infrastructure.MachineRepository;
import com.mecapro.mes.sig.application.command.CreateEventCommand;
import com.mecapro.mes.sig.application.dto.SigEventDto;
import com.mecapro.mes.sig.application.exception.SigResourceNotFoundException;
import com.mecapro.mes.sig.application.exception.SigValidationException;
import com.mecapro.mes.sig.domain.SigCorrectiveAction;
import com.mecapro.mes.sig.domain.SigCorrectiveActionStatus;
import com.mecapro.mes.sig.domain.SigEvent;
import com.mecapro.mes.sig.domain.SigEventStatus;
import com.mecapro.mes.sig.domain.SigEventType;
import com.mecapro.mes.sig.domain.SigSeverity;
import com.mecapro.mes.sig.domain.exception.PendingCorrectiveActionsException;
import com.mecapro.mes.sig.infrastructure.persistence.SigCorrectiveActionJpaEntity;
import com.mecapro.mes.sig.infrastructure.persistence.SigCorrectiveActionJpaRepository;
import com.mecapro.mes.sig.infrastructure.persistence.SigEventJpaEntity;
import com.mecapro.mes.sig.infrastructure.persistence.SigEventJpaRepository;
import com.mecapro.mes.sig.infrastructure.persistence.SigPersistenceMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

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
class SigEventApplicationServiceTest {

    @Mock private SigEventJpaRepository eventRepository;
    @Mock private SigCorrectiveActionJpaRepository correctiveActionRepository;
    @Mock private CompanyRepository companyRepository;
    @Mock private PlantRepository plantRepository;
    @Mock private AreaRepository areaRepository;
    @Mock private WorkstationRepository workstationRepository;
    @Mock private MachineRepository machineRepository;
    @Mock private MachineAssignmentRepository machineAssignmentRepository;
    @Mock private WorkerRepository workerRepository;
    @Mock private UserRepository userRepository;

    private final SigPersistenceMapper mapper = new SigPersistenceMapper();
    private final Instant fixedInstant = Instant.parse("2026-09-22T10:00:00Z");
    private final Clock fixedClock = Clock.fixed(fixedInstant, ZoneOffset.UTC);

    private SigEventApplicationService service;

    private UUID companyId;
    private UUID plantId;
    private UUID areaId;
    private UUID workstationId;
    private UUID machineId;
    private UUID workerId;
    private UUID userId;

    private Company company;
    private Plant plant;
    private Area area;
    private Workstation workstation;
    private Machine machine;
    private Worker worker;
    private User user;

    @BeforeEach
    void setUp() {
        service = new SigEventApplicationService(
                eventRepository,
                correctiveActionRepository,
                mapper,
                companyRepository,
                plantRepository,
                areaRepository,
                workstationRepository,
                machineRepository,
                machineAssignmentRepository,
                workerRepository,
                userRepository,
                fixedClock
        );

        companyId = UUID.randomUUID();
        plantId = UUID.randomUUID();
        areaId = UUID.randomUUID();
        workstationId = UUID.randomUUID();
        machineId = UUID.randomUUID();
        workerId = UUID.randomUUID();
        userId = UUID.randomUUID();

        company = new Company(companyId, "ACME", "ACME Corp", "123456789", true, fixedInstant, fixedInstant);
        plant = new Plant(plantId, company, "PL01", "Main Plant", "Desc", "Loc",
                com.mecapro.mes.organization.domain.PlantStatus.ACTIVA, fixedInstant, fixedInstant);
        area = new Area(areaId, plant, "AR01", "Machining",
                com.mecapro.mes.organization.domain.AreaType.MECANIZADO,
                com.mecapro.mes.organization.domain.AreaStatus.ACTIVA, fixedInstant, fixedInstant);
        workstation = new Workstation(workstationId, area, "WS01", "CNC Station",
                com.mecapro.mes.organization.domain.WorkstationType.MAQUINA_CNC,
                com.mecapro.mes.organization.domain.WorkstationStatus.ACTIVA, fixedInstant, fixedInstant);
        machine = new Machine(machineId, company, "M01", "Milling 1", "CNC", "Brand", "Model", "SN123",
                com.mecapro.mes.resources.domain.OperationalStatus.OPERATIVA, true, fixedInstant, fixedInstant);
        worker = new Worker(workerId, company, "EMP01", "John", "Doe", "12345678", true, fixedInstant, fixedInstant);
        user = new User(userId, company, worker, "jdoe", "hash",
                com.mecapro.mes.identity.domain.UserStatus.ACTIVE, fixedInstant, fixedInstant);
    }

    @Test
    @DisplayName("createEvent should validate physical hierarchy, set server reportedAt, and save REPORTED event")
    void createEvent_success() {
        when(companyRepository.existsById(companyId)).thenReturn(true);
        when(plantRepository.findById(plantId)).thenReturn(Optional.of(plant));
        when(areaRepository.findById(areaId)).thenReturn(Optional.of(area));
        when(workstationRepository.findById(workstationId)).thenReturn(Optional.of(workstation));
        when(machineRepository.findById(machineId)).thenReturn(Optional.of(machine));
        when(machineAssignmentRepository.findByMachineIdAndValidToIsNull(machineId)).thenReturn(Optional.empty());
        when(workerRepository.findById(workerId)).thenReturn(Optional.of(worker));
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(eventRepository.save(any(SigEventJpaEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        CreateEventCommand cmd = new CreateEventCommand(
                companyId, plantId, areaId, workstationId, machineId, workerId, userId,
                SigEventType.INCIDENT, SigSeverity.MEDIUM, fixedInstant.minusSeconds(3600),
                "Spill on floor", "Oil spill near milling machine", "Cleaned up with absorbent"
        );

        SigEventDto dto = service.createEvent(cmd);

        assertThat(dto).isNotNull();
        assertThat(dto.status()).isEqualTo(SigEventStatus.REPORTED);
        assertThat(dto.reportedAt()).isEqualTo(fixedInstant);
        assertThat(dto.companyId()).isEqualTo(companyId);
        assertThat(dto.plantId()).isEqualTo(plantId);
        assertThat(dto.title()).isEqualTo("Spill on floor");

        ArgumentCaptor<SigEventJpaEntity> captor = ArgumentCaptor.forClass(SigEventJpaEntity.class);
        verify(eventRepository).save(captor.capture());
        SigEventJpaEntity saved = captor.getValue();
        assertThat(saved.getStatus()).isEqualTo(SigEventStatus.REPORTED);
        assertThat(saved.getReportedAt()).isEqualTo(fixedInstant);
    }

    @Test
    @DisplayName("createEvent should fail if plant does not belong to company")
    void createEvent_plantCompanyMismatch_throws() {
        Company otherCompany = new Company(UUID.randomUUID(), "OTHER", "Other Corp", "987654321", true, fixedInstant, fixedInstant);
        Plant mismatchPlant = new Plant(plantId, otherCompany, "PL01", "Other Plant", "Desc", "Loc",
                com.mecapro.mes.organization.domain.PlantStatus.ACTIVA, fixedInstant, fixedInstant);

        when(companyRepository.existsById(companyId)).thenReturn(true);
        when(plantRepository.findById(plantId)).thenReturn(Optional.of(mismatchPlant));

        CreateEventCommand cmd = new CreateEventCommand(
                companyId, plantId, null, null, null, null, userId,
                SigEventType.INCIDENT, SigSeverity.LOW, fixedInstant,
                "Minor issue", "Description", null
        );

        assertThatThrownBy(() -> service.createEvent(cmd))
                .isInstanceOf(SigValidationException.class)
                .hasMessageContaining("does not belong to company");
    }

    @Test
    @DisplayName("createEvent should fail if area does not belong to plant")
    void createEvent_areaPlantMismatch_throws() {
        Plant otherPlant = new Plant(UUID.randomUUID(), company, "PL02", "Plant 2", "Desc", "Loc",
                com.mecapro.mes.organization.domain.PlantStatus.ACTIVA, fixedInstant, fixedInstant);
        Area mismatchArea = new Area(areaId, otherPlant, "AR01", "Area 1",
                com.mecapro.mes.organization.domain.AreaType.MECANIZADO,
                com.mecapro.mes.organization.domain.AreaStatus.ACTIVA, fixedInstant, fixedInstant);

        when(companyRepository.existsById(companyId)).thenReturn(true);
        when(plantRepository.findById(plantId)).thenReturn(Optional.of(plant));
        when(areaRepository.findById(areaId)).thenReturn(Optional.of(mismatchArea));

        CreateEventCommand cmd = new CreateEventCommand(
                companyId, plantId, areaId, null, null, null, userId,
                SigEventType.INCIDENT, SigSeverity.LOW, fixedInstant,
                "Minor issue", "Description", null
        );

        assertThatThrownBy(() -> service.createEvent(cmd))
                .isInstanceOf(SigValidationException.class)
                .hasMessageContaining("does not belong to plant");
    }

    @Test
    @DisplayName("startInvestigation transitions REPORTED event to UNDER_INVESTIGATION")
    void startInvestigation_success() {
        UUID eventId = UUID.randomUUID();
        SigEvent domain = SigEvent.create(
                eventId, companyId, plantId, areaId, null, null, null, userId,
                SigEventType.SAFETY_OBSERVATION, SigSeverity.HIGH, fixedInstant.minusSeconds(7200),
                fixedInstant.minusSeconds(3600), "Near miss hazard", "Description", null
        );
        SigEventJpaEntity entity = mapper.toJpaEntity(domain, fixedInstant, fixedInstant, 0L);

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(eventRepository.findByIdForUpdate(eventId)).thenReturn(Optional.of(entity));
        when(eventRepository.save(any(SigEventJpaEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        SigEventDto dto = service.startInvestigation(eventId, userId);

        assertThat(dto.status()).isEqualTo(SigEventStatus.UNDER_INVESTIGATION);
        assertThat(dto.investigatedByUserId()).isEqualTo(userId);
    }

    @Test
    @DisplayName("requireActions transitions UNDER_INVESTIGATION event to ACTIONS_PENDING")
    void requireActions_success() {
        UUID eventId = UUID.randomUUID();
        SigEvent domain = SigEvent.create(
                eventId, companyId, plantId, areaId, null, null, null, userId,
                SigEventType.ACCIDENT, SigSeverity.CRITICAL, fixedInstant.minusSeconds(7200),
                fixedInstant.minusSeconds(3600), "Injury", "Description", null
        );
        domain.startInvestigation(userId);
        SigEventJpaEntity entity = mapper.toJpaEntity(domain, fixedInstant, fixedInstant, 1L);

        when(eventRepository.findByIdForUpdate(eventId)).thenReturn(Optional.of(entity));
        when(eventRepository.save(any(SigEventJpaEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        SigEventDto dto = service.requireActions(eventId);

        assertThat(dto.status()).isEqualTo(SigEventStatus.ACTIONS_PENDING);
    }

    @Test
    @DisplayName("dismissEvent transitions event to DISMISSED with recorded reason and server timestamp")
    void dismissEvent_success() {
        UUID eventId = UUID.randomUUID();
        SigEvent domain = SigEvent.create(
                eventId, companyId, plantId, areaId, null, null, null, userId,
                SigEventType.SAFETY_OBSERVATION, SigSeverity.LOW, fixedInstant.minusSeconds(7200),
                fixedInstant.minusSeconds(3600), "False alarm", "Description", null
        );
        SigEventJpaEntity entity = mapper.toJpaEntity(domain, fixedInstant, fixedInstant, 0L);

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(eventRepository.findByIdForUpdate(eventId)).thenReturn(Optional.of(entity));
        when(eventRepository.save(any(SigEventJpaEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        SigEventDto dto = service.dismissEvent(eventId, userId, "Evaluated as false alarm after video review");

        assertThat(dto.status()).isEqualTo(SigEventStatus.DISMISSED);
        assertThat(dto.closedAt()).isEqualTo(fixedInstant);
        assertThat(dto.investigationNotes()).isEqualTo("Evaluated as false alarm after video review");
    }

    @Test
    @DisplayName("closeEvent with all verified/cancelled actions transitions to CLOSED")
    void closeEvent_success_withResolvedActions() {
        UUID eventId = UUID.randomUUID();
        SigEvent domain = SigEvent.create(
                eventId, companyId, plantId, areaId, null, null, null, userId,
                SigEventType.ACCIDENT, SigSeverity.HIGH, fixedInstant.minusSeconds(7200),
                fixedInstant.minusSeconds(3600), "Accident", "Description", null
        );
        domain.startInvestigation(userId);
        domain.requireActions();
        SigEventJpaEntity entity = mapper.toJpaEntity(domain, fixedInstant, fixedInstant, 2L);

        SigCorrectiveAction action1 = SigCorrectiveAction.create(
                UUID.randomUUID(), eventId, "Install guard", workerId, userId, LocalDate.of(2026, 9, 30)
        );
        action1.start();
        action1.complete(fixedInstant.minusSeconds(1000));
        action1.verify(userId, fixedInstant.minusSeconds(500), "Guard verified");

        SigCorrectiveAction action2 = SigCorrectiveAction.create(
                UUID.randomUUID(), eventId, "Redundant check", workerId, userId, LocalDate.of(2026, 9, 30)
        );
        action2.cancel("No longer needed", userId, fixedInstant.minusSeconds(600));

        SigCorrectiveActionJpaEntity actionEntity1 = mapper.toJpaEntity(action1, fixedInstant, fixedInstant, 1L);
        SigCorrectiveActionJpaEntity actionEntity2 = mapper.toJpaEntity(action2, fixedInstant, fixedInstant, 1L);

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(eventRepository.findByIdForUpdate(eventId)).thenReturn(Optional.of(entity));
        when(correctiveActionRepository.findByEventId(eventId)).thenReturn(List.of(actionEntity1, actionEntity2));
        when(eventRepository.save(any(SigEventJpaEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        SigEventDto dto = service.closeEvent(eventId, userId);

        assertThat(dto.status()).isEqualTo(SigEventStatus.CLOSED);
        assertThat(dto.closedAt()).isEqualTo(fixedInstant);
    }

    @Test
    @DisplayName("closeEvent with pending actions fails with PendingCorrectiveActionsException")
    void closeEvent_fails_withUnresolvedActions() {
        UUID eventId = UUID.randomUUID();
        SigEvent domain = SigEvent.create(
                eventId, companyId, plantId, areaId, null, null, null, userId,
                SigEventType.ACCIDENT, SigSeverity.HIGH, fixedInstant.minusSeconds(7200),
                fixedInstant.minusSeconds(3600), "Accident", "Description", null
        );
        domain.startInvestigation(userId);
        domain.requireActions();
        SigEventJpaEntity entity = mapper.toJpaEntity(domain, fixedInstant, fixedInstant, 2L);

        SigCorrectiveAction actionPending = SigCorrectiveAction.create(
                UUID.randomUUID(), eventId, "Install guard", workerId, userId, LocalDate.of(2026, 9, 30)
        );
        SigCorrectiveActionJpaEntity actionEntity = mapper.toJpaEntity(actionPending, fixedInstant, fixedInstant, 0L);

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(eventRepository.findByIdForUpdate(eventId)).thenReturn(Optional.of(entity));
        when(correctiveActionRepository.findByEventId(eventId)).thenReturn(List.of(actionEntity));

        assertThatThrownBy(() -> service.closeEvent(eventId, userId))
                .isInstanceOf(PendingCorrectiveActionsException.class);
    }
}
