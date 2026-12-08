package com.mecapro.mes.production.application;

import com.mecapro.mes.identity.domain.User;
import com.mecapro.mes.identity.infrastructure.UserRepository;
import com.mecapro.mes.organization.domain.Company;
import com.mecapro.mes.organization.domain.Plant;
import com.mecapro.mes.organization.domain.PlantStatus;
import com.mecapro.mes.organization.infrastructure.CompanyRepository;
import com.mecapro.mes.organization.infrastructure.PlantRepository;
import com.mecapro.mes.production.domain.WorkOrder;
import com.mecapro.mes.production.domain.WorkOrderOrigin;
import com.mecapro.mes.production.domain.exception.OrganizationalConsistencyException;
import com.mecapro.mes.production.infrastructure.CustomerRepository;
import com.mecapro.mes.production.infrastructure.HpRepository;
import com.mecapro.mes.production.infrastructure.OperationRepository;
import com.mecapro.mes.production.infrastructure.WorkOrderRepository;
import com.mecapro.mes.warehouse.domain.Item;
import com.mecapro.mes.warehouse.domain.ItemType;
import com.mecapro.mes.warehouse.infrastructure.ItemRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WorkOrderServiceTest {

    @Mock
    private WorkOrderRepository workOrderRepository;
    @Mock
    private HpRepository hpRepository;
    @Mock
    private OperationRepository operationRepository;
    @Mock
    private CompanyRepository companyRepository;
    @Mock
    private PlantRepository plantRepository;
    @Mock
    private CustomerRepository customerRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private ItemRepository itemRepository;

    private WorkOrderService workOrderService;

    private Company company;
    private Plant plant;
    private User user;

    @BeforeEach
    void setUp() {
        workOrderService = new WorkOrderService(
                workOrderRepository,
                hpRepository,
                operationRepository,
                companyRepository,
                plantRepository,
                customerRepository,
                userRepository,
                itemRepository
        );

        UUID companyId = UUID.randomUUID();
        company = new Company(companyId, "CMP-01", "Meca-PRO SA", "TAX-123", true, Instant.now(), Instant.now());
        plant = new Plant(UUID.randomUUID(), company, "PL-01", "Planta Principal", "Desc", "Dir", PlantStatus.ACTIVA, Instant.now(), Instant.now());
        user = org.mockito.Mockito.mock(User.class);
    }

    private Item createTestItem(UUID itemId, UUID companyId, ItemType itemType, boolean active) {
        return new Item(
                itemId,
                companyId,
                "ITM-" + itemType.name(),
                "Item " + itemType.name(),
                "Description",
                itemType,
                "UND",
                false,
                BigDecimal.ZERO,
                active,
                Instant.now(),
                Instant.now()
        );
    }

    @Test
    @DisplayName("createWorkOrder propagates explicit itemId to WorkOrder entity")
    void createWorkOrderWithValidItemIdPropagatesToWorkOrder() {
        UUID itemId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        Item item = createTestItem(itemId, company.getId(), ItemType.FINISHED_GOOD, true);

        when(companyRepository.findById(company.getId())).thenReturn(Optional.of(company));
        when(plantRepository.findById(plant.getId())).thenReturn(Optional.of(plant));
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(itemRepository.findById(itemId)).thenReturn(Optional.of(item));
        when(workOrderRepository.existsByCompanyIdAndCode(company.getId(), "WO-TEST-001")).thenReturn(false);
        when(workOrderRepository.save(any(WorkOrder.class))).thenAnswer(invocation -> invocation.getArgument(0));

        WorkOrder created = workOrderService.createWorkOrder(
                company.getId(),
                plant.getId(),
                null,
                "WO-TEST-001",
                itemId,
                WorkOrderOrigin.INTERNAL,
                "REF-01",
                "Work order description",
                new BigDecimal("50.000"),
                "UND",
                Instant.now(),
                LocalDate.now().plusDays(10),
                userId
        );

        assertThat(created).isNotNull();
        assertThat(created.getItemId()).isEqualTo(itemId);

        ArgumentCaptor<WorkOrder> captor = ArgumentCaptor.forClass(WorkOrder.class);
        verify(workOrderRepository).save(captor.capture());
        assertThat(captor.getValue().getItemId()).isEqualTo(itemId);
    }

    @Test
    @DisplayName("createWorkOrder rejects null itemId with NullPointerException")
    void createWorkOrderWithNullItemIdThrowsNullPointerException() {
        UUID userId = UUID.randomUUID();

        when(companyRepository.findById(company.getId())).thenReturn(Optional.of(company));
        when(plantRepository.findById(plant.getId())).thenReturn(Optional.of(plant));
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> workOrderService.createWorkOrder(
                company.getId(),
                plant.getId(),
                null,
                "WO-TEST-002",
                null,
                WorkOrderOrigin.INTERNAL,
                "REF-02",
                "Work order description",
                new BigDecimal("50.000"),
                "UND",
                Instant.now(),
                LocalDate.now().plusDays(10),
                userId
        )).isInstanceOf(NullPointerException.class)
          .hasMessageContaining("itemId must not be null");
    }

    @Test
    @DisplayName("Case A: createWorkOrder with valid FINISHED_GOOD belonging to company succeeds")
    void caseA_createWorkOrderWithFinishedGoodSucceeds() {
        UUID itemId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        Item item = createTestItem(itemId, company.getId(), ItemType.FINISHED_GOOD, true);

        when(companyRepository.findById(company.getId())).thenReturn(Optional.of(company));
        when(plantRepository.findById(plant.getId())).thenReturn(Optional.of(plant));
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(itemRepository.findById(itemId)).thenReturn(Optional.of(item));
        when(workOrderRepository.existsByCompanyIdAndCode(company.getId(), "WO-FG-001")).thenReturn(false);
        when(workOrderRepository.save(any(WorkOrder.class))).thenAnswer(invocation -> invocation.getArgument(0));

        WorkOrder created = workOrderService.createWorkOrder(
                company.getId(),
                plant.getId(),
                null,
                "WO-FG-001",
                itemId,
                WorkOrderOrigin.INTERNAL,
                "REF-FG",
                "Finished good work order",
                new BigDecimal("10.000"),
                "UND",
                Instant.now(),
                LocalDate.now().plusDays(5),
                userId
        );

        assertThat(created).isNotNull();
        assertThat(created.getItemId()).isEqualTo(itemId);
    }

    @Test
    @DisplayName("Case B: createWorkOrder with valid WIP belonging to company succeeds")
    void caseB_createWorkOrderWithWipSucceeds() {
        UUID itemId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        Item item = createTestItem(itemId, company.getId(), ItemType.WIP, true);

        when(companyRepository.findById(company.getId())).thenReturn(Optional.of(company));
        when(plantRepository.findById(plant.getId())).thenReturn(Optional.of(plant));
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(itemRepository.findById(itemId)).thenReturn(Optional.of(item));
        when(workOrderRepository.existsByCompanyIdAndCode(company.getId(), "WO-WIP-001")).thenReturn(false);
        when(workOrderRepository.save(any(WorkOrder.class))).thenAnswer(invocation -> invocation.getArgument(0));

        WorkOrder created = workOrderService.createWorkOrder(
                company.getId(),
                plant.getId(),
                null,
                "WO-WIP-001",
                itemId,
                WorkOrderOrigin.INTERNAL,
                "REF-WIP",
                "WIP work order",
                new BigDecimal("25.000"),
                "UND",
                Instant.now(),
                LocalDate.now().plusDays(5),
                userId
        );

        assertThat(created).isNotNull();
        assertThat(created.getItemId()).isEqualTo(itemId);
    }

    @Test
    @DisplayName("Case C: createWorkOrder with non-existent itemId throws NoSuchElementException")
    void caseC_createWorkOrderWithNonExistentItemThrowsNoSuchElementException() {
        UUID itemId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        when(companyRepository.findById(company.getId())).thenReturn(Optional.of(company));
        when(plantRepository.findById(plant.getId())).thenReturn(Optional.of(plant));
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(itemRepository.findById(itemId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> workOrderService.createWorkOrder(
                company.getId(),
                plant.getId(),
                null,
                "WO-NONEXISTENT",
                itemId,
                WorkOrderOrigin.INTERNAL,
                "REF-01",
                "Description",
                new BigDecimal("10.000"),
                "UND",
                Instant.now(),
                LocalDate.now().plusDays(5),
                userId
        )).isInstanceOf(NoSuchElementException.class)
          .hasMessageContaining("Item not found");
    }

    @Test
    @DisplayName("Case D: createWorkOrder with inactive Item throws IllegalStateException")
    void caseD_createWorkOrderWithInactiveItemThrowsIllegalStateException() {
        UUID itemId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        Item item = createTestItem(itemId, company.getId(), ItemType.FINISHED_GOOD, false);

        when(companyRepository.findById(company.getId())).thenReturn(Optional.of(company));
        when(plantRepository.findById(plant.getId())).thenReturn(Optional.of(plant));
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(itemRepository.findById(itemId)).thenReturn(Optional.of(item));

        assertThatThrownBy(() -> workOrderService.createWorkOrder(
                company.getId(),
                plant.getId(),
                null,
                "WO-INACTIVE",
                itemId,
                WorkOrderOrigin.INTERNAL,
                "REF-01",
                "Description",
                new BigDecimal("10.000"),
                "UND",
                Instant.now(),
                LocalDate.now().plusDays(5),
                userId
        )).isInstanceOf(IllegalStateException.class)
          .hasMessageContaining("Item is not active");
    }

    @Test
    @DisplayName("Case E: createWorkOrder with Item belonging to different company throws OrganizationalConsistencyException")
    void caseE_createWorkOrderWithCrossCompanyItemThrowsOrganizationalConsistencyException() {
        UUID itemId = UUID.randomUUID();
        UUID otherCompanyId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        Item item = createTestItem(itemId, otherCompanyId, ItemType.FINISHED_GOOD, true);

        when(companyRepository.findById(company.getId())).thenReturn(Optional.of(company));
        when(plantRepository.findById(plant.getId())).thenReturn(Optional.of(plant));
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(itemRepository.findById(itemId)).thenReturn(Optional.of(item));

        assertThatThrownBy(() -> workOrderService.createWorkOrder(
                company.getId(),
                plant.getId(),
                null,
                "WO-CROSS-COMP",
                itemId,
                WorkOrderOrigin.INTERNAL,
                "REF-01",
                "Description",
                new BigDecimal("10.000"),
                "UND",
                Instant.now(),
                LocalDate.now().plusDays(5),
                userId
        )).isInstanceOf(OrganizationalConsistencyException.class)
          .hasMessageContaining("Item company does not match work order company");
    }

    @Test
    @DisplayName("Case F: createWorkOrder with Item of type RAW_MATERIAL throws IllegalArgumentException")
    void caseF_createWorkOrderWithRawMaterialThrowsIllegalArgumentException() {
        UUID itemId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        Item item = createTestItem(itemId, company.getId(), ItemType.RAW_MATERIAL, true);

        when(companyRepository.findById(company.getId())).thenReturn(Optional.of(company));
        when(plantRepository.findById(plant.getId())).thenReturn(Optional.of(plant));
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(itemRepository.findById(itemId)).thenReturn(Optional.of(item));

        assertThatThrownBy(() -> workOrderService.createWorkOrder(
                company.getId(),
                plant.getId(),
                null,
                "WO-RAW-MAT",
                itemId,
                WorkOrderOrigin.INTERNAL,
                "REF-01",
                "Description",
                new BigDecimal("10.000"),
                "UND",
                Instant.now(),
                LocalDate.now().plusDays(5),
                userId
        )).isInstanceOf(IllegalArgumentException.class)
          .hasMessageContaining("Manufactured item must be of type FINISHED_GOOD or WIP");
    }

    @Test
    @DisplayName("Case G: createWorkOrder with Item of type COMPONENT throws IllegalArgumentException")
    void caseG_createWorkOrderWithComponentThrowsIllegalArgumentException() {
        UUID itemId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        Item item = createTestItem(itemId, company.getId(), ItemType.COMPONENT, true);

        when(companyRepository.findById(company.getId())).thenReturn(Optional.of(company));
        when(plantRepository.findById(plant.getId())).thenReturn(Optional.of(plant));
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(itemRepository.findById(itemId)).thenReturn(Optional.of(item));

        assertThatThrownBy(() -> workOrderService.createWorkOrder(
                company.getId(),
                plant.getId(),
                null,
                "WO-COMPONENT",
                itemId,
                WorkOrderOrigin.INTERNAL,
                "REF-01",
                "Description",
                new BigDecimal("10.000"),
                "UND",
                Instant.now(),
                LocalDate.now().plusDays(5),
                userId
        )).isInstanceOf(IllegalArgumentException.class)
          .hasMessageContaining("Manufactured item must be of type FINISHED_GOOD or WIP");
    }

    @Test
    @DisplayName("Case H: createWorkOrder with Item of type TOOLING throws IllegalArgumentException")
    void caseH_createWorkOrderWithToolingThrowsIllegalArgumentException() {
        UUID itemId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        Item item = createTestItem(itemId, company.getId(), ItemType.TOOLING, true);

        when(companyRepository.findById(company.getId())).thenReturn(Optional.of(company));
        when(plantRepository.findById(plant.getId())).thenReturn(Optional.of(plant));
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(itemRepository.findById(itemId)).thenReturn(Optional.of(item));

        assertThatThrownBy(() -> workOrderService.createWorkOrder(
                company.getId(),
                plant.getId(),
                null,
                "WO-TOOLING",
                itemId,
                WorkOrderOrigin.INTERNAL,
                "REF-01",
                "Description",
                new BigDecimal("10.000"),
                "UND",
                Instant.now(),
                LocalDate.now().plusDays(5),
                userId
        )).isInstanceOf(IllegalArgumentException.class)
          .hasMessageContaining("Manufactured item must be of type FINISHED_GOOD or WIP");
    }

    @Test
    @DisplayName("Case I: createWorkOrder with Item of type CONSUMABLE throws IllegalArgumentException")
    void caseI_createWorkOrderWithConsumableThrowsIllegalArgumentException() {
        UUID itemId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        Item item = createTestItem(itemId, company.getId(), ItemType.CONSUMABLE, true);

        when(companyRepository.findById(company.getId())).thenReturn(Optional.of(company));
        when(plantRepository.findById(plant.getId())).thenReturn(Optional.of(plant));
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(itemRepository.findById(itemId)).thenReturn(Optional.of(item));

        assertThatThrownBy(() -> workOrderService.createWorkOrder(
                company.getId(),
                plant.getId(),
                null,
                "WO-CONSUMABLE",
                itemId,
                WorkOrderOrigin.INTERNAL,
                "REF-01",
                "Description",
                new BigDecimal("10.000"),
                "UND",
                Instant.now(),
                LocalDate.now().plusDays(5),
                userId
        )).isInstanceOf(IllegalArgumentException.class)
          .hasMessageContaining("Manufactured item must be of type FINISHED_GOOD or WIP");
    }

    @Test
    @DisplayName("WorkOrderService must NOT contain DEFAULT_ITEM_ID constant or field")
    void noDefaultItemIdConstantInWorkOrderService() {
        Field[] declaredFields = WorkOrderService.class.getDeclaredFields();
        boolean hasDefaultItemId = Arrays.stream(declaredFields)
                .anyMatch(f -> "DEFAULT_ITEM_ID".equals(f.getName()));

        assertThat(hasDefaultItemId)
                .withFailMessage("WorkOrderService must not define DEFAULT_ITEM_ID")
                .isFalse();
    }
}
