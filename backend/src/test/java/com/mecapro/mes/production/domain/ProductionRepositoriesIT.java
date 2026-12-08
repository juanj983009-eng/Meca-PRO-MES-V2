package com.mecapro.mes.production.domain;

import com.mecapro.mes.identity.domain.User;
import com.mecapro.mes.identity.domain.UserStatus;
import com.mecapro.mes.identity.infrastructure.UserRepository;
import com.mecapro.mes.infrastructure.PostgresContainerBase;
import com.mecapro.mes.organization.domain.Company;
import com.mecapro.mes.organization.domain.Plant;
import com.mecapro.mes.organization.domain.PlantStatus;
import com.mecapro.mes.organization.infrastructure.CompanyRepository;
import com.mecapro.mes.organization.infrastructure.PlantRepository;
import com.mecapro.mes.production.infrastructure.CustomerRepository;
import com.mecapro.mes.production.infrastructure.HpRepository;
import com.mecapro.mes.production.infrastructure.OperationRepository;
import com.mecapro.mes.production.infrastructure.WorkOrderRepository;
import com.mecapro.mes.resources.domain.Capability;
import com.mecapro.mes.resources.infrastructure.CapabilityRepository;
import com.mecapro.mes.warehouse.domain.Item;
import com.mecapro.mes.warehouse.domain.ItemType;
import com.mecapro.mes.warehouse.infrastructure.ItemRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@Transactional
@DisplayName("Task 3 - Production Domain Entities and Repositories Integration Test")
class ProductionRepositoriesIT extends PostgresContainerBase {

    @Autowired private EntityManager entityManager;
    @Autowired private CompanyRepository companyRepository;
    @Autowired private PlantRepository plantRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private CapabilityRepository capabilityRepository;

    @Autowired private CustomerRepository customerRepository;
    @Autowired private WorkOrderRepository workOrderRepository;
    @Autowired private ItemRepository itemRepository;
    @Autowired private HpRepository hpRepository;
    @Autowired private OperationRepository operationRepository;

    private Company company;
    private Item item;
    private Plant plant;
    private User user;
    private Capability capabilityTorno;
    private Capability capabilityFresa;

    @BeforeEach
    void setUpBaseData() {
        Instant now = Instant.now();
        String suffix = UUID.randomUUID().toString().substring(0, 8);

        company = companyRepository.save(new Company(
                UUID.randomUUID(), "CMP-" + suffix, "Company " + suffix, "TAX-" + suffix, true, now, now
        ));

        item = itemRepository.save(new Item(
                UUID.randomUUID(), company.getId(), "ITM-" + suffix, "Item Repos " + suffix, "Item desc",
                ItemType.FINISHED_GOOD, "PIECE", false, BigDecimal.ZERO, true, now, now
        ));

        plant = plantRepository.save(new Plant(
                UUID.randomUUID(), company, "PL-" + suffix, "Planta Mecanizado", "Desc", "Loc",
                PlantStatus.ACTIVA, now, now
        ));

        user = userRepository.save(new User(
                UUID.randomUUID(), company, null, "supervisor." + suffix, "pwd_hash", UserStatus.ACTIVE, now, now
        ));

        capabilityTorno = capabilityRepository.save(new Capability(
                UUID.randomUUID(), "CAP-TORNO-" + suffix, "Torneado CNC", "Capacidad Torno", now
        ));
        capabilityFresa = capabilityRepository.save(new Capability(
                UUID.randomUUID(), "CAP-FRESA-" + suffix, "Fresado 4 Ejes", "Capacidad Fresa", now
        ));
    }

    @Test
    @DisplayName("1. Hibernate ddl-auto=validate arranca y valida correctamente con entidades de Fase 3")
    void hibernateDdlAutoValidateBootSuccessfully() {
        assertThat(entityManager).isNotNull();
        assertThat(entityManager.isOpen()).isTrue();
    }

    @Test
    @DisplayName("2. Customer persiste, referencia Company y se consulta por ID y (companyId, code)")
    void customerPersistsAndReferencesCompany() {
        Instant now = Instant.now();
        Customer customer = new Customer(
                UUID.randomUUID(), company, "CLI-001", "Cliente Minero S.A.", "TAX-CLI-01",
                CustomerStatus.ACTIVE, now, now
        );
        customerRepository.saveAndFlush(customer);

        Optional<Customer> found = customerRepository.findByCompanyIdAndCode(company.getId(), "CLI-001");
        assertThat(found).isPresent();
        assertThat(found.get().getName()).isEqualTo("Cliente Minero S.A.");
        assertThat(found.get().getCompany().getId()).isEqualTo(company.getId());
        assertThat(found.get().getStatus()).isEqualTo(CustomerStatus.ACTIVE);
        assertThat(found.get().getVersion()).isNotNull();
    }

    @Test
    @DisplayName("3. WorkOrder persiste con Company, Plant, Customer y createdBy")
    void workOrderPersistsWithAllRelationships() {
        Instant now = Instant.now();
        Customer customer = customerRepository.save(new Customer(
                UUID.randomUUID(), company, "CLI-002", "Cliente Industrial", "TAX-02",
                CustomerStatus.ACTIVE, now, now
        ));

        WorkOrder wo = new WorkOrder(
                UUID.randomUUID(), company, plant, customer, "OT-2026-001",
                item.getId(),
                WorkOrderOrigin.EXTERNAL, "OC-9988", "Fabricación de ejes",
                new BigDecimal("40.000"), "PIECE", now, LocalDate.now().plusDays(15),
                WorkOrderStatus.DRAFT, user, now, now
        );
        workOrderRepository.saveAndFlush(wo);

        Optional<WorkOrder> found = workOrderRepository.findByCompanyIdAndCode(company.getId(), "OT-2026-001");
        assertThat(found).isPresent();
        assertThat(found.get().getPlant().getId()).isEqualTo(plant.getId());
        assertThat(found.get().getCustomer()).isNotNull();
        assertThat(found.get().getCustomer().getId()).isEqualTo(customer.getId());
        assertThat(found.get().getCreatedBy().getId()).isEqualTo(user.getId());
        assertThat(found.get().getRequestedQty()).isEqualByComparingTo("40.000");
        assertThat(found.get().getUnitOfMeasure()).isEqualTo("PIECE");
    }

    @Test
    @DisplayName("4. WorkOrder interno permite customer null")
    void internalWorkOrderAllowsNullCustomer() {
        Instant now = Instant.now();
        WorkOrder wo = new WorkOrder(
                UUID.randomUUID(), company, plant, null, "OT-INT-001",
                item.getId(),
                WorkOrderOrigin.INTERNAL, null, "Mantenimiento preventivo matriz",
                new BigDecimal("1.000"), "PIECE", now, null,
                WorkOrderStatus.DRAFT, user, now, now
        );
        workOrderRepository.saveAndFlush(wo);

        Optional<WorkOrder> found = workOrderRepository.findByCompanyIdAndCode(company.getId(), "OT-INT-001");
        assertThat(found).isPresent();
        assertThat(found.get().getCustomer()).isNull();
        assertThat(found.get().getOrigin()).isEqualTo(WorkOrderOrigin.INTERNAL);
    }

    @Test
    @DisplayName("5. Múltiples HP pertenecen a la misma WorkOrder y se consultan ordenadas por sequenceInOrder")
    void multipleHpsBelongToSameWorkOrder() {
        Instant now = Instant.now();
        WorkOrder wo = createAndSaveWorkOrder("OT-MULTI-HP", new BigDecimal("20.000"));

        Hp hp1 = new Hp(UUID.randomUUID(), wo, "HP-01", 1, new BigDecimal("10.000"), "PIECE",
                HpPriority.HIGH, HpStatus.PLANNED, "Lote 1", user, now, now);
        Hp hp2 = new Hp(UUID.randomUUID(), wo, "HP-02", 2, new BigDecimal("10.000"), "PIECE",
                HpPriority.NORMAL, HpStatus.PLANNED, "Lote 2", user, now, now);

        hpRepository.save(hp1);
        hpRepository.save(hp2);
        hpRepository.flush();

        List<Hp> hps = hpRepository.findByWorkOrderIdOrderBySequenceInOrderAsc(wo.getId());
        assertThat(hps).hasSize(2);
        assertThat(hps.get(0).getCode()).isEqualTo("HP-01");
        assertThat(hps.get(1).getCode()).isEqualTo("HP-02");
        assertThat(hpRepository.countByWorkOrderId(wo.getId())).isEqualTo(2L);
    }

    @Test
    @DisplayName("6. HP conserva sequence, priority, unit_of_measure y datos de repriorización")
    void hpPreservesSequencePriorityAndUnit() {
        Instant now = Instant.now();
        WorkOrder wo = createAndSaveWorkOrder("OT-HP-DATA", new BigDecimal("15.000"));

        Hp hp = new Hp(UUID.randomUUID(), wo, "HP-DATA-01", 1, new BigDecimal("15.000"), "PIECE",
                HpPriority.NORMAL, HpStatus.PLANNED, "Lote trazable", user, now, now);
        hp.setPriority(HpPriority.CRITICAL);
        hp.setPriorityReason("Requerimiento urgente cliente VIP");
        hp.setPriorityChangedAt(now);
        hp.setPriorityChangedBy(user);

        hpRepository.saveAndFlush(hp);

        Optional<Hp> found = hpRepository.findByWorkOrderIdAndCode(wo.getId(), "HP-DATA-01");
        assertThat(found).isPresent();
        assertThat(found.get().getPriority()).isEqualTo(HpPriority.CRITICAL);
        assertThat(found.get().getPriorityReason()).isEqualTo("Requerimiento urgente cliente VIP");
        assertThat(found.get().getPriorityChangedBy()).isNotNull();
        assertThat(found.get().getPriorityChangedBy().getId()).isEqualTo(user.getId());
    }

    @Test
    @DisplayName("7 & 8. Múltiples Operations pertenecen a la misma HP y se recuperan ordenadas por sequenceNo")
    void operationsBelongToHpAndAreRetrievedOrderedBySequenceNo() {
        Instant now = Instant.now();
        WorkOrder wo = createAndSaveWorkOrder("OT-OPS-ORDER", new BigDecimal("10.000"));
        Hp hp = hpRepository.save(new Hp(UUID.randomUUID(), wo, "HP-OPS-01", 1, new BigDecimal("10.000"), "PIECE",
                HpPriority.NORMAL, HpStatus.PLANNED, "Lote", user, now, now));

        Operation op30 = new Operation(UUID.randomUUID(), hp, 30, "OP-30", "INSPECTION", "Control calidad dimensional", 20, OperationStatus.PENDING, user, now, now);
        Operation op10 = new Operation(UUID.randomUUID(), hp, 10, "OP-10", "TURNING", "Torneado previo", 45, OperationStatus.PENDING, user, now, now);
        Operation op20 = new Operation(UUID.randomUUID(), hp, 20, "OP-20", "MILLING", "Fresado plano", 60, OperationStatus.PENDING, user, now, now);

        operationRepository.save(op30);
        operationRepository.save(op10);
        operationRepository.save(op20);
        operationRepository.flush();

        List<Operation> ops = operationRepository.findByHpIdOrderBySequenceNoAsc(hp.getId());
        assertThat(ops).hasSize(3);
        assertThat(ops).extracting(Operation::getSequenceNo).containsExactly(10, 20, 30);
        assertThat(ops).extracting(Operation::getCode).containsExactly("OP-10", "OP-20", "OP-30");
    }

    @Test
    @DisplayName("9 & 10. Operation admite múltiples requiredCapabilities reutilizadas desde el catálogo de Fase 2")
    void operationSupportsMultipleCapabilitiesFromPhase2Catalog() {
        Instant now = Instant.now();
        WorkOrder wo = createAndSaveWorkOrder("OT-CAPS", new BigDecimal("5.000"));
        Hp hp = hpRepository.save(new Hp(UUID.randomUUID(), wo, "HP-CAPS-01", 1, new BigDecimal("5.000"), "PIECE",
                HpPriority.NORMAL, HpStatus.PLANNED, "Lote", user, now, now));

        Operation op = new Operation(UUID.randomUUID(), hp, 10, "OP-10", "CNC_COMBINED", "Torneado y Fresado simultáneo", 90, OperationStatus.PENDING, user, now, now);
        op.addRequiredCapability(capabilityTorno);
        op.addRequiredCapability(capabilityFresa);

        operationRepository.saveAndFlush(op);
        entityManager.clear();

        Operation reloaded = operationRepository.findById(op.getId()).orElseThrow();
        assertThat(reloaded.getRequiredCapabilities()).hasSize(2);
        assertThat(reloaded.getRequiredCapabilities()).extracting(Capability::getCode)
                .contains(capabilityTorno.getCode(), capabilityFresa.getCode());
    }

    @Test
    @DisplayName("11. Eliminar relación Operation-Capability no elimina Capability (identidad independiente)")
    void removingOperationCapabilityAssociationDoesNotDeleteCapability() {
        Instant now = Instant.now();
        WorkOrder wo = createAndSaveWorkOrder("OT-DEL-ASSOC", new BigDecimal("5.000"));
        Hp hp = hpRepository.save(new Hp(UUID.randomUUID(), wo, "HP-DEL-01", 1, new BigDecimal("5.000"), "PIECE",
                HpPriority.NORMAL, HpStatus.PLANNED, "Lote", user, now, now));

        Operation op = new Operation(UUID.randomUUID(), hp, 10, "OP-10", "TURNING", "Torneado", 30, OperationStatus.PENDING, user, now, now);
        op.addRequiredCapability(capabilityTorno);
        op.addRequiredCapability(capabilityFresa);
        operationRepository.saveAndFlush(op);

        // Remover solo una capability de la operación
        op.removeRequiredCapability(capabilityTorno);
        operationRepository.saveAndFlush(op);
        entityManager.clear();

        Operation reloaded = operationRepository.findById(op.getId()).orElseThrow();
        assertThat(reloaded.getRequiredCapabilities()).hasSize(1);
        assertThat(reloaded.getRequiredCapabilities()).extracting(Capability::getId).containsExactly(capabilityFresa.getId());

        // La capability original de Fase 2 sigue existiendo intacta
        assertThat(capabilityRepository.findById(capabilityTorno.getId())).isPresent();
    }

    @Test
    @DisplayName("12, 13 & 14. Desacoplamiento físico: no existen campos Machine, Workstation ni Area en Operation")
    void verifiesNoPhysicalResourceFieldsInOperationEntity() {
        Field[] fields = Operation.class.getDeclaredFields();
        List<String> fieldNames = Arrays.stream(fields).map(Field::getName).toList();

        assertThat(fieldNames).doesNotContain("machine", "workstation", "area", "schedule", "machineId", "workstationId");

        List<String> typeNames = Arrays.stream(fields).map(f -> f.getType().getSimpleName()).toList();
        assertThat(typeNames).doesNotContain("Machine", "Workstation", "Area", "OperationSchedule", "OperationExecution");
    }

    @Test
    @DisplayName("15. Optimistic version mapping valida y se actualiza al modificar la entidad")
    void optimisticVersionMappingValidatesAndIncrements() {
        Instant now = Instant.now();
        Customer customer = new Customer(
                UUID.randomUUID(), company, "CLI-VER", "Cliente Versionado", "TAX-VER",
                CustomerStatus.ACTIVE, now, now
        );
        customerRepository.saveAndFlush(customer);
        Long initialVersion = customer.getVersion();
        assertThat(initialVersion).isNotNull();

        customer.setName("Cliente Versionado Modificado");
        customerRepository.saveAndFlush(customer);

        assertThat(customer.getVersion()).isGreaterThan(initialVersion);
    }

    @Test
    @DisplayName("16. Repositories recuperan por claves de dominio aprobadas")
    void repositoriesRetrieveByApprovedDomainKeys() {
        Instant now = Instant.now();
        WorkOrder wo = createAndSaveWorkOrder("OT-KEYS-01", new BigDecimal("8.000"));
        Hp hp = hpRepository.save(new Hp(UUID.randomUUID(), wo, "HP-KEYS-01", 1, new BigDecimal("8.000"), "PIECE",
                HpPriority.HIGH, HpStatus.PLANNED, "Lote keys", user, now, now));
        Operation op = operationRepository.save(new Operation(UUID.randomUUID(), hp, 10, "OP-10", "TURNING", "Torneado", 40, OperationStatus.PENDING, user, now, now));

        assertThat(workOrderRepository.existsByCompanyIdAndCode(company.getId(), "OT-KEYS-01")).isTrue();
        assertThat(hpRepository.existsByWorkOrderIdAndCode(wo.getId(), "HP-KEYS-01")).isTrue();
        assertThat(hpRepository.findByWorkOrderIdAndSequenceInOrder(wo.getId(), 1)).isPresent();
        assertThat(operationRepository.existsByHpIdAndCode(hp.getId(), "OP-10")).isTrue();
        assertThat(operationRepository.existsByHpIdAndSequenceNo(hp.getId(), 10)).isTrue();
    }

    @Test
    @DisplayName("17. Mappings de enums son completamente compatibles con los CHECKs de PostgreSQL")
    void enumMappingsAreCompatibleWithPostgresChecks() {
        Instant now = Instant.now();

        // Probar todos los valores de CustomerStatus
        for (CustomerStatus cs : CustomerStatus.values()) {
            Customer c = customerRepository.save(new Customer(UUID.randomUUID(), company, "CLI-" + cs.name(), "Name " + cs.name(), "TAX", cs, now, now));
            assertThat(c.getStatus()).isEqualTo(cs);
        }

        // Probar todos los valores de WorkOrderOrigin y WorkOrderStatus
        for (WorkOrderOrigin origin : WorkOrderOrigin.values()) {
            WorkOrder wo = workOrderRepository.save(new WorkOrder(
                    UUID.randomUUID(), company, plant, null, "OT-ORG-" + origin.name(),
                    item.getId(),
                    origin, null, "Desc", new BigDecimal("1.000"), "PIECE", now, null,
                    WorkOrderStatus.DRAFT, user, now, now
            ));
            assertThat(wo.getOrigin()).isEqualTo(origin);
        }

        for (WorkOrderStatus wos : WorkOrderStatus.values()) {
            WorkOrder wo = workOrderRepository.save(new WorkOrder(
                    UUID.randomUUID(), company, plant, null, "OT-STA-" + wos.name(),
                    item.getId(),
                    WorkOrderOrigin.EXTERNAL, null, "Desc", new BigDecimal("1.000"), "PIECE", now, null,
                    wos, user, now, now
            ));
            assertThat(wo.getStatus()).isEqualTo(wos);
        }

        WorkOrder sampleWo = createAndSaveWorkOrder("OT-ENUMS-SAMPLE", new BigDecimal("50.000"));

        // Probar todos los valores de HpPriority y HpStatus
        for (HpPriority prio : HpPriority.values()) {
            Hp hp = hpRepository.save(new Hp(
                    UUID.randomUUID(), sampleWo, "HP-PRIO-" + prio.name(), prio.ordinal() + 1,
                    new BigDecimal("1.000"), "PIECE", prio, HpStatus.PLANNED, "Desc", user, now, now
            ));
            assertThat(hp.getPriority()).isEqualTo(prio);
        }

        for (HpStatus hs : HpStatus.values()) {
            Hp hp = hpRepository.save(new Hp(
                    UUID.randomUUID(), sampleWo, "HP-STAT-" + hs.name(), hs.ordinal() + 10,
                    new BigDecimal("1.000"), "PIECE", HpPriority.NORMAL, hs, "Desc", user, now, now
            ));
            assertThat(hp.getStatus()).isEqualTo(hs);
        }

        Hp sampleHp = hpRepository.save(new Hp(
                UUID.randomUUID(), sampleWo, "HP-OPS-SAMPLE", 99,
                new BigDecimal("5.000"), "PIECE", HpPriority.NORMAL, HpStatus.PLANNED, "Desc", user, now, now
        ));

        // Probar todos los valores de OperationStatus
        for (OperationStatus os : OperationStatus.values()) {
            Operation op = operationRepository.save(new Operation(
                    UUID.randomUUID(), sampleHp, (os.ordinal() + 1) * 10, "OP-" + os.name(),
                    "PROCESS", "Desc", 30, os, user, now, now
            ));
            assertThat(op.getStatus()).isEqualTo(os);
        }
        operationRepository.flush();
    }

    private WorkOrder createAndSaveWorkOrder(String code, BigDecimal qty) {
        Instant now = Instant.now();
        WorkOrder wo = new WorkOrder(
                UUID.randomUUID(), company, plant, null, code,
                item.getId(),
                WorkOrderOrigin.EXTERNAL, "REF-01", "Orden de prueba",
                qty, "PIECE", now, LocalDate.now().plusDays(10),
                WorkOrderStatus.DRAFT, user, now, now
        );
        return workOrderRepository.save(wo);
    }

    @Test
    @DisplayName("findReadyByPlantId includes Operation REWORK READY even when WorkOrder is COMPLETED")
    void findReadyByPlantId_includesReworkOperationWhenWorkOrderIsCompleted() {
        Instant now = Instant.now();
        WorkOrder wo = new WorkOrder(
                UUID.randomUUID(), company, plant, null, "WO-REWORK-TEST",
                item.getId(),
                WorkOrderOrigin.INTERNAL, "REF-RW", "WO completada",
                new BigDecimal("10.000"), "PIECE", now, LocalDate.now().plusDays(5),
                WorkOrderStatus.COMPLETED, user, now, now
        );
        workOrderRepository.save(wo);

        Hp hp = new Hp(
                UUID.randomUUID(), wo, "HP-RW-TEST", 1,
                new BigDecimal("10.000"), "PIECE", HpPriority.HIGH,
                HpStatus.IN_PRODUCTION, "Hp en reproceso", user, now, now
        );
        hpRepository.save(hp);

        Operation reworkOp = new Operation(
                UUID.randomUUID(), hp, 20, "OP-R20",
                "REWORK", "Reproceso de pieza", 45,
                OperationStatus.READY, user, now, now
        );
        operationRepository.save(reworkOp);
        operationRepository.flush();

        List<Operation> readyOps = operationRepository.findReadyByPlantId(plant.getId());

        assertThat(readyOps).extracting(Operation::getId).contains(reworkOp.getId());
        Operation found = readyOps.stream().filter(o -> o.getId().equals(reworkOp.getId())).findFirst().orElseThrow();
        assertThat(found.getHp().getWorkOrder().getStatus()).isEqualTo(WorkOrderStatus.COMPLETED);
        assertThat(found.getStatus()).isEqualTo(OperationStatus.READY);
    }
}
