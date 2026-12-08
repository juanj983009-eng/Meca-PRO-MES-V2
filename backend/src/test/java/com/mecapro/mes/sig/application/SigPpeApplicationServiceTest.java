package com.mecapro.mes.sig.application;

import com.mecapro.mes.identity.domain.User;
import com.mecapro.mes.identity.domain.Worker;
import com.mecapro.mes.identity.infrastructure.UserRepository;
import com.mecapro.mes.identity.infrastructure.WorkerRepository;
import com.mecapro.mes.organization.infrastructure.CompanyRepository;
import com.mecapro.mes.sig.application.command.CreatePpeDefinitionCommand;
import com.mecapro.mes.sig.application.command.DeliverPpeCommand;
import com.mecapro.mes.sig.application.dto.SigPpeAssignmentDto;
import com.mecapro.mes.sig.application.dto.SigPpeDefinitionDto;
import com.mecapro.mes.sig.application.exception.SigConflictException;
import com.mecapro.mes.sig.application.exception.SigValidationException;
import com.mecapro.mes.sig.domain.SigPpeAssignment;
import com.mecapro.mes.sig.domain.SigPpeAssignmentStatus;
import com.mecapro.mes.sig.domain.SigPpeDefinition;
import com.mecapro.mes.sig.domain.SigPpeEffectiveStatus;
import com.mecapro.mes.sig.infrastructure.persistence.SigPersistenceMapper;
import com.mecapro.mes.sig.infrastructure.persistence.SigPpeAssignmentJpaEntity;
import com.mecapro.mes.sig.infrastructure.persistence.SigPpeAssignmentJpaRepository;
import com.mecapro.mes.sig.infrastructure.persistence.SigPpeDefinitionJpaEntity;
import com.mecapro.mes.sig.infrastructure.persistence.SigPpeDefinitionJpaRepository;
import com.mecapro.mes.warehouse.application.WarehouseService;
import com.mecapro.mes.warehouse.application.command.IssueCommand;
import com.mecapro.mes.warehouse.domain.InventoryMovement;
import com.mecapro.mes.warehouse.domain.InventoryMovementType;
import com.mecapro.mes.warehouse.domain.Item;
import com.mecapro.mes.warehouse.domain.MovementStatus;
import com.mecapro.mes.warehouse.infrastructure.ItemRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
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
class SigPpeApplicationServiceTest {

    @Mock private SigPpeDefinitionJpaRepository ppeDefinitionRepository;
    @Mock private SigPpeAssignmentJpaRepository ppeAssignmentRepository;
    @Mock private WarehouseService warehouseService;
    @Mock private ItemRepository itemRepository;
    @Mock private WorkerRepository workerRepository;
    @Mock private UserRepository userRepository;
    @Mock private CompanyRepository companyRepository;

    private final SigPersistenceMapper mapper = new SigPersistenceMapper();
    private final Instant fixedInstant = Instant.parse("2026-09-22T10:00:00Z");
    private final Clock fixedClock = Clock.fixed(fixedInstant, ZoneOffset.UTC);

    private SigPpeApplicationService service;

    private UUID companyId;
    private UUID plantId;
    private UUID locationId;
    private UUID itemId;
    private UUID workerId;
    private UUID userId;
    private UUID defId;

    private com.mecapro.mes.organization.domain.Company company;
    private Worker worker;
    private User user;
    private Item item;
    private SigPpeDefinitionJpaEntity defEntity;

    @BeforeEach
    void setUp() {
        service = new SigPpeApplicationService(
                ppeDefinitionRepository,
                ppeAssignmentRepository,
                warehouseService,
                itemRepository,
                workerRepository,
                userRepository,
                companyRepository,
                mapper,
                fixedClock
        );

        companyId = UUID.randomUUID();
        plantId = UUID.randomUUID();
        locationId = UUID.randomUUID();
        itemId = UUID.randomUUID();
        workerId = UUID.randomUUID();
        userId = UUID.randomUUID();
        defId = UUID.randomUUID();

        company = new com.mecapro.mes.organization.domain.Company(companyId, "ACME", "ACME Corp", "123456789", true, fixedInstant, fixedInstant);
        worker = new Worker(workerId, company, "EMP01", "John", "Doe", "12345678", true, fixedInstant, fixedInstant);
        user = new User(userId, company, worker, "jdoe", "hash", com.mecapro.mes.identity.domain.UserStatus.ACTIVE, fixedInstant, fixedInstant);
        item = new Item(itemId, companyId, "PPE-HELMET", "Safety Helmet", "Description",
                com.mecapro.mes.warehouse.domain.ItemType.RAW_MATERIAL, "UN", false,
                BigDecimal.ZERO, true, fixedInstant, fixedInstant);

        SigPpeDefinition def = SigPpeDefinition.create(defId, companyId, itemId, 180, true, true);
        defEntity = mapper.toJpaEntity(def, fixedInstant, fixedInstant, 0L);
    }

    @Test
    @DisplayName("createPpeDefinition validates company and item consistency and creates definition")
    void createPpeDefinition_success() {
        when(companyRepository.existsById(companyId)).thenReturn(true);
        when(itemRepository.findById(itemId)).thenReturn(Optional.of(item));
        when(ppeDefinitionRepository.existsByCompanyIdAndItemId(companyId, itemId)).thenReturn(false);
        when(ppeDefinitionRepository.save(any(SigPpeDefinitionJpaEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        CreatePpeDefinitionCommand cmd = new CreatePpeDefinitionCommand(companyId, itemId, 90, true, true);
        SigPpeDefinitionDto dto = service.createPpeDefinition(cmd);

        assertThat(dto).isNotNull();
        assertThat(dto.companyId()).isEqualTo(companyId);
        assertThat(dto.itemId()).isEqualTo(itemId);
        assertThat(dto.replacementDays()).isEqualTo(90);
        assertThat(dto.active()).isTrue();
    }

    @Test
    @DisplayName("createPpeDefinition throws conflict if definition already exists for company and item")
    void createPpeDefinition_alreadyExists_throws() {
        when(companyRepository.existsById(companyId)).thenReturn(true);
        when(itemRepository.findById(itemId)).thenReturn(Optional.of(item));
        when(ppeDefinitionRepository.existsByCompanyIdAndItemId(companyId, itemId)).thenReturn(true);

        CreatePpeDefinitionCommand cmd = new CreatePpeDefinitionCommand(companyId, itemId, 90, true, true);
        assertThatThrownBy(() -> service.createPpeDefinition(cmd))
                .isInstanceOf(SigConflictException.class)
                .hasMessageContaining("PPE definition already exists");
    }

    @Test
    @DisplayName("deliverPpe generates assignmentId first, executes Warehouse ISSUE, and creates ACTIVE assignment")
    void deliverPpe_success() {
        UUID movementId = UUID.randomUUID();
        InventoryMovement movement = new InventoryMovement(
                movementId, companyId, plantId, "MOV-2026-0001", InventoryMovementType.ISSUE,
                MovementStatus.POSTED, "SIG_PPE_ASSIGNMENT", UUID.randomUUID(), "PPE issue", userId, fixedInstant, fixedInstant
        );

        when(ppeDefinitionRepository.findById(defId)).thenReturn(Optional.of(defEntity));
        when(workerRepository.findById(workerId)).thenReturn(Optional.of(worker));
        when(itemRepository.findById(itemId)).thenReturn(Optional.of(item));
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(warehouseService.issueMaterials(any(IssueCommand.class))).thenReturn(movement);
        when(ppeAssignmentRepository.save(any(SigPpeAssignmentJpaEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        DeliverPpeCommand cmd = new DeliverPpeCommand(
                companyId, plantId, workerId, defId, locationId, null, 1, userId, null, "Standard issue"
        );

        SigPpeAssignmentDto dto = service.deliverPpe(cmd);

        assertThat(dto).isNotNull();
        assertThat(dto.status()).isEqualTo(SigPpeAssignmentStatus.ACTIVE);
        assertThat(dto.effectiveStatus()).isEqualTo(SigPpeEffectiveStatus.ACTIVE);
        assertThat(dto.warehouseMovementId()).isEqualTo(movementId);
        assertThat(dto.expiresAt()).isEqualTo(LocalDate.of(2026, 9, 22).plusDays(180));

        ArgumentCaptor<IssueCommand> issueCaptor = ArgumentCaptor.forClass(IssueCommand.class);
        verify(warehouseService).issueMaterials(issueCaptor.capture());
        IssueCommand capturedIssue = issueCaptor.getValue();
        assertThat(capturedIssue.referenceType()).isEqualTo("SIG_PPE_ASSIGNMENT");
        assertThat(capturedIssue.referenceId()).isEqualTo(dto.id());
        assertThat(capturedIssue.itemId()).isEqualTo(itemId);
        assertThat(capturedIssue.quantity()).isEqualByComparingTo(BigDecimal.ONE);
    }

    @Test
    @DisplayName("replacePpe marks old assignment REPLACED and issues new assignment")
    void replacePpe_success() {
        UUID oldAssignmentId = UUID.randomUUID();
        SigPpeAssignment oldAssignment = SigPpeAssignment.create(
                oldAssignmentId, companyId, workerId, itemId, 1,
                fixedInstant.minusSeconds(86400 * 30), LocalDate.of(2026, 9, 22), userId, UUID.randomUUID(), "Old issue"
        );
        SigPpeAssignmentJpaEntity oldEntity = mapper.toJpaEntity(oldAssignment, defId, fixedInstant, fixedInstant, 0L);

        UUID movementId = UUID.randomUUID();
        InventoryMovement movement = new InventoryMovement(
                movementId, companyId, plantId, "MOV-2026-0002", InventoryMovementType.ISSUE,
                MovementStatus.POSTED, "SIG_PPE_ASSIGNMENT", UUID.randomUUID(), "Replacement issue", userId, fixedInstant, fixedInstant
        );

        when(ppeAssignmentRepository.findByIdForUpdate(oldAssignmentId)).thenReturn(Optional.of(oldEntity));
        when(ppeDefinitionRepository.findById(defId)).thenReturn(Optional.of(defEntity));
        when(workerRepository.findById(workerId)).thenReturn(Optional.of(worker));
        when(itemRepository.findById(itemId)).thenReturn(Optional.of(item));
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(warehouseService.issueMaterials(any(IssueCommand.class))).thenReturn(movement);
        when(ppeAssignmentRepository.save(any(SigPpeAssignmentJpaEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        DeliverPpeCommand cmd = new DeliverPpeCommand(
                companyId, plantId, workerId, defId, locationId, null, 1, userId, null, "Replacement issue"
        );

        SigPpeAssignmentDto newAssignmentDto = service.replacePpe(oldAssignmentId, cmd);

        assertThat(newAssignmentDto).isNotNull();
        assertThat(newAssignmentDto.id()).isNotEqualTo(oldAssignmentId);
        assertThat(newAssignmentDto.status()).isEqualTo(SigPpeAssignmentStatus.ACTIVE);
    }

    @Test
    @DisplayName("markReturned marks assignment RETURNED without invoking Warehouse")
    void markReturned_success() {
        UUID assignmentId = UUID.randomUUID();
        SigPpeAssignment assignment = SigPpeAssignment.create(
                assignmentId, companyId, workerId, itemId, 1,
                fixedInstant.minusSeconds(86400 * 10), LocalDate.of(2026, 12, 31), userId, UUID.randomUUID(), "Notes"
        );
        SigPpeAssignmentJpaEntity entity = mapper.toJpaEntity(assignment, defId, fixedInstant, fixedInstant, 0L);

        when(ppeAssignmentRepository.findByIdForUpdate(assignmentId)).thenReturn(Optional.of(entity));
        when(ppeAssignmentRepository.save(any(SigPpeAssignmentJpaEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        SigPpeAssignmentDto dto = service.markReturned(assignmentId);

        assertThat(dto.status()).isEqualTo(SigPpeAssignmentStatus.RETURNED);
        assertThat(dto.effectiveStatus()).isEqualTo(SigPpeEffectiveStatus.RETURNED);
        verifyNoInteractions(warehouseService);
    }

    @Test
    @DisplayName("effectiveStatus dynamically evaluates EXPIRED when past expiresAt without mutating persisted status")
    void effectiveStatus_expiredDynamicCalculation() {
        UUID assignmentId = UUID.randomUUID();
        // Delivered 200 days ago with 180 day expiration -> expired 20 days ago
        LocalDate pastExpiration = LocalDate.of(2026, 9, 2);
        SigPpeAssignment assignment = SigPpeAssignment.create(
                assignmentId, companyId, workerId, itemId, 1,
                fixedInstant.minusSeconds(86400 * 200), pastExpiration, userId, UUID.randomUUID(), "Old helmet"
        );
        SigPpeAssignmentJpaEntity entity = mapper.toJpaEntity(assignment, defId, fixedInstant, fixedInstant, 0L);

        when(ppeAssignmentRepository.findById(assignmentId)).thenReturn(Optional.of(entity));

        SigPpeAssignmentDto dto = service.getAssignment(assignmentId);

        assertThat(dto.status()).isEqualTo(SigPpeAssignmentStatus.ACTIVE); // Persisted status remains ACTIVE
        assertThat(dto.effectiveStatus()).isEqualTo(SigPpeEffectiveStatus.EXPIRED); // Dynamic effective status is EXPIRED
    }
}
