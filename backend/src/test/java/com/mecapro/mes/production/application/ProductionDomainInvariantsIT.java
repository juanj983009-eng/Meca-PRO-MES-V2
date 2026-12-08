package com.mecapro.mes.production.application;

import com.mecapro.mes.identity.domain.User;
import com.mecapro.mes.identity.domain.UserStatus;
import com.mecapro.mes.identity.infrastructure.UserRepository;
import com.mecapro.mes.infrastructure.PostgresContainerBase;
import com.mecapro.mes.organization.domain.Company;
import com.mecapro.mes.organization.domain.Plant;
import com.mecapro.mes.organization.domain.PlantStatus;
import com.mecapro.mes.organization.infrastructure.CompanyRepository;
import com.mecapro.mes.organization.infrastructure.PlantRepository;
import com.mecapro.mes.production.domain.Customer;
import com.mecapro.mes.production.domain.CustomerStatus;
import com.mecapro.mes.production.domain.Hp;
import com.mecapro.mes.production.domain.HpPriority;
import com.mecapro.mes.production.domain.HpStatus;
import com.mecapro.mes.production.domain.Operation;
import com.mecapro.mes.production.domain.OperationStatus;
import com.mecapro.mes.production.domain.WorkOrder;
import com.mecapro.mes.production.domain.WorkOrderOrigin;
import com.mecapro.mes.production.domain.WorkOrderStatus;
import com.mecapro.mes.production.domain.exception.InvalidSequenceException;
import com.mecapro.mes.production.domain.exception.InvalidStateTransitionException;
import com.mecapro.mes.production.domain.exception.OrderFrozenException;
import com.mecapro.mes.production.domain.exception.OrganizationalConsistencyException;
import com.mecapro.mes.production.domain.exception.QuantityExceededException;
import com.mecapro.mes.production.domain.exception.UnitOfMeasureMismatchException;
import com.mecapro.mes.production.infrastructure.CustomerRepository;
import com.mecapro.mes.production.infrastructure.HpRepository;
import com.mecapro.mes.production.infrastructure.OperationRepository;
import com.mecapro.mes.production.infrastructure.WorkOrderRepository;
import com.mecapro.mes.resources.domain.Capability;
import com.mecapro.mes.resources.infrastructure.CapabilityRepository;
import com.mecapro.mes.warehouse.domain.Item;
import com.mecapro.mes.warehouse.domain.ItemType;
import com.mecapro.mes.warehouse.infrastructure.ItemRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Task 4 - Production Domain Invariants and Application Services IT")
class ProductionDomainInvariantsIT extends PostgresContainerBase {

    @Autowired private CompanyRepository companyRepository;
    @Autowired private PlantRepository plantRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private CapabilityRepository capabilityRepository;

    @Autowired private CustomerRepository customerRepository;
    @Autowired private WorkOrderRepository workOrderRepository;
    @Autowired private ItemRepository itemRepository;
    @Autowired private HpRepository hpRepository;
    @Autowired private OperationRepository operationRepository;

    @Autowired private WorkOrderService workOrderService;
    @Autowired private HpService hpService;
    @Autowired private OperationService operationService;

    private Company company;
    private Item item;
    private Plant plant;
    private User user;
    private Customer customer;
    private Capability capTorno;
    private Capability capFresa;

    @BeforeEach
    void setUp() {
        Instant now = Instant.now();
        String suffix = UUID.randomUUID().toString().substring(0, 8);

        company = companyRepository.save(new Company(
                UUID.randomUUID(), "CMP-" + suffix, "Company " + suffix, "TAX-" + suffix, true, now, now
        ));

        item = itemRepository.save(new Item(
                UUID.randomUUID(), company.getId(), "ITM-" + suffix, "Item Invariants " + suffix, "Desc",
                ItemType.FINISHED_GOOD, "PIECE", false, BigDecimal.ZERO, true, now, now
        ));

        plant = plantRepository.save(new Plant(
                UUID.randomUUID(), company, "PL-" + suffix, "Planta 2 Mecanizado", "Desc", "Loc",
                PlantStatus.ACTIVA, now, now
        ));

        user = userRepository.save(new User(
                UUID.randomUUID(), company, null, "supervisor." + suffix, "pwd_hash", UserStatus.ACTIVE, now, now
        ));

        customer = customerRepository.save(new Customer(
                UUID.randomUUID(), company, "CLI-" + suffix, "Cliente Minero S.A.", "RUC-" + suffix,
                CustomerStatus.ACTIVE, now, now
        ));

        capTorno = capabilityRepository.save(new Capability(
                UUID.randomUUID(), "CAP-TORNO-" + suffix, "Torneado CNC", "Capacidad Torno", now
        ));
        capFresa = capabilityRepository.save(new Capability(
                UUID.randomUUID(), "CAP-FRESA-" + suffix, "Fresado 4 Ejes", "Capacidad Fresa", now
        ));
    }

    // ==========================================
    // 1. INV-PROD-001: WorkOrder DRAFT y Positividad
    // ==========================================

    @Test
    @DisplayName("INV-PROD-001: Toda nueva WorkOrder nace en estado DRAFT")
    void invProd001_workOrderIsCreatedInDraftStatus() {
        WorkOrder wo = workOrderService.createWorkOrder(
                company.getId(), plant.getId(), customer.getId(), "OT-DRAFT-01",
                item.getId(),
                WorkOrderOrigin.EXTERNAL, "OC-100", "Fabricación de bujes",
                new BigDecimal("50.000"), "PIECE", Instant.now(), LocalDate.now().plusDays(10),
                user.getId()
        );

        assertThat(wo.getStatus()).isEqualTo(WorkOrderStatus.DRAFT);
        assertThat(wo.getCode()).isEqualTo("OT-DRAFT-01");
        assertThat(wo.getRequestedQty()).isEqualByComparingTo("50.000");
    }

    @Test
    @DisplayName("INV-PROD-001: Cantidad solicitada en WorkOrder debe ser estrictamente positiva (> 0)")
    void invProd001_requestedQtyMustBePositive() {
        assertThatThrownBy(() -> workOrderService.createWorkOrder(
                company.getId(), plant.getId(), customer.getId(), "OT-ZERO-QTY",
                item.getId(),
                WorkOrderOrigin.EXTERNAL, null, "Descripción",
                BigDecimal.ZERO, "PIECE", Instant.now(), null, user.getId()
        )).isInstanceOf(QuantityExceededException.class)
          .hasMessageContaining("greater than zero");

        assertThatThrownBy(() -> workOrderService.createWorkOrder(
                company.getId(), plant.getId(), customer.getId(), "OT-NEG-QTY",
                item.getId(),
                WorkOrderOrigin.EXTERNAL, null, "Descripción",
                new BigDecimal("-5.000"), "PIECE", Instant.now(), null, user.getId()
        )).isInstanceOf(QuantityExceededException.class)
          .hasMessageContaining("greater than zero");
    }

    // ==========================================
    // 2. Consistencia Organizacional Básica
    // ==========================================

    @Test
    @DisplayName("Consistencia Org: Planta debe pertenecer a la misma Company de la WorkOrder")
    void orgConsistency_workOrderMustMatchPlantCompany() {
        Company otherCompany = companyRepository.save(new Company(
                UUID.randomUUID(), "CMP-OTHER", "Other Company", "TAX-OTHER", true, Instant.now(), Instant.now()
        ));
        Plant otherPlant = plantRepository.save(new Plant(
                UUID.randomUUID(), otherCompany, "PL-OTHER", "Planta Otra", "Desc", "Loc",
                PlantStatus.ACTIVA, Instant.now(), Instant.now()
        ));

        assertThatThrownBy(() -> workOrderService.createWorkOrder(
                company.getId(), otherPlant.getId(), null, "OT-MISMATCH-PLANT",
                item.getId(),
                WorkOrderOrigin.INTERNAL, null, "Descripción",
                new BigDecimal("10.000"), "PIECE", Instant.now(), null, user.getId()
        )).isInstanceOf(OrganizationalConsistencyException.class)
          .hasMessageContaining("company");
    }

    @Test
    @DisplayName("Consistencia Org: Si customer != null, debe pertenecer a la misma Company de la WorkOrder")
    void orgConsistency_workOrderMustMatchCustomerCompany() {
        Company otherCompany = companyRepository.save(new Company(
                UUID.randomUUID(), "CMP-DIFF", "Different Company", "TAX-DIFF", true, Instant.now(), Instant.now()
        ));
        Customer otherCustomer = customerRepository.save(new Customer(
                UUID.randomUUID(), otherCompany, "CLI-DIFF", "Cliente Diferente", "TAX-D",
                CustomerStatus.ACTIVE, Instant.now(), Instant.now()
        ));

        assertThatThrownBy(() -> workOrderService.createWorkOrder(
                company.getId(), plant.getId(), otherCustomer.getId(), "OT-MISMATCH-CUST",
                item.getId(),
                WorkOrderOrigin.EXTERNAL, null, "Descripción",
                new BigDecimal("10.000"), "PIECE", Instant.now(), null, user.getId()
        )).isInstanceOf(OrganizationalConsistencyException.class)
          .hasMessageContaining("company");
    }

    @Test
    @DisplayName("Consistencia Org: WorkOrder interna permite customer null")
    void orgConsistency_internalWorkOrderAllowsNullCustomer() {
        WorkOrder wo = workOrderService.createWorkOrder(
                company.getId(), plant.getId(), null, "OT-INTERNAL-01",
                item.getId(),
                WorkOrderOrigin.INTERNAL, null, "Mantenimiento matriz",
                new BigDecimal("5.000"), "PIECE", Instant.now(), null, user.getId()
        );

        assertThat(wo.getCustomer()).isNull();
        assertThat(wo.getOrigin()).isEqualTo(WorkOrderOrigin.INTERNAL);
    }

    // ==========================================
    // 3. INV-PROD-002: Balance de Desglose de Cantidades
    // ==========================================

    @Test
    @DisplayName("INV-PROD-002: Cantidad planificada de HP debe ser estrictamente positiva (> 0)")
    void invProd002_plannedQtyMustBePositive() {
        WorkOrder wo = createDraftWorkOrder("OT-BAL-POS", new BigDecimal("20.000"));

        assertThatThrownBy(() -> hpService.createHp(
                wo.getId(), "HP-POS-01", 1, BigDecimal.ZERO, "PIECE",
                HpPriority.NORMAL, "Desc", user.getId()
        )).isInstanceOf(QuantityExceededException.class)
          .hasMessageContaining("greater than zero");
    }

    @Test
    @DisplayName("INV-PROD-002: Desglose exacto de cantidades permitidas (sum(HP) == requested_qty)")
    void invProd002_hpAllocationsCanEqualRequestedQty() {
        WorkOrder wo = createDraftWorkOrder("OT-BAL-EXACT", new BigDecimal("40.000"));

        Hp hp1 = hpService.createHp(wo.getId(), "HP-EX-01", 1, new BigDecimal("15.000"), "PIECE", HpPriority.NORMAL, "Lote 1", user.getId());
        Hp hp2 = hpService.createHp(wo.getId(), "HP-EX-02", 2, new BigDecimal("25.000"), "PIECE", HpPriority.NORMAL, "Lote 2", user.getId());

        assertThat(hp1.getPlannedQty()).isEqualByComparingTo("15.000");
        assertThat(hp2.getPlannedQty()).isEqualByComparingTo("25.000");
        assertThat(hpRepository.sumActivePlannedQtyByWorkOrderId(wo.getId())).isEqualByComparingTo("40.000");
    }

    @Test
    @DisplayName("INV-PROD-002: Intento de superar requested_qty lanza QuantityExceededException")
    void invProd002_hpAllocationsCannotExceedRequestedQty() {
        WorkOrder wo = createDraftWorkOrder("OT-BAL-OVER", new BigDecimal("10.000"));

        hpService.createHp(wo.getId(), "HP-OV-01", 1, new BigDecimal("6.000"), "PIECE", HpPriority.NORMAL, "Lote 1", user.getId());

        assertThatThrownBy(() -> hpService.createHp(
                wo.getId(), "HP-OV-02", 2, new BigDecimal("5.000"), "PIECE",
                HpPriority.NORMAL, "Lote 2", user.getId()
        )).isInstanceOf(QuantityExceededException.class)
          .hasMessageContaining("exceeds requested quantity");
    }

    @Test
    @DisplayName("INV-PROD-002: Modificar cantidad de HP valida el límite global de la WorkOrder")
    void invProd002_updatingHpQuantityEnforcesRequestedQtyLimit() {
        WorkOrder wo = createDraftWorkOrder("OT-BAL-UPD", new BigDecimal("20.000"));
        Hp hp1 = hpService.createHp(wo.getId(), "HP-U-01", 1, new BigDecimal("10.000"), "PIECE", HpPriority.NORMAL, "Lote 1", user.getId());
        Hp hp2 = hpService.createHp(wo.getId(), "HP-U-02", 2, new BigDecimal("8.000"), "PIECE", HpPriority.NORMAL, "Lote 2", user.getId());

        // Modificación válida: 10 -> 12 (12 + 8 = 20 <= 20)
        Hp updated = hpService.updateHp(hp1.getId(), new BigDecimal("12.000"), "Actualización");
        assertThat(updated.getPlannedQty()).isEqualByComparingTo("12.000");

        // Modificación inválida: 12 -> 13 (13 + 8 = 21 > 20)
        assertThatThrownBy(() -> hpService.updateHp(hp1.getId(), new BigDecimal("13.000"), "Exceso"))
                .isInstanceOf(QuantityExceededException.class)
                .hasMessageContaining("exceeds requested quantity");
    }

    @Test
    @DisplayName("INV-PROD-002: Cancelar una HP libera su cantidad para nuevas HPs")
    void invProd002_cancelledHpFreesQuantityForNewHp() {
        WorkOrder wo = createDraftWorkOrder("OT-BAL-CANCEL", new BigDecimal("20.000"));
        Hp hp1 = hpService.createHp(wo.getId(), "HP-C-01", 1, new BigDecimal("10.000"), "PIECE", HpPriority.NORMAL, "Lote 1", user.getId());
        Hp hp2 = hpService.createHp(wo.getId(), "HP-C-02", 2, new BigDecimal("10.000"), "PIECE", HpPriority.NORMAL, "Lote 2", user.getId());

        // Cancelar HP2 libera 10 piezas
        hpService.cancelHp(hp2.getId(), "Lote descartado por cambio de especificación", user.getId());

        // Ahora es posible crear HP3 de 10 piezas
        Hp hp3 = hpService.createHp(wo.getId(), "HP-C-03", 3, new BigDecimal("10.000"), "PIECE", HpPriority.NORMAL, "Lote 3", user.getId());
        assertThat(hp3.getPlannedQty()).isEqualByComparingTo("10.000");
    }

    @Test
    @DisplayName("INV-PROD-002 (Race-Safety): Pessimistic write lock en WorkOrder previene race condition concurrente")
    void invProd002_pessimisticLockPreventsConcurrentQuantityExceededRace() throws Exception {
        WorkOrder wo = createDraftWorkOrder("OT-CONCURRENCY", new BigDecimal("10.000"));

        int threads = 2;
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch readyLatch = new CountDownLatch(threads);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(threads);

        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger failureCount = new AtomicInteger(0);

        for (int i = 1; i <= threads; i++) {
            final int seq = i;
            executor.submit(() -> {
                readyLatch.countDown();
                try {
                    startLatch.await();
                    // Cada thread intenta crear una HP de 6 piezas (total = 12 > 10)
                    hpService.createHp(
                            wo.getId(), "HP-CONC-" + seq, seq, new BigDecimal("6.000"),
                            "PIECE", HpPriority.NORMAL, "Concurrente", user.getId()
                    );
                    successCount.incrementAndGet();
                } catch (QuantityExceededException e) {
                    failureCount.incrementAndGet();
                } catch (Exception e) {
                    failureCount.incrementAndGet();
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        readyLatch.await(5, TimeUnit.SECONDS);
        startLatch.countDown();
        doneLatch.await(10, TimeUnit.SECONDS);
        executor.shutdown();

        // Exactamente 1 thread debe haber tenido éxito y el otro fallar por INV-PROD-002
        assertThat(successCount.get()).isEqualTo(1);
        assertThat(failureCount.get()).isEqualTo(1);

        BigDecimal activeSum = hpRepository.sumActivePlannedQtyByWorkOrderId(wo.getId());
        assertThat(activeSum).isEqualByComparingTo("6.000");
    }

    // ==========================================
    // 4. INV-PROD-003: Unidad de Medida Homogénea
    // ==========================================

    @Test
    @DisplayName("INV-PROD-003: HP debe tener estrictamente la misma unidad de medida de la WorkOrder")
    void invProd003_hpMustHaveIdenticalUnitOfMeasureToWorkOrder() {
        WorkOrder wo = createDraftWorkOrder("OT-UOM-TEST", new BigDecimal("100.000")); // UoM es PIECE

        assertThatThrownBy(() -> hpService.createHp(
                wo.getId(), "HP-UOM-01", 1, new BigDecimal("50.000"), "KG",
                HpPriority.NORMAL, "Lote en KG", user.getId()
        )).isInstanceOf(UnitOfMeasureMismatchException.class)
          .hasMessageContaining("does not match WorkOrder unit of measure");

        Hp validHp = hpService.createHp(
                wo.getId(), "HP-UOM-02", 1, new BigDecimal("50.000"), "PIECE",
                HpPriority.NORMAL, "Lote en PIECE", user.getId()
        );
        assertThat(validHp.getUnitOfMeasure()).isEqualTo("PIECE");
    }

    // ==========================================
    // 5. INV-PROD-004 & INV-PROD-005: Unicidad y Secuenciamiento
    // ==========================================

    @Test
    @DisplayName("INV-PROD-004: Código de WorkOrder debe ser único por empresa")
    void invProd004_workOrderCodeMustBeUniquePerCompany() {
        createDraftWorkOrder("OT-DUP-CODE", new BigDecimal("10.000"));

        assertThatThrownBy(() -> workOrderService.createWorkOrder(
                company.getId(), plant.getId(), customer.getId(), "OT-DUP-CODE",
                item.getId(),
                WorkOrderOrigin.EXTERNAL, null, "Otra orden",
                new BigDecimal("10.000"), "PIECE", Instant.now(), null, user.getId()
        )).isInstanceOf(InvalidSequenceException.class)
          .hasMessageContaining("already exists");
    }

    @Test
    @DisplayName("INV-PROD-004: Código de HP debe ser único dentro de la WorkOrder")
    void invProd004_hpCodeMustBeUniquePerWorkOrder() {
        WorkOrder wo = createDraftWorkOrder("OT-HP-CODE", new BigDecimal("20.000"));
        hpService.createHp(wo.getId(), "HP-01", 1, new BigDecimal("10.000"), "PIECE", HpPriority.NORMAL, "Lote", user.getId());

        assertThatThrownBy(() -> hpService.createHp(
                wo.getId(), "HP-01", 2, new BigDecimal("5.000"), "PIECE",
                HpPriority.NORMAL, "Lote dup", user.getId()
        )).isInstanceOf(InvalidSequenceException.class)
          .hasMessageContaining("already exists");
    }

    @Test
    @DisplayName("INV-PROD-005: sequence_in_order de HP debe ser > 0 y único por WorkOrder")
    void invProd005_hpSequenceMustBePositiveAndUniquePerWorkOrder() {
        WorkOrder wo = createDraftWorkOrder("OT-HP-SEQ", new BigDecimal("30.000"));

        assertThatThrownBy(() -> hpService.createHp(
                wo.getId(), "HP-00", 0, new BigDecimal("5.000"), "PIECE",
                HpPriority.NORMAL, "Zero seq", user.getId()
        )).isInstanceOf(InvalidSequenceException.class)
          .hasMessageContaining("greater than zero");

        hpService.createHp(wo.getId(), "HP-01", 1, new BigDecimal("10.000"), "PIECE", HpPriority.NORMAL, "Lote 1", user.getId());

        assertThatThrownBy(() -> hpService.createHp(
                wo.getId(), "HP-02", 1, new BigDecimal("5.000"), "PIECE",
                HpPriority.NORMAL, "Dup seq", user.getId()
        )).isInstanceOf(InvalidSequenceException.class)
          .hasMessageContaining("already exists");
    }

    @Test
    @DisplayName("INV-PROD-005: Doble unicidad en Operations: código y sequence_no únicos por HP")
    void invProd005_operationCodeAndSequenceMustBeUniquePerHp() {
        WorkOrder wo = createDraftWorkOrder("OT-OP-DUP", new BigDecimal("10.000"));
        Hp hp = hpService.createHp(wo.getId(), "HP-OPD-01", 1, new BigDecimal("10.000"), "PIECE", HpPriority.NORMAL, "Lote", user.getId());

        operationService.addOperation(hp.getId(), 10, "OP-10", "TURNING", "Torneado", 30, Collections.emptySet(), user.getId());

        // Secuencia <= 0 rechazada
        assertThatThrownBy(() -> operationService.addOperation(
                hp.getId(), 0, "OP-ZERO", "MILLING", "Desc", 30, Collections.emptySet(), user.getId()
        )).isInstanceOf(InvalidSequenceException.class)
          .hasMessageContaining("greater than zero");

        // Secuencia duplicada rechazada
        assertThatThrownBy(() -> operationService.addOperation(
                hp.getId(), 10, "OP-20", "MILLING", "Desc", 30, Collections.emptySet(), user.getId()
        )).isInstanceOf(InvalidSequenceException.class)
          .hasMessageContaining("already exists");

        // Código duplicado rechazado
        assertThatThrownBy(() -> operationService.addOperation(
                hp.getId(), 20, "OP-10", "MILLING", "Desc", 30, Collections.emptySet(), user.getId()
        )).isInstanceOf(InvalidSequenceException.class)
          .hasMessageContaining("already exists");
    }

    // ==========================================
    // 6. INV-PROD-006: Congelamiento de Estructura tras Confirmación
    // ==========================================

    @Test
    @DisplayName("INV-PROD-006: En DRAFT se pueden modificar HPs, Operaciones y WorkOrder")
    void invProd006_draftAllowsModifications() {
        WorkOrder wo = createDraftWorkOrder("OT-DRAFT-MOD", new BigDecimal("20.000"));
        Hp hp = hpService.createHp(wo.getId(), "HP-M-01", 1, new BigDecimal("10.000"), "PIECE", HpPriority.NORMAL, "Lote", user.getId());
        Operation op = operationService.addOperation(hp.getId(), 10, "OP-10", "TURNING", "Torneado", 30, Collections.emptySet(), user.getId());

        // Mutar WO
        WorkOrder updatedWo = workOrderService.updateWorkOrder(wo.getId(), "OC-NEW", "Nueva descripción", LocalDate.now().plusDays(20));
        assertThat(updatedWo.getDescription()).isEqualTo("Nueva descripción");

        // Mutar HP
        Hp updatedHp = hpService.updateHp(hp.getId(), new BigDecimal("15.000"), "Lote ampliado");
        assertThat(updatedHp.getPlannedQty()).isEqualByComparingTo("15.000");

        // Mutar Operation
        Operation updatedOp = operationService.updateOperation(op.getId(), "Torneado refinado", 45, Set.of(capTorno.getId()));
        assertThat(updatedOp.getDescription()).isEqualTo("Torneado refinado");
        assertThat(updatedOp.getEstimatedDurationMinutes()).isEqualTo(45);
    }

    @Test
    @DisplayName("INV-PROD-006: Al pasar a CONFIRMED, la estructura queda congelada (HPs y Operaciones bloqueadas)")
    void invProd006_confirmedWorkOrderFreezesStructureForHpsAndOperations() {
        WorkOrder wo = createDraftWorkOrder("OT-FREEZE-01", new BigDecimal("10.000"));
        Hp hp = hpService.createHp(wo.getId(), "HP-FRZ-01", 1, new BigDecimal("10.000"), "PIECE", HpPriority.NORMAL, "Lote", user.getId());
        Operation op = operationService.addOperation(hp.getId(), 10, "OP-10", "TURNING", "Torneado", 30, Collections.emptySet(), user.getId());

        // Confirmar orden
        workOrderService.confirmWorkOrder(wo.getId());

        // Intento de agregar nueva HP debe fallar con OrderFrozenException
        assertThatThrownBy(() -> hpService.createHp(
                wo.getId(), "HP-FRZ-02", 2, new BigDecimal("1.000"), "PIECE",
                HpPriority.NORMAL, "Lote nuevo", user.getId()
        )).isInstanceOf(OrderFrozenException.class)
          .hasMessageContaining("frozen");

        // Intento de actualizar HP debe fallar
        assertThatThrownBy(() -> hpService.updateHp(hp.getId(), new BigDecimal("8.000"), "Mod"))
                .isInstanceOf(OrderFrozenException.class);

        // Intento de agregar Operation debe fallar
        assertThatThrownBy(() -> operationService.addOperation(
                hp.getId(), 20, "OP-20", "MILLING", "Desc", 30, Collections.emptySet(), user.getId()
        )).isInstanceOf(OrderFrozenException.class);

        // Intento de modificar Operation debe fallar
        assertThatThrownBy(() -> operationService.updateOperation(op.getId(), "Mod desc", 60, null))
                .isInstanceOf(OrderFrozenException.class);

        // Intento de cancelar Operation individual en CONFIRMED debe fallar
        assertThatThrownBy(() -> operationService.cancelOperation(op.getId(), "Motivo", user.getId()))
                .isInstanceOf(OrderFrozenException.class);

        // Intento de cancelar HP individual en CONFIRMED debe fallar
        assertThatThrownBy(() -> hpService.cancelHp(hp.getId(), "Motivo", user.getId()))
                .isInstanceOf(OrderFrozenException.class);

        // Intento de modificar metadata de WorkOrder debe fallar
        assertThatThrownBy(() -> workOrderService.updateWorkOrder(wo.getId(), "REF", "Desc", null))
                .isInstanceOf(OrderFrozenException.class);
    }

    // ==========================================
    // 7. INV-PROD-007: Confirmación y Activación de Primera Operación
    // ==========================================

    @Test
    @DisplayName("INV-PROD-007: No se puede confirmar WorkOrder sin HPs activas")
    void invProd007_cannotConfirmWorkOrderWithoutActiveHps() {
        WorkOrder wo = createDraftWorkOrder("OT-NO-HP", new BigDecimal("10.000"));

        assertThatThrownBy(() -> workOrderService.confirmWorkOrder(wo.getId()))
                .isInstanceOf(InvalidStateTransitionException.class)
                .hasMessageContaining("without active HPs");
    }

    @Test
    @DisplayName("INV-PROD-007: No se puede confirmar WorkOrder si alguna HP activa no tiene operaciones")
    void invProd007_cannotConfirmWorkOrderIfHpHasNoActiveOperations() {
        WorkOrder wo = createDraftWorkOrder("OT-NO-OPS", new BigDecimal("10.000"));
        hpService.createHp(wo.getId(), "HP-NOOP-01", 1, new BigDecimal("10.000"), "PIECE", HpPriority.NORMAL, "Lote", user.getId());

        assertThatThrownBy(() -> workOrderService.confirmWorkOrder(wo.getId()))
                .isInstanceOf(InvalidStateTransitionException.class)
                .hasMessageContaining("has no active operations");
    }

    @Test
    @DisplayName("INV-PROD-007: Confirmación transiciona 1ra operación a READY y subsecuentes permanecen PENDING")
    void invProd007_confirmingWorkOrderActivatesFirstOperationToReadyAndRestPending() {
        WorkOrder wo = createDraftWorkOrder("OT-CONFIRM-FLOW", new BigDecimal("30.000"));

        Hp hp1 = hpService.createHp(wo.getId(), "HP-CF-01", 1, new BigDecimal("10.000"), "PIECE", HpPriority.NORMAL, "Lote 1", user.getId());
        Operation op10_1 = operationService.addOperation(hp1.getId(), 10, "OP-10", "TURNING", "Torneado", 30, Collections.emptySet(), user.getId());
        Operation op20_1 = operationService.addOperation(hp1.getId(), 20, "OP-20", "MILLING", "Fresado", 45, Collections.emptySet(), user.getId());
        Operation op30_1 = operationService.addOperation(hp1.getId(), 30, "OP-30", "INSPECTION", "Control", 15, Collections.emptySet(), user.getId());

        Hp hp2 = hpService.createHp(wo.getId(), "HP-CF-02", 2, new BigDecimal("20.000"), "PIECE", HpPriority.HIGH, "Lote 2", user.getId());
        Operation op10_2 = operationService.addOperation(hp2.getId(), 10, "OP-10", "TURNING", "Torneado", 30, Collections.emptySet(), user.getId());
        Operation op20_2 = operationService.addOperation(hp2.getId(), 20, "OP-20", "GRINDING", "Rectificado", 60, Collections.emptySet(), user.getId());

        // Todas las operaciones recién creadas deben estar en PENDING
        assertThat(op10_1.getStatus()).isEqualTo(OperationStatus.PENDING);
        assertThat(op20_1.getStatus()).isEqualTo(OperationStatus.PENDING);
        assertThat(op30_1.getStatus()).isEqualTo(OperationStatus.PENDING);

        // Confirmar orden
        WorkOrder confirmedWo = workOrderService.confirmWorkOrder(wo.getId());
        assertThat(confirmedWo.getStatus()).isEqualTo(WorkOrderStatus.CONFIRMED);

        // Verificar estados de operaciones de HP1
        Operation reloadedOp10_1 = operationService.getById(op10_1.getId());
        Operation reloadedOp20_1 = operationService.getById(op20_1.getId());
        Operation reloadedOp30_1 = operationService.getById(op30_1.getId());

        assertThat(reloadedOp10_1.getStatus()).isEqualTo(OperationStatus.READY);
        assertThat(reloadedOp20_1.getStatus()).isEqualTo(OperationStatus.PENDING);
        assertThat(reloadedOp30_1.getStatus()).isEqualTo(OperationStatus.PENDING);

        // Verificar estados de operaciones de HP2
        Operation reloadedOp10_2 = operationService.getById(op10_2.getId());
        Operation reloadedOp20_2 = operationService.getById(op20_2.getId());

        assertThat(reloadedOp10_2.getStatus()).isEqualTo(OperationStatus.READY);
        assertThat(reloadedOp20_2.getStatus()).isEqualTo(OperationStatus.PENDING);

        // HPs permanecen en estado PLANNED
        assertThat(hpService.getById(hp1.getId()).getStatus()).isEqualTo(HpStatus.PLANNED);
        assertThat(hpService.getById(hp2.getId()).getStatus()).isEqualTo(HpStatus.PLANNED);
    }

    // ==========================================
    // 8. INV-PROD-008: Reglas y Auditoría de Prioridad de HP
    // ==========================================

    @Test
    @DisplayName("INV-PROD-008: Toda HP nace con prioridad NORMAL por defecto")
    void invProd008_hpDefaultPriorityIsNormal() {
        WorkOrder wo = createDraftWorkOrder("OT-PRIO-DEF", new BigDecimal("10.000"));
        Hp hp = hpService.createHp(wo.getId(), "HP-DEF-01", 1, new BigDecimal("10.000"), "PIECE", null, "Desc", user.getId());

        assertThat(hp.getPriority()).isEqualTo(HpPriority.NORMAL);
        assertThat(hp.getPriorityReason()).isNull();
    }

    @Test
    @DisplayName("INV-PROD-008: Modificar prioridad audita nuevo valor, timestamp, usuario y motivo no nulo")
    void invProd008_updatingPriorityAuditsUserTimestampAndReason() {
        WorkOrder wo = createDraftWorkOrder("OT-PRIO-AUD", new BigDecimal("10.000"));
        Hp hp = hpService.createHp(wo.getId(), "HP-AUD-01", 1, new BigDecimal("10.000"), "PIECE", HpPriority.NORMAL, "Desc", user.getId());

        Hp updated = hpService.updateHpPriority(hp.getId(), HpPriority.CRITICAL, "Adelanto pedido de cliente VIP", user.getId());

        assertThat(updated.getPriority()).isEqualTo(HpPriority.CRITICAL);
        assertThat(updated.getPriorityReason()).isEqualTo("Adelanto pedido de cliente VIP");
        assertThat(updated.getPriorityChangedAt()).isNotNull();
        assertThat(updated.getPriorityChangedBy()).isNotNull();
        assertThat(updated.getPriorityChangedBy().getId()).isEqualTo(user.getId());
    }

    @Test
    @DisplayName("INV-PROD-008: Motivo de repriorización no puede ser nulo o en blanco")
    void invProd008_updatingPriorityRequiresNonBlankReason() {
        WorkOrder wo = createDraftWorkOrder("OT-PRIO-REASON", new BigDecimal("10.000"));
        Hp hp = hpService.createHp(wo.getId(), "HP-PR-01", 1, new BigDecimal("10.000"), "PIECE", HpPriority.NORMAL, "Desc", user.getId());

        assertThatThrownBy(() -> hpService.updateHpPriority(hp.getId(), HpPriority.HIGH, null, user.getId()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("reason");

        assertThatThrownBy(() -> hpService.updateHpPriority(hp.getId(), HpPriority.HIGH, "   ", user.getId()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("reason");
    }

    @Test
    @DisplayName("INV-PROD-008: No se puede cambiar la prioridad de una HP cancelada")
    void invProd008_cannotUpdatePriorityOfCancelledHp() {
        WorkOrder wo = createDraftWorkOrder("OT-PRIO-CANC", new BigDecimal("10.000"));
        Hp hp = hpService.createHp(wo.getId(), "HP-PC-01", 1, new BigDecimal("10.000"), "PIECE", HpPriority.NORMAL, "Desc", user.getId());

        hpService.cancelHp(hp.getId(), "Cancelado por diseño", user.getId());

        assertThatThrownBy(() -> hpService.updateHpPriority(hp.getId(), HpPriority.CRITICAL, "Intento cambio", user.getId()))
                .isInstanceOf(InvalidStateTransitionException.class)
                .hasMessageContaining("cancelled");
    }

    // ==========================================
    // 9. Cancelación Propagada y No Destructiva
    // ==========================================

    @Test
    @DisplayName("Cancelación Propagada: Cancelar WorkOrder confirmada propaga CANCELLED a HPs y Operaciones activas sin borrado físico")
    void cancellation_cancellingWorkOrderPropagatesToAllActiveHpsAndOperationsWithoutPhysicalDelete() {
        WorkOrder wo = createDraftWorkOrder("OT-CANC-PROP", new BigDecimal("20.000"));
        Hp hp = hpService.createHp(wo.getId(), "HP-CP-01", 1, new BigDecimal("20.000"), "PIECE", HpPriority.NORMAL, "Lote", user.getId());
        Operation op1 = operationService.addOperation(hp.getId(), 10, "OP-10", "TURNING", "Torneado", 30, Collections.emptySet(), user.getId());
        Operation op2 = operationService.addOperation(hp.getId(), 20, "OP-20", "MILLING", "Fresado", 45, Collections.emptySet(), user.getId());

        workOrderService.confirmWorkOrder(wo.getId());
        // En este punto op1 es READY y op2 es PENDING

        // Cancelar WorkOrder
        WorkOrder cancelledWo = workOrderService.cancelWorkOrder(wo.getId(), "Cliente canceló el contrato", user.getId());

        assertThat(cancelledWo.getStatus()).isEqualTo(WorkOrderStatus.CANCELLED);
        assertThat(cancelledWo.getCancellationReason()).isEqualTo("Cliente canceló el contrato");
        assertThat(cancelledWo.getCancelledAt()).isNotNull();

        // Verificar HP cancelada no destructivamente
        Hp cancelledHp = hpService.getById(hp.getId());
        assertThat(cancelledHp.getStatus()).isEqualTo(HpStatus.CANCELLED);
        assertThat(cancelledHp.getCancellationReason()).isEqualTo("Cliente canceló el contrato");
        assertThat(cancelledHp.getCancelledAt()).isNotNull();

        // Verificar Operaciones canceladas
        Operation cancelledOp1 = operationService.getById(op1.getId());
        Operation cancelledOp2 = operationService.getById(op2.getId());

        assertThat(cancelledOp1.getStatus()).isEqualTo(OperationStatus.CANCELLED);
        assertThat(cancelledOp1.getCancellationReason()).isEqualTo("Cliente canceló el contrato");
        assertThat(cancelledOp1.getCancelledAt()).isNotNull();

        assertThat(cancelledOp2.getStatus()).isEqualTo(OperationStatus.CANCELLED);
        assertThat(cancelledOp2.getCancellationReason()).isEqualTo("Cliente canceló el contrato");
        assertThat(cancelledOp2.getCancelledAt()).isNotNull();

        // Verificar persistencia física (los registros siguen existiendo en DB)
        assertThat(workOrderRepository.findById(wo.getId())).isPresent();
        assertThat(hpRepository.findById(hp.getId())).isPresent();
        assertThat(operationRepository.findById(op1.getId())).isPresent();
        assertThat(operationRepository.findById(op2.getId())).isPresent();
    }

    @Test
    @DisplayName("Cancelación HP en DRAFT: Cancela la HP y sus operaciones, liberando saldo para otra HP")
    void cancellation_cancellingHpInDraftCancelsItsOperationsAndReleasesQuantity() {
        WorkOrder wo = createDraftWorkOrder("OT-CANC-HP-DRAFT", new BigDecimal("20.000"));
        Hp hp1 = hpService.createHp(wo.getId(), "HP-CHD-01", 1, new BigDecimal("20.000"), "PIECE", HpPriority.NORMAL, "Lote 1", user.getId());
        Operation op1 = operationService.addOperation(hp1.getId(), 10, "OP-10", "TURNING", "Torneado", 30, Collections.emptySet(), user.getId());

        // Cancelar HP1
        hpService.cancelHp(hp1.getId(), "Error en dimensiones de lote", user.getId());

        Hp reloadedHp = hpService.getById(hp1.getId());
        assertThat(reloadedHp.getStatus()).isEqualTo(HpStatus.CANCELLED);

        Operation reloadedOp = operationService.getById(op1.getId());
        assertThat(reloadedOp.getStatus()).isEqualTo(OperationStatus.CANCELLED);

        // Saldo liberado: crear nueva HP2 de 20 piezas
        Hp hp2 = hpService.createHp(wo.getId(), "HP-CHD-02", 2, new BigDecimal("20.000"), "PIECE", HpPriority.NORMAL, "Lote 2", user.getId());
        assertThat(hp2.getStatus()).isEqualTo(HpStatus.PLANNED);
    }

    @Test
    @DisplayName("Cancelación Operation en DRAFT: Cancela únicamente esa operación")
    void cancellation_cancellingOperationInDraftCancelsOnlyThatOperation() {
        WorkOrder wo = createDraftWorkOrder("OT-CANC-OP-DRAFT", new BigDecimal("10.000"));
        Hp hp = hpService.createHp(wo.getId(), "HP-COD-01", 1, new BigDecimal("10.000"), "PIECE", HpPriority.NORMAL, "Lote", user.getId());
        Operation op1 = operationService.addOperation(hp.getId(), 10, "OP-10", "TURNING", "Torneado", 30, Collections.emptySet(), user.getId());
        Operation op2 = operationService.addOperation(hp.getId(), 20, "OP-20", "MILLING", "Fresado", 45, Collections.emptySet(), user.getId());

        operationService.cancelOperation(op2.getId(), "Operación no requerida", user.getId());

        assertThat(operationService.getById(op2.getId()).getStatus()).isEqualTo(OperationStatus.CANCELLED);
        assertThat(operationService.getById(op1.getId()).getStatus()).isEqualTo(OperationStatus.PENDING);
    }

    private WorkOrder createDraftWorkOrder(String code, BigDecimal qty) {
        return workOrderService.createWorkOrder(
                company.getId(), plant.getId(), customer.getId(), code,
                item.getId(),
                WorkOrderOrigin.EXTERNAL, "REF-" + code, "Descripción de prueba",
                qty, "PIECE", Instant.now(), LocalDate.now().plusDays(15),
                user.getId()
        );
    }
}
