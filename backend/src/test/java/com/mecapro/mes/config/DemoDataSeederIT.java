package com.mecapro.mes.config;

import com.mecapro.mes.identity.domain.Permission;
import com.mecapro.mes.identity.domain.Role;
import com.mecapro.mes.identity.domain.ScopeType;
import com.mecapro.mes.identity.domain.User;
import com.mecapro.mes.identity.infrastructure.PermissionRepository;
import com.mecapro.mes.identity.infrastructure.RoleRepository;
import com.mecapro.mes.identity.infrastructure.UserRepository;
import com.mecapro.mes.infrastructure.PostgresContainerBase;
import com.mecapro.mes.organization.domain.Company;
import com.mecapro.mes.organization.domain.Plant;
import com.mecapro.mes.organization.domain.Workstation;
import com.mecapro.mes.organization.infrastructure.AreaRepository;
import com.mecapro.mes.organization.infrastructure.CompanyRepository;
import com.mecapro.mes.organization.infrastructure.PlantRepository;
import com.mecapro.mes.organization.infrastructure.WorkstationRepository;
import com.mecapro.mes.organization.infrastructure.ShiftRepository;
import com.mecapro.mes.planning.domain.OperationSchedule;
import com.mecapro.mes.planning.domain.OperationScheduleStatus;
import com.mecapro.mes.planning.infrastructure.OperationScheduleRepository;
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
import com.mecapro.mes.production.infrastructure.CustomerRepository;
import com.mecapro.mes.production.infrastructure.HpRepository;
import com.mecapro.mes.production.infrastructure.OperationRepository;
import com.mecapro.mes.production.infrastructure.WorkOrderRepository;
import com.mecapro.mes.resources.domain.Capability;
import com.mecapro.mes.resources.domain.Device;
import com.mecapro.mes.resources.domain.DeviceAssignment;
import com.mecapro.mes.resources.domain.Machine;
import com.mecapro.mes.resources.domain.MachineAssignment;
import com.mecapro.mes.resources.infrastructure.CapabilityRepository;
import com.mecapro.mes.resources.infrastructure.DeviceAssignmentRepository;
import com.mecapro.mes.resources.infrastructure.DeviceRepository;
import com.mecapro.mes.resources.infrastructure.MachineAssignmentRepository;
import com.mecapro.mes.resources.infrastructure.MachineRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

@ActiveProfiles("local")
@TestPropertySource(properties = {
    "mecapro.demo.seed.enabled=true",
    "mecapro.demo.seed.password=DemoTestSecret123!"
})
class DemoDataSeederIT extends PostgresContainerBase {

    private static final String TEST_PASSWORD = "DemoTestSecret123!";

    @Autowired
    private DemoDataSeeder demoDataSeeder;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private PlantRepository plantRepository;

    @Autowired
    private AreaRepository areaRepository;

    @Autowired
    private WorkstationRepository workstationRepository;

    @Autowired
    private CapabilityRepository capabilityRepository;

    @Autowired
    private MachineRepository machineRepository;

    @Autowired
    private MachineAssignmentRepository machineAssignmentRepository;

    @Autowired
    private DeviceRepository deviceRepository;

    @Autowired
    private DeviceAssignmentRepository deviceAssignmentRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private PermissionRepository permissionRepository;

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private WorkOrderRepository workOrderRepository;

    @Autowired
    private HpRepository hpRepository;

    @Autowired
    private OperationRepository operationRepository;

    @Autowired
    private ShiftRepository shiftRepository;

    @Autowired
    private OperationScheduleRepository operationScheduleRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    @DisplayName("DemoDataSeeder loads complete Phase 2 demo dataset when profile is local and enabled=true")
    void demoDataSeederLoadsCompleteScenario() {
        // 1. Company
        assertThat(companyRepository.findByCode("CMP-MECA-01")).isPresent();

        // 2. Plants
        assertThat(plantRepository.findAll())
            .extracting(Plant::getCode)
            .contains("PL-01", "PL-02", "PL-04");

        // 3. Workstations
        assertThat(workstationRepository.findAll())
            .extracting(w -> w.getCode())
            .contains("EST-CNC-014", "EST-CNC-015", "EST-HID-001", "EST-ENS-001");

        // 4. Machines and assignments
        Optional<Machine> vf2 = machineRepository.findAll().stream()
            .filter(m -> "VF2YT-01".equals(m.getCode()))
            .findFirst();
        assertThat(vf2).isPresent();
        assertThat(machineAssignmentRepository.findByMachineIdAndValidToIsNull(vf2.get().getId()))
            .isPresent()
            .get()
            .extracting(a -> a.getWorkstation().getCode())
            .isEqualTo("EST-CNC-015");

        Optional<Machine> st20 = machineRepository.findAll().stream()
            .filter(m -> "ST20-01".equals(m.getCode()))
            .findFirst();
        assertThat(st20).isPresent();
        assertThat(machineAssignmentRepository.findByMachineIdAndValidToIsNull(st20.get().getId()))
            .isPresent()
            .get()
            .extracting(a -> a.getWorkstation().getCode())
            .isEqualTo("EST-CNC-014");

        // 5. Devices (Seed does not contain hardcoded cleartext tokens)
        Optional<Device> tab017 = deviceRepository.findAll().stream()
            .filter(d -> "TAB-017".equals(d.getCode()))
            .findFirst();
        assertThat(tab017).isPresent();
        assertThat(tab017.get().getTokenHash()).isNull();
        assertThat(deviceAssignmentRepository.findByDeviceIdAndValidToIsNull(tab017.get().getId()))
            .isPresent()
            .get()
            .extracting(a -> a.getWorkstation().getCode())
            .isEqualTo("EST-CNC-014");

        Optional<Device> tab044 = deviceRepository.findAll().stream()
            .filter(d -> "TAB-044".equals(d.getCode()))
            .findFirst();
        assertThat(tab044).isPresent();
        assertThat(tab044.get().getTokenHash()).isNull();
        assertThat(deviceAssignmentRepository.findByDeviceIdAndValidToIsNull(tab044.get().getId()))
            .isEmpty(); // Unassigned

        // 6. Users and scopes (password encoded from explicit configuration property)
        User adminUser = userRepository.findWithDetailsByUsername("admin.demo").orElseThrow();
        assertThat(passwordEncoder.matches(TEST_PASSWORD, adminUser.getPasswordHash())).isTrue();
        assertThat(adminUser.getScopes())
            .extracting(s -> s.getScopeType())
            .contains(ScopeType.COMPANY);

        User supPl2 = userRepository.findWithDetailsByUsername("supervisor.planta2").orElseThrow();
        assertThat(supPl2.getScopes())
            .extracting(s -> s.getScopeType())
            .contains(ScopeType.PLANT);

        User operario = userRepository.findWithDetailsByUsername("operario.carlos").orElseThrow();
        assertThat(operario.getScopes())
            .extracting(s -> s.getScopeType())
            .contains(ScopeType.AREA);
    }

    @Test
    @Transactional(readOnly = true)
    @DisplayName("DemoDataSeeder loads Phase 3 production domain (Customer, WorkOrder, HP, Operation)")
    void demoDataSeederLoadsPhase3ProductionDomain() {
        Company company = companyRepository.findByCode("CMP-MECA-01").orElseThrow();

        // 1. Customers (Master Data)
        Customer c1 = customerRepository.findByCompanyIdAndCode(company.getId(), "CLI-001").orElseThrow();
        assertThat(c1.getName()).isEqualTo("Cliente Industrial Demo S.A.C.");
        assertThat(c1.getTaxId()).isEqualTo("20555123456");
        assertThat(c1.getStatus()).isEqualTo(CustomerStatus.ACTIVE);
        assertThat(c1.getCompany().getId()).isEqualTo(company.getId());

        Customer c2 = customerRepository.findByCompanyIdAndCode(company.getId(), "CLI-002").orElseThrow();
        assertThat(c2.getName()).isEqualTo("Cliente Minero Demo S.A.");
        assertThat(c2.getTaxId()).isEqualTo("20666789012");
        assertThat(c2.getStatus()).isEqualTo(CustomerStatus.ACTIVE);
        assertThat(c2.getCompany().getId()).isEqualTo(company.getId());

        // 2. WorkOrders in Plant 2
        Plant plant2 = plantRepository.findByCompanyIdAndCode(company.getId(), "PL-02").orElseThrow();

        // OT-DEMO-001 (CONFIRMED, EXTERNAL, CLI-001)
        WorkOrder ot1 = workOrderRepository.findByCompanyIdAndCode(company.getId(), "OT-DEMO-001").orElseThrow();
        assertThat(ot1.getPlant().getId()).isEqualTo(plant2.getId());
        assertThat(ot1.getCustomer()).isNotNull();
        assertThat(ot1.getCustomer().getId()).isEqualTo(c1.getId());
        assertThat(ot1.getCustomer().getCompany().getId()).isEqualTo(company.getId());
        assertThat(ot1.getStatus()).isEqualTo(WorkOrderStatus.CONFIRMED);
        assertThat(ot1.getOrigin()).isEqualTo(WorkOrderOrigin.EXTERNAL);
        assertThat(ot1.getRequestedQty()).isEqualByComparingTo(BigDecimal.valueOf(40));
        assertThat(ot1.getUnitOfMeasure()).isEqualTo("UND");
        assertThat(ot1.getRequiredDate()).isEqualTo(LocalDate.of(2026, 10, 15));
        assertThat(ot1.getCustomerReference()).isEqualTo("PO-IND-2026-001");
        assertThat(ot1.getCreatedBy().getUsername()).isEqualTo("admin.demo");

        // OT-DEMO-002 (DRAFT, EXTERNAL, CLI-002)
        WorkOrder ot2 = workOrderRepository.findByCompanyIdAndCode(company.getId(), "OT-DEMO-002").orElseThrow();
        assertThat(ot2.getPlant().getId()).isEqualTo(plant2.getId());
        assertThat(ot2.getCustomer()).isNotNull();
        assertThat(ot2.getCustomer().getId()).isEqualTo(c2.getId());
        assertThat(ot2.getCustomer().getCompany().getId()).isEqualTo(company.getId());
        assertThat(ot2.getStatus()).isEqualTo(WorkOrderStatus.DRAFT);
        assertThat(ot2.getOrigin()).isEqualTo(WorkOrderOrigin.EXTERNAL);
        assertThat(ot2.getRequestedQty()).isEqualByComparingTo(BigDecimal.valueOf(20));
        assertThat(ot2.getUnitOfMeasure()).isEqualTo("UND");
        assertThat(ot2.getRequiredDate()).isEqualTo(LocalDate.of(2026, 11, 1));
        assertThat(ot2.getCustomerReference()).isEqualTo("PO-MIN-2026-088");
        assertThat(ot2.getCreatedBy().getUsername()).isEqualTo("supervisor.planta2");

        // OT-INT-001 (DRAFT, INTERNAL, null customer)
        WorkOrder ot3 = workOrderRepository.findByCompanyIdAndCode(company.getId(), "OT-INT-001").orElseThrow();
        assertThat(ot3.getPlant().getId()).isEqualTo(plant2.getId());
        assertThat(ot3.getCustomer()).isNull();
        assertThat(ot3.getCustomerReference()).isNull();
        assertThat(ot3.getStatus()).isEqualTo(WorkOrderStatus.DRAFT);
        assertThat(ot3.getOrigin()).isEqualTo(WorkOrderOrigin.INTERNAL);
        assertThat(ot3.getRequestedQty()).isEqualByComparingTo(BigDecimal.valueOf(50));
        assertThat(ot3.getUnitOfMeasure()).isEqualTo("UND");
        assertThat(ot3.getRequiredDate()).isEqualTo(LocalDate.of(2026, 12, 1));
        assertThat(ot3.getCreatedBy().getUsername()).isEqualTo("supervisor.planta2");

        // 3. HPs and quantity balances
        List<Hp> ot1Hps = hpRepository.findByWorkOrderIdOrderBySequenceInOrderAsc(ot1.getId());
        assertThat(ot1Hps).hasSize(2);
        Hp hp1 = ot1Hps.get(0);
        assertThat(hp1.getCode()).isEqualTo("HP-001");
        assertThat(hp1.getSequenceInOrder()).isEqualTo(1);
        assertThat(hp1.getPlannedQty()).isEqualByComparingTo(BigDecimal.valueOf(25));
        assertThat(hp1.getUnitOfMeasure()).isEqualTo(ot1.getUnitOfMeasure());
        assertThat(hp1.getPriority()).isEqualTo(HpPriority.HIGH);
        assertThat(hp1.getStatus()).isEqualTo(HpStatus.PLANNED);

        Hp hp2 = ot1Hps.get(1);
        assertThat(hp2.getCode()).isEqualTo("HP-002");
        assertThat(hp2.getSequenceInOrder()).isEqualTo(2);
        assertThat(hp2.getPlannedQty()).isEqualByComparingTo(BigDecimal.valueOf(15));
        assertThat(hp2.getUnitOfMeasure()).isEqualTo(ot1.getUnitOfMeasure());
        assertThat(hp2.getPriority()).isEqualTo(HpPriority.NORMAL);
        assertThat(hp2.getStatus()).isEqualTo(HpStatus.PLANNED);

        BigDecimal ot1Sum = hp1.getPlannedQty().add(hp2.getPlannedQty());
        assertThat(ot1Sum).isEqualByComparingTo(ot1.getRequestedQty());

        List<Hp> ot2Hps = hpRepository.findByWorkOrderIdOrderBySequenceInOrderAsc(ot2.getId());
        assertThat(ot2Hps).hasSize(1);
        Hp hp3 = ot2Hps.get(0);
        assertThat(hp3.getCode()).isEqualTo("HP-003");
        assertThat(hp3.getSequenceInOrder()).isEqualTo(1);
        assertThat(hp3.getPlannedQty()).isEqualByComparingTo(BigDecimal.valueOf(20));
        assertThat(hp3.getUnitOfMeasure()).isEqualTo(ot2.getUnitOfMeasure());
        assertThat(hp3.getPriority()).isEqualTo(HpPriority.CRITICAL);
        assertThat(hp3.getStatus()).isEqualTo(HpStatus.PLANNED);
        assertThat(hp3.getPlannedQty()).isEqualByComparingTo(ot2.getRequestedQty());

        List<Hp> ot3Hps = hpRepository.findByWorkOrderIdOrderBySequenceInOrderAsc(ot3.getId());
        assertThat(ot3Hps).hasSize(1);
        Hp hp4 = ot3Hps.get(0);
        assertThat(hp4.getCode()).isEqualTo("HP-004");
        assertThat(hp4.getSequenceInOrder()).isEqualTo(1);
        assertThat(hp4.getPlannedQty()).isEqualByComparingTo(BigDecimal.valueOf(30));
        assertThat(hp4.getUnitOfMeasure()).isEqualTo(ot3.getUnitOfMeasure());
        assertThat(hp4.getPriority()).isEqualTo(HpPriority.NORMAL);
        assertThat(hp4.getStatus()).isEqualTo(HpStatus.PLANNED);
        assertThat(hp4.getPlannedQty()).isLessThanOrEqualTo(ot3.getRequestedQty());

        // 4. Operations and Capabilities
        Capability capTorneado = capabilityRepository.findByCode("TORNEADO_CNC").orElseThrow();
        Capability capFresado = capabilityRepository.findByCode("FRESADO_5EJES").orElseThrow();

        // HP-001 Operations (in CONFIRMED OT: first op READY, rest PENDING)
        List<Operation> hp1Ops = operationRepository.findByHpIdOrderBySequenceNoAsc(hp1.getId());
        assertThat(hp1Ops).hasSize(3);

        Operation hp1Op10 = hp1Ops.get(0);
        assertThat(hp1Op10.getCode()).isEqualTo("OP-10");
        assertThat(hp1Op10.getSequenceNo()).isEqualTo(10);
        assertThat(hp1Op10.getOperationType()).isEqualTo("TORNEADO_CNC");
        assertThat(hp1Op10.getEstimatedDurationMinutes()).isEqualTo(45);
        assertThat(hp1Op10.getStatus()).isEqualTo(OperationStatus.SCHEDULED);
        assertThat(hp1Op10.getHp().getId()).isEqualTo(hp1.getId());
        Operation hp1Op10WithCaps = operationRepository.findByIdWithCapabilities(hp1Op10.getId()).orElseThrow();
        assertThat(hp1Op10WithCaps.getRequiredCapabilities()).extracting(Capability::getCode).containsExactly("TORNEADO_CNC");

        Operation hp1Op20 = hp1Ops.get(1);
        assertThat(hp1Op20.getCode()).isEqualTo("OP-20");
        assertThat(hp1Op20.getSequenceNo()).isEqualTo(20);
        assertThat(hp1Op20.getOperationType()).isEqualTo("FRESADO_CNC");
        assertThat(hp1Op20.getEstimatedDurationMinutes()).isEqualTo(30);
        assertThat(hp1Op20.getStatus()).isEqualTo(OperationStatus.PENDING);
        assertThat(hp1Op20.getHp().getId()).isEqualTo(hp1.getId());
        Operation hp1Op20WithCaps = operationRepository.findByIdWithCapabilities(hp1Op20.getId()).orElseThrow();
        assertThat(hp1Op20WithCaps.getRequiredCapabilities()).extracting(Capability::getCode).containsExactly("FRESADO_5EJES");

        Operation hp1Op30 = hp1Ops.get(2);
        assertThat(hp1Op30.getCode()).isEqualTo("OP-30");
        assertThat(hp1Op30.getSequenceNo()).isEqualTo(30);
        assertThat(hp1Op30.getOperationType()).isEqualTo("CONTROL_DIMENSIONAL");
        assertThat(hp1Op30.getEstimatedDurationMinutes()).isEqualTo(20);
        assertThat(hp1Op30.getStatus()).isEqualTo(OperationStatus.PENDING);
        assertThat(hp1Op30.getHp().getId()).isEqualTo(hp1.getId());
        Operation hp1Op30WithCaps = operationRepository.findByIdWithCapabilities(hp1Op30.getId()).orElseThrow();
        assertThat(hp1Op30WithCaps.getRequiredCapabilities()).isEmpty();

        // HP-002 Operations (in CONFIRMED OT: first op READY, rest PENDING)
        List<Operation> hp2Ops = operationRepository.findByHpIdOrderBySequenceNoAsc(hp2.getId());
        assertThat(hp2Ops).hasSize(2);
        assertThat(hp2Ops.get(0).getCode()).isEqualTo("OP-10");
        assertThat(hp2Ops.get(0).getSequenceNo()).isEqualTo(10);
        assertThat(hp2Ops.get(0).getStatus()).isEqualTo(OperationStatus.READY);
        assertThat(hp2Ops.get(0).getEstimatedDurationMinutes()).isEqualTo(40);
        assertThat(hp2Ops.get(1).getCode()).isEqualTo("OP-20");
        assertThat(hp2Ops.get(1).getSequenceNo()).isEqualTo(20);
        assertThat(hp2Ops.get(1).getStatus()).isEqualTo(OperationStatus.PENDING);

        // HP-003 Operations (in DRAFT OT: all ops PENDING)
        List<Operation> hp3Ops = operationRepository.findByHpIdOrderBySequenceNoAsc(hp3.getId());
        assertThat(hp3Ops).hasSize(2);
        assertThat(hp3Ops.get(0).getCode()).isEqualTo("OP-10");
        assertThat(hp3Ops.get(0).getSequenceNo()).isEqualTo(10);
        assertThat(hp3Ops.get(0).getStatus()).isEqualTo(OperationStatus.PENDING);
        assertThat(hp3Ops.get(0).getEstimatedDurationMinutes()).isEqualTo(60);
        assertThat(hp3Ops.get(1).getCode()).isEqualTo("OP-20");
        assertThat(hp3Ops.get(1).getSequenceNo()).isEqualTo(20);
        assertThat(hp3Ops.get(1).getStatus()).isEqualTo(OperationStatus.PENDING);

        // HP-004 Operations (in DRAFT OT: all ops PENDING)
        List<Operation> hp4Ops = operationRepository.findByHpIdOrderBySequenceNoAsc(hp4.getId());
        assertThat(hp4Ops).hasSize(1);
        assertThat(hp4Ops.get(0).getCode()).isEqualTo("OP-10");
        assertThat(hp4Ops.get(0).getSequenceNo()).isEqualTo(10);
        assertThat(hp4Ops.get(0).getStatus()).isEqualTo(OperationStatus.PENDING);

        // Check the seeded scenario, not unrelated records created by other tests.
        List<WorkOrder> allWos = List.of(ot1, ot2, ot3);
        assertThat(allWos).allMatch(wo -> wo.getStatus() == WorkOrderStatus.DRAFT || wo.getStatus() == WorkOrderStatus.CONFIRMED);

        List<Hp> allHps = List.of(hp1, hp2, hp3, hp4);
        assertThat(allHps).allMatch(hp -> hp.getStatus() == HpStatus.PLANNED);

        List<Operation> allOps = java.util.stream.Stream.of(hp1Ops, hp2Ops, hp3Ops, hp4Ops)
            .flatMap(List::stream).toList();
        assertThat(allOps).allMatch(op -> op.getStatus() == OperationStatus.PENDING
            || op.getStatus() == OperationStatus.READY
            || op.getStatus() == OperationStatus.SCHEDULED);

        // Phase 4 baseline schedule verification
        UUID seededScheduleId = UUID.nameUUIDFromBytes(
            "schedule:OT-DEMO-001:HP-001:OP-10".getBytes(StandardCharsets.UTF_8));
        assertThat(operationScheduleRepository.findById(seededScheduleId)).isPresent();
    }

    @Test
    @Transactional(readOnly = true)
    @DisplayName("Phase 3 permissions and role assignments are coherent")
    void phase3PermissionsAndRoleAssignmentsAreCoherent() {
        // 1. All 16 Phase 3 permissions exist exactly once
        List<String> expectedPerms = List.of(
            "ORDEN_TRABAJO_VER", "ORDEN_TRABAJO_CREAR", "ORDEN_TRABAJO_EDITAR", "ORDEN_TRABAJO_CONFIRMAR", "ORDEN_TRABAJO_CANCELAR",
            "HP_VER", "HP_CREAR", "HP_EDITAR", "HP_PRIORIZAR", "HP_CANCELAR",
            "OPERACION_VER", "OPERACION_CREAR", "OPERACION_EDITAR", "OPERACION_CANCELAR",
            "CLIENTE_VER", "CLIENTE_GESTIONAR"
        );

        for (String permCode : expectedPerms) {
            Optional<Permission> perm = permissionRepository.findByCode(permCode);
            assertThat(perm).as("Permission %s must exist", permCode).isPresent();
            assertThat(perm.get().getModule()).isEqualTo("PRODUCTION");
        }

        // 2. Canonical permission HP_PRIORIZAR exists and obsolete HP_REPRIORIZAR does not exist
        assertThat(permissionRepository.findByCode("HP_PRIORIZAR")).isPresent();
        assertThat(permissionRepository.findByCode("HP_REPRIORIZAR")).isEmpty();

        // 3. Role ADMINISTRADOR has all 16 Phase 3 permissions
        Role adminRole = roleRepository.findByCode("ADMINISTRADOR").orElseThrow();
        Set<String> adminPermCodes = adminRole.getPermissions().stream().map(Permission::getCode).collect(Collectors.toSet());
        assertThat(adminPermCodes).containsAll(expectedPerms);

        // 4. Role SUPERVISOR has 15 Phase 3 permissions (including CLIENTE_VER, but NOT CLIENTE_GESTIONAR)
        Role supRole = roleRepository.findByCode("SUPERVISOR").orElseThrow();
        Set<String> supPermCodes = supRole.getPermissions().stream().map(Permission::getCode).collect(Collectors.toSet());
        List<String> supExpected = List.of(
            "ORDEN_TRABAJO_VER", "ORDEN_TRABAJO_CREAR", "ORDEN_TRABAJO_EDITAR", "ORDEN_TRABAJO_CONFIRMAR", "ORDEN_TRABAJO_CANCELAR",
            "HP_VER", "HP_CREAR", "HP_EDITAR", "HP_PRIORIZAR", "HP_CANCELAR",
            "OPERACION_VER", "OPERACION_CREAR", "OPERACION_EDITAR", "OPERACION_CANCELAR",
            "CLIENTE_VER"
        );
        assertThat(supPermCodes).containsAll(supExpected);
        assertThat(supPermCodes).doesNotContain("CLIENTE_GESTIONAR");

        // 5. Role OPERARIO has read-only Phase 3 permissions
        Role operarioRole = roleRepository.findByCode("OPERARIO").orElseThrow();
        Set<String> operarioPermCodes = operarioRole.getPermissions().stream().map(Permission::getCode).collect(Collectors.toSet());
        assertThat(operarioPermCodes).contains("ORDEN_TRABAJO_VER", "HP_VER", "OPERACION_VER");
        assertThat(operarioPermCodes).doesNotContain("ORDEN_TRABAJO_CREAR", "HP_CREAR", "OPERACION_CREAR", "CLIENTE_VER", "CLIENTE_GESTIONAR");

        // 6. Role CALIDAD has read-only Phase 3 permissions
        Role calidadRole = roleRepository.findByCode("CALIDAD").orElseThrow();
        Set<String> calidadPermCodes = calidadRole.getPermissions().stream().map(Permission::getCode).collect(Collectors.toSet());
        assertThat(calidadPermCodes).contains("ORDEN_TRABAJO_VER", "HP_VER", "OPERACION_VER");
        assertThat(calidadPermCodes).doesNotContain("ORDEN_TRABAJO_CREAR", "HP_CREAR", "OPERACION_CREAR", "CLIENTE_VER", "CLIENTE_GESTIONAR");
    }

    @Test
    @DisplayName("User scopes are consistent: supervisor.planta2 has PL-02 but not PL-04")
    void userScopesAreConsistentAndIsolated() {
        User supPl2 = userRepository.findWithDetailsByUsername("supervisor.planta2").orElseThrow();
        assertThat(supPl2.getScopes()).anyMatch(s -> s.getScopeType() == ScopeType.PLANT && "PL-02".equals(s.getPlant().getCode()));
        assertThat(supPl2.getScopes()).noneMatch(s -> s.getScopeType() == ScopeType.PLANT && "PL-04".equals(s.getPlant().getCode()));

        User supPl4 = userRepository.findWithDetailsByUsername("supervisor.planta4").orElseThrow();
        assertThat(supPl4.getScopes()).anyMatch(s -> s.getScopeType() == ScopeType.PLANT && "PL-04".equals(s.getPlant().getCode()));
        assertThat(supPl4.getScopes()).noneMatch(s -> s.getScopeType() == ScopeType.PLANT && "PL-02".equals(s.getPlant().getCode()));
    }

    @Test
    @DisplayName("Stable UUIDs are generated reproducibly")
    void stableUuidsAreReproducible() {
        UUID expectedOt1Id = UUID.nameUUIDFromBytes("wo:OT-DEMO-001".getBytes(StandardCharsets.UTF_8));
        WorkOrder ot1 = workOrderRepository.findById(expectedOt1Id).orElseThrow();
        assertThat(ot1.getCode()).isEqualTo("OT-DEMO-001");

        UUID expectedHp1Id = UUID.nameUUIDFromBytes("hp:HP-001".getBytes(StandardCharsets.UTF_8));
        Hp hp1 = hpRepository.findById(expectedHp1Id).orElseThrow();
        assertThat(hp1.getCode()).isEqualTo("HP-001");

        UUID expectedOp10Id = UUID.nameUUIDFromBytes("op:HP-001:10".getBytes(StandardCharsets.UTF_8));
        Operation op10 = operationRepository.findById(expectedOp10Id).orElseThrow();
        assertThat(op10.getCode()).isEqualTo("OP-10");
    }

    @Test
    @DisplayName("DemoDataSeeder is idempotent across Phase 2 and Phase 3 when executed again")
    void demoDataSeederIsIdempotent() {
        long initialCompanies = companyRepository.count();
        long initialUsers = userRepository.count();
        long initialCustomers = customerRepository.count();
        long initialWorkOrders = workOrderRepository.count();
        long initialHps = hpRepository.count();
        long initialOps = operationRepository.count();
        long initialPerms = permissionRepository.count();
        long initialRoles = roleRepository.count();
        long initialSchedules = operationScheduleRepository.count();

        // Run seeder second time
        demoDataSeeder.run(null);

        assertThat(companyRepository.count()).isEqualTo(initialCompanies);
        assertThat(userRepository.count()).isEqualTo(initialUsers);
        assertThat(customerRepository.count()).isEqualTo(initialCustomers);
        assertThat(workOrderRepository.count()).isEqualTo(initialWorkOrders);
        assertThat(hpRepository.count()).isEqualTo(initialHps);
        assertThat(operationRepository.count()).isEqualTo(initialOps);
        assertThat(permissionRepository.count()).isEqualTo(initialPerms);
        assertThat(roleRepository.count()).isEqualTo(initialRoles);
        assertThat(operationScheduleRepository.count()).isEqualTo(initialSchedules);
    }

    @Test
    @DisplayName("DemoDataSeeder reconciles missing associations incrementally without duplicating entities")
    void demoDataSeederReconcilesMissingAssociationsOnIncrementalRun() {
        long initialCompanies = companyRepository.count();
        long initialPlants = plantRepository.count();
        long initialUsers = userRepository.count();
        long initialCustomers = customerRepository.count();
        long initialWorkOrders = workOrderRepository.count();
        long initialHps = hpRepository.count();
        long initialOps = operationRepository.count();
        long initialPerms = permissionRepository.count();
        long initialRoles = roleRepository.count();
        long initialSchedules = operationScheduleRepository.count();

        // 1. Simulate an existing database missing associations:
        // Remove HP_PRIORIZAR from SUPERVISOR
        Role supervisorRole = roleRepository.findByCodeWithPermissions("SUPERVISOR").orElseThrow();
        Permission hpPriorizar = permissionRepository.findByCode("HP_PRIORIZAR").orElseThrow();
        supervisorRole.removePermission(hpPriorizar);
        roleRepository.saveAndFlush(supervisorRole);

        Role roleBeforeSeed = roleRepository.findByCodeWithPermissions("SUPERVISOR").orElseThrow();
        assertThat(roleBeforeSeed.getPermissions())
            .extracting(Permission::getCode)
            .doesNotContain("HP_PRIORIZAR");

        // Remove TORNEADO_CNC capability from HP-001:OP-10
        UUID expectedOp10Id = UUID.nameUUIDFromBytes("op:HP-001:10".getBytes(StandardCharsets.UTF_8));
        Operation op10 = operationRepository.findByIdWithCapabilities(expectedOp10Id).orElseThrow();
        Capability capTorneado = capabilityRepository.findByCode("TORNEADO_CNC").orElseThrow();
        op10.removeRequiredCapability(capTorneado);
        operationRepository.saveAndFlush(op10);

        Operation op10BeforeSeed = operationRepository.findByIdWithCapabilities(expectedOp10Id).orElseThrow();
        assertThat(op10BeforeSeed.getRequiredCapabilities()).isEmpty();

        // 2. Re-run DemoDataSeeder incrementally
        demoDataSeeder.run(null);

        // 3. Verify associations are restored / reconciled
        Role reconciledRole = roleRepository.findByCodeWithPermissions("SUPERVISOR").orElseThrow();
        assertThat(reconciledRole.getPermissions())
            .extracting(Permission::getCode)
            .contains("HP_PRIORIZAR");

        Operation reconciledOp = operationRepository.findByIdWithCapabilities(expectedOp10Id).orElseThrow();
        assertThat(reconciledOp.getRequiredCapabilities())
            .extracting(Capability::getCode)
            .containsExactly("TORNEADO_CNC");

        // 4. Verify no entities were duplicated
        assertThat(companyRepository.count()).isEqualTo(initialCompanies);
        assertThat(plantRepository.count()).isEqualTo(initialPlants);
        assertThat(userRepository.count()).isEqualTo(initialUsers);
        assertThat(customerRepository.count()).isEqualTo(initialCustomers);
        assertThat(workOrderRepository.count()).isEqualTo(initialWorkOrders);
        assertThat(hpRepository.count()).isEqualTo(initialHps);
        assertThat(operationRepository.count()).isEqualTo(initialOps);
        assertThat(permissionRepository.count()).isEqualTo(initialPerms);
        assertThat(roleRepository.count()).isEqualTo(initialRoles);
        assertThat(operationScheduleRepository.count()).isEqualTo(initialSchedules);
    }

    @Test
    @DisplayName("DemoDataSeeder throws IllegalStateException if mecapro.demo.seed.password is blank")
    void throwsWhenPasswordMissing() {
        DemoDataSeeder seederWithoutPassword = new DemoDataSeeder(
            null, null, null, null,
            null, null, null, null,
            null, null, null, null,
            null, null, null, null,
            null, null, null, null,
            null, null, passwordEncoder, ""
        );
        org.junit.jupiter.api.Assertions.assertThrows(
            IllegalStateException.class,
            () -> seederWithoutPassword.run(null)
        );
    }

    @Test
    @DisplayName("DemoDataSeeder class annotations prevent activation in production and require explicit property")
    void seederEnvironmentAndSafetyGuards() {
        Profile profile = DemoDataSeeder.class.getAnnotation(Profile.class);
        assertThat(profile).isNotNull();
        List<String> allowedProfiles = Arrays.asList(profile.value());
        assertThat(allowedProfiles).containsExactlyInAnyOrder("local", "dev", "demo");
        assertThat(allowedProfiles).doesNotContain("prod", "production");

        ConditionalOnProperty conditional = DemoDataSeeder.class.getAnnotation(ConditionalOnProperty.class);
        assertThat(conditional).isNotNull();
        assertThat(conditional.name()).containsExactly("mecapro.demo.seed.enabled");
        assertThat(conditional.havingValue()).isEqualTo("true");
    }

    @Test
    @Transactional(readOnly = true)
    @DisplayName("Phase 4 planning permissions and role matrix are properly seeded")
    void phase4PlanningPermissionsAndRoleAssignments() {
        // 1. All 5 canonical planning permissions exist in PLANNING module
        List<String> expectedPlanningPerms = List.of(
            "PROGRAMACION_VER",
            "PROGRAMACION_CREAR",
            "PROGRAMACION_REPROGRAMAR",
            "PROGRAMACION_CANCELAR",
            "COLA_PRIORIZAR"
        );

        for (String permCode : expectedPlanningPerms) {
            Optional<Permission> perm = permissionRepository.findByCode(permCode);
            assertThat(perm).as("Permission %s must exist", permCode).isPresent();
            assertThat(perm.get().getModule()).isEqualTo("PLANNING");
        }

        // 2. Production roles JEFE_PRODUCCION and ANALISTA_PRODUCCION exist
        Role jefeRole = roleRepository.findByCodeWithPermissions("JEFE_PRODUCCION").orElseThrow();
        Role analistaRole = roleRepository.findByCodeWithPermissions("ANALISTA_PRODUCCION").orElseThrow();

        // 3. No demo users assigned to deferred roles automatically
        List<User> allUsers = userRepository.findAll();
        assertThat(allUsers).noneMatch(u -> u.getRoles().stream().anyMatch(r -> "JEFE_PRODUCCION".equals(r.getCode())));
        assertThat(allUsers).noneMatch(u -> u.getRoles().stream().anyMatch(r -> "ANALISTA_PRODUCCION".equals(r.getCode())));

        // 4. ADMINISTRADOR has all 5 planning permissions
        Role adminRole = roleRepository.findByCodeWithPermissions("ADMINISTRADOR").orElseThrow();
        Set<String> adminPerms = adminRole.getPermissions().stream().map(Permission::getCode).collect(Collectors.toSet());
        assertThat(adminPerms).containsAll(expectedPlanningPerms);

        // 5. SUPERVISOR has all 5 planning permissions
        Role supRole = roleRepository.findByCodeWithPermissions("SUPERVISOR").orElseThrow();
        Set<String> supPerms = supRole.getPermissions().stream().map(Permission::getCode).collect(Collectors.toSet());
        assertThat(supPerms).containsAll(expectedPlanningPerms);

        // 6. JEFE_PRODUCCION has all 5 planning permissions
        Set<String> jefePerms = jefeRole.getPermissions().stream().map(Permission::getCode).collect(Collectors.toSet());
        assertThat(jefePerms).containsAll(expectedPlanningPerms);

        // 7. ANALISTA_PRODUCCION has PROGRAMACION_VER only (no mutation permissions)
        Set<String> analistaPerms = analistaRole.getPermissions().stream().map(Permission::getCode).collect(Collectors.toSet());
        assertThat(analistaPerms).contains("PROGRAMACION_VER");
        assertThat(analistaPerms).doesNotContain(
            "PROGRAMACION_CREAR", "PROGRAMACION_REPROGRAMAR", "PROGRAMACION_CANCELAR", "COLA_PRIORIZAR"
        );

        // 8. CALIDAD has PROGRAMACION_VER only
        Role calidadRole = roleRepository.findByCodeWithPermissions("CALIDAD").orElseThrow();
        Set<String> calidadPerms = calidadRole.getPermissions().stream().map(Permission::getCode).collect(Collectors.toSet());
        assertThat(calidadPerms).contains("PROGRAMACION_VER");
        assertThat(calidadPerms).doesNotContain(
            "PROGRAMACION_CREAR", "PROGRAMACION_REPROGRAMAR", "PROGRAMACION_CANCELAR", "COLA_PRIORIZAR"
        );

        // 9. OPERARIO has PROGRAMACION_VER only
        Role operarioRole = roleRepository.findByCodeWithPermissions("OPERARIO").orElseThrow();
        Set<String> operarioPerms = operarioRole.getPermissions().stream().map(Permission::getCode).collect(Collectors.toSet());
        assertThat(operarioPerms).contains("PROGRAMACION_VER");
        assertThat(operarioPerms).doesNotContain(
            "PROGRAMACION_CREAR", "PROGRAMACION_REPROGRAMAR", "PROGRAMACION_CANCELAR", "COLA_PRIORIZAR"
        );
    }

    @Test
    @Transactional(readOnly = true)
    @DisplayName("Phase 5 execution permissions and role matrix are properly seeded")
    void phase5ExecutionPermissionsAndRoleAssignments() {
        // 1. All 3 canonical execution permissions exist in EXECUTION module
        List<String> expectedExecutionPerms = List.of(
            "EJECUCION_VER",
            "EJECUCION_INICIAR",
            "EJECUCION_FINALIZAR"
        );

        for (String permCode : expectedExecutionPerms) {
            Optional<Permission> perm = permissionRepository.findByCode(permCode);
            assertThat(perm).as("Permission %s must exist", permCode).isPresent();
            assertThat(perm.get().getModule()).isEqualTo("EXECUTION");
        }

        // 2. JEFE_PLANTA must NOT exist
        assertThat(roleRepository.findByCodeWithPermissions("JEFE_PLANTA")).isEmpty();

        // 3. ADMINISTRADOR has all 3 execution permissions
        Role adminRole = roleRepository.findByCodeWithPermissions("ADMINISTRADOR").orElseThrow();
        Set<String> adminPerms = adminRole.getPermissions().stream().map(Permission::getCode).collect(Collectors.toSet());
        assertThat(adminPerms).containsAll(expectedExecutionPerms);

        // 4. OPERARIO has all 3 execution permissions
        Role operarioRole = roleRepository.findByCodeWithPermissions("OPERARIO").orElseThrow();
        Set<String> operarioPerms = operarioRole.getPermissions().stream().map(Permission::getCode).collect(Collectors.toSet());
        assertThat(operarioPerms).containsAll(expectedExecutionPerms);

        // 5. SUPERVISOR has EJECUCION_VER only
        Role supRole = roleRepository.findByCodeWithPermissions("SUPERVISOR").orElseThrow();
        Set<String> supPerms = supRole.getPermissions().stream().map(Permission::getCode).collect(Collectors.toSet());
        assertThat(supPerms).contains("EJECUCION_VER");
        assertThat(supPerms).doesNotContain("EJECUCION_INICIAR", "EJECUCION_FINALIZAR");

        // 6. JEFE_PRODUCCION has EJECUCION_VER only
        Role jefeRole = roleRepository.findByCodeWithPermissions("JEFE_PRODUCCION").orElseThrow();
        Set<String> jefePerms = jefeRole.getPermissions().stream().map(Permission::getCode).collect(Collectors.toSet());
        assertThat(jefePerms).contains("EJECUCION_VER");
        assertThat(jefePerms).doesNotContain("EJECUCION_INICIAR", "EJECUCION_FINALIZAR");

        // 7. CALIDAD has EJECUCION_VER only
        Role calidadRole = roleRepository.findByCodeWithPermissions("CALIDAD").orElseThrow();
        Set<String> calidadPerms = calidadRole.getPermissions().stream().map(Permission::getCode).collect(Collectors.toSet());
        assertThat(calidadPerms).contains("EJECUCION_VER");
        assertThat(calidadPerms).doesNotContain("EJECUCION_INICIAR", "EJECUCION_FINALIZAR");

        // 8. ANALISTA_PRODUCCION has EJECUCION_VER only
        Role analistaRole = roleRepository.findByCodeWithPermissions("ANALISTA_PRODUCCION").orElseThrow();
        Set<String> analistaPerms = analistaRole.getPermissions().stream().map(Permission::getCode).collect(Collectors.toSet());
        assertThat(analistaPerms).contains("EJECUCION_VER");
        assertThat(analistaPerms).doesNotContain("EJECUCION_INICIAR", "EJECUCION_FINALIZAR");

        // 9. Non-production roles do not receive execution permissions
        for (String nonProdRole : List.of("MANTENIMIENTO", "ALMACEN", "SIG")) {
            Optional<Role> roleOpt = roleRepository.findByCodeWithPermissions(nonProdRole);
            if (roleOpt.isPresent()) {
                Set<String> perms = roleOpt.get().getPermissions().stream().map(Permission::getCode).collect(Collectors.toSet());
                assertThat(perms).doesNotContain("EJECUCION_VER", "EJECUCION_INICIAR", "EJECUCION_FINALIZAR");
            }
        }
    }

    @Test
    @DisplayName("Phase 6 downtime permissions and role matrix are properly seeded and reconciled")
    void phase6DowntimePermissionsAndRoleAssignments() {
        // 1. All 3 canonical downtime permissions exist in DOWNTIME module
        List<Permission> downtimePerms = permissionRepository.findByModule("DOWNTIME");
        assertThat(downtimePerms).hasSize(3);
        Set<String> permCodes = downtimePerms.stream().map(Permission::getCode).collect(Collectors.toSet());
        assertThat(permCodes).containsExactlyInAnyOrder("PARADA_VER", "PARADA_INICIAR", "PARADA_FINALIZAR");

        // 2. OPERARIO has all 3 downtime permissions
        Role operarioRole = roleRepository.findByCodeWithPermissions("OPERARIO").orElseThrow();
        Set<String> operarioPerms = operarioRole.getPermissions().stream().map(Permission::getCode).collect(Collectors.toSet());
        assertThat(operarioPerms).contains("PARADA_VER", "PARADA_INICIAR", "PARADA_FINALIZAR");

        // 3. ADMINISTRADOR has PARADA_VER only (NO physical mutation bypass)
        Role adminRole = roleRepository.findByCodeWithPermissions("ADMINISTRADOR").orElseThrow();
        Set<String> adminPerms = adminRole.getPermissions().stream().map(Permission::getCode).collect(Collectors.toSet());
        assertThat(adminPerms).contains("PARADA_VER");
        assertThat(adminPerms).doesNotContain("PARADA_INICIAR", "PARADA_FINALIZAR");

        // 4. Read-only roles have PARADA_VER only
        Role supervisorRole = roleRepository.findByCodeWithPermissions("SUPERVISOR").orElseThrow();
        Set<String> supPerms = supervisorRole.getPermissions().stream().map(Permission::getCode).collect(Collectors.toSet());
        assertThat(supPerms).contains("PARADA_VER");
        assertThat(supPerms).doesNotContain("PARADA_INICIAR", "PARADA_FINALIZAR");

        Role jefeRole = roleRepository.findByCodeWithPermissions("JEFE_PRODUCCION").orElseThrow();
        Set<String> jefePerms = jefeRole.getPermissions().stream().map(Permission::getCode).collect(Collectors.toSet());
        assertThat(jefePerms).contains("PARADA_VER");
        assertThat(jefePerms).doesNotContain("PARADA_INICIAR", "PARADA_FINALIZAR");

        Role analistaRole = roleRepository.findByCodeWithPermissions("ANALISTA_PRODUCCION").orElseThrow();
        Set<String> analistaPerms = analistaRole.getPermissions().stream().map(Permission::getCode).collect(Collectors.toSet());
        assertThat(analistaPerms).contains("PARADA_VER");
        assertThat(analistaPerms).doesNotContain("PARADA_INICIAR", "PARADA_FINALIZAR");

        Role calidadRole = roleRepository.findByCodeWithPermissions("CALIDAD").orElseThrow();
        Set<String> calidadPerms = calidadRole.getPermissions().stream().map(Permission::getCode).collect(Collectors.toSet());
        assertThat(calidadPerms).contains("PARADA_VER");
        assertThat(calidadPerms).doesNotContain("PARADA_INICIAR", "PARADA_FINALIZAR");

        // 5. ALMACEN and SIG do not receive downtime permissions
        for (String noDowntimeRole : List.of("ALMACEN", "SIG")) {
            Optional<Role> roleOpt = roleRepository.findByCodeWithPermissions(noDowntimeRole);
            if (roleOpt.isPresent()) {
                Set<String> perms = roleOpt.get().getPermissions().stream().map(Permission::getCode).collect(Collectors.toSet());
                assertThat(perms).doesNotContain("PARADA_VER", "PARADA_INICIAR", "PARADA_FINALIZAR");
            }
        }
    }

    @Test
    @Transactional(readOnly = true)
    @DisplayName("Phase 4 planning baseline scenario seeds realistic active schedule and backlog")
    void phase4PlanningScenarioBaseline() {
        // 1. OT-DEMO-001 is CONFIRMED
        UUID ot1Id = UUID.nameUUIDFromBytes("wo:OT-DEMO-001".getBytes(StandardCharsets.UTF_8));
        WorkOrder ot1 = workOrderRepository.findById(ot1Id).orElseThrow();
        assertThat(ot1.getStatus()).isEqualTo(WorkOrderStatus.CONFIRMED);

        // 2. HP-001 / OP-10 is SCHEDULED
        UUID hp1Id = UUID.nameUUIDFromBytes("hp:HP-001".getBytes(StandardCharsets.UTF_8));
        Hp hp1 = hpRepository.findById(hp1Id).orElseThrow();
        List<Operation> hp1Ops = operationRepository.findByHpIdOrderBySequenceNoAsc(hp1.getId());
        Operation hp1Op10 = hp1Ops.get(0);
        assertThat(hp1Op10.getCode()).isEqualTo("OP-10");
        assertThat(hp1Op10.getStatus()).isEqualTo(OperationStatus.SCHEDULED);

        // 3. Exactly one active schedule exists on EST-CNC-014 ("Torno CNC 01")
        UUID wsCnc014Id = UUID.nameUUIDFromBytes("ws:EST-CNC-014".getBytes(StandardCharsets.UTF_8));
        Workstation wsCnc014 = workstationRepository.findById(wsCnc014Id).orElseThrow();
        List<OperationSchedule> activeSchedules = operationScheduleRepository.findByWorkstationIdAndScheduledDateAndShiftIdAndStatusOrderByQueuePositionAsc(
            wsCnc014.getId(),
            LocalDate.now(Clock.systemUTC()).plusDays(1),
            UUID.nameUUIDFromBytes("shift:TURNO-1".getBytes(StandardCharsets.UTF_8)),
            OperationScheduleStatus.SCHEDULED
        );
        assertThat(activeSchedules).hasSize(1);

        OperationSchedule schedule = activeSchedules.get(0);
        assertThat(schedule.getOperation().getId()).isEqualTo(hp1Op10.getId());
        assertThat(schedule.getWorkstation().getCode()).isEqualTo("EST-CNC-014");
        assertThat(schedule.getShift().getCode()).isEqualTo("TURNO-1");
        assertThat(schedule.getQueuePosition()).isEqualTo(1);
        assertThat(schedule.getScheduledBy().getUsername()).isEqualTo("supervisor.planta2");
        assertThat(schedule.getPreviousSchedule()).isNull();
        assertThat(schedule.getStatus()).isEqualTo(OperationScheduleStatus.SCHEDULED);

        // 4. Backlog: HP-002 / OP-10 remains READY with canonical duration 40 min
        UUID hp2Id = UUID.nameUUIDFromBytes("hp:HP-002".getBytes(StandardCharsets.UTF_8));
        Hp hp2 = hpRepository.findById(hp2Id).orElseThrow();
        List<Operation> hp2Ops = operationRepository.findByHpIdOrderBySequenceNoAsc(hp2.getId());
        Operation hp2Op10 = hp2Ops.get(0);
        assertThat(hp2Op10.getCode()).isEqualTo("OP-10");
        assertThat(hp2Op10.getStatus()).isEqualTo(OperationStatus.READY);
        assertThat(hp2Op10.getEstimatedDurationMinutes()).isEqualTo(40);
        assertThat(operationScheduleRepository.findByOperationIdAndStatus(
            hp2Op10.getId(), OperationScheduleStatus.SCHEDULED
        )).isEmpty();
    }

    @Test
    @Transactional(readOnly = true)
    @DisplayName("Floor queue on EST-CNC-014 is accessible to operario.carlos under ARE-MEC-01 scope")
    void phase4FloorQueueAccessibilityForOperarioCarlos() {
        UUID wsCnc014Id = UUID.nameUUIDFromBytes("ws:EST-CNC-014".getBytes(StandardCharsets.UTF_8));
        Workstation wsCnc014 = workstationRepository.findById(wsCnc014Id).orElseThrow();
        assertThat(wsCnc014.getArea().getCode()).isEqualTo("ARE-MEC-01");

        User operarioCarlos = userRepository.findWithDetailsByUsername("operario.carlos").orElseThrow();
        assertThat(operarioCarlos.getScopes()).anyMatch(
            s -> s.getScopeType() == ScopeType.AREA && "ARE-MEC-01".equals(s.getArea().getCode())
        );
    }

    @Test
    @DisplayName("DemoDataSeeder rerun does not overwrite runtime modifications to existing schedules")
    void phase4RerunDoesNotOverwriteRuntimeModifications() {
        UUID expectedScheduleId = UUID.nameUUIDFromBytes(
            "schedule:OT-DEMO-001:HP-001:OP-10".getBytes(StandardCharsets.UTF_8)
        );
        OperationSchedule schedule = operationScheduleRepository.findById(expectedScheduleId).orElseThrow();
        schedule.setQueuePosition(42);
        operationScheduleRepository.saveAndFlush(schedule);

        // Re-run seeder
        demoDataSeeder.run(null);

        // Verify runtime modifications are preserved
        OperationSchedule reloaded = operationScheduleRepository.findById(expectedScheduleId).orElseThrow();
        assertThat(reloaded.getQueuePosition()).isEqualTo(42);

        // Restore original state for cleanliness
        reloaded.setQueuePosition(1);
        operationScheduleRepository.saveAndFlush(reloaded);
    }

    @Test
    @Transactional(readOnly = true)
    @DisplayName("Fresh seed establishes canonical Workstation, Machine, and Device topology")
    void phase4FreshTopologyWorkstationMachineAndDeviceAssignments() {
        // EST-CNC-014: "Torno CNC 01" -> ST20-01 (TORNEADO_CNC)
        Workstation wsCnc014 = workstationRepository.findAll().stream()
            .filter(w -> "EST-CNC-014".equals(w.getCode()))
            .findFirst().orElseThrow();
        assertThat(wsCnc014.getName()).isEqualTo("Torno CNC 01");

        MachineAssignment assign014 = machineAssignmentRepository.findByWorkstationIdAndValidToIsNull(wsCnc014.getId()).orElseThrow();
        assertThat(assign014.getMachine().getCode()).isEqualTo("ST20-01");
        assertThat(assign014.getMachine().getCapabilities()).extracting(Capability::getCode).contains("TORNEADO_CNC");

        // EST-CNC-015: "Centro de Mecanizado 5 Ejes" -> VF2YT-01 (FRESADO_5EJES)
        Workstation wsCnc015 = workstationRepository.findAll().stream()
            .filter(w -> "EST-CNC-015".equals(w.getCode()))
            .findFirst().orElseThrow();
        assertThat(wsCnc015.getName()).isEqualTo("Centro de Mecanizado 5 Ejes");

        MachineAssignment assign015 = machineAssignmentRepository.findByWorkstationIdAndValidToIsNull(wsCnc015.getId()).orElseThrow();
        assertThat(assign015.getMachine().getCode()).isEqualTo("VF2YT-01");
        assertThat(assign015.getMachine().getCapabilities()).extracting(Capability::getCode).contains("FRESADO_5EJES");

        // TAB-017: active DeviceAssignment -> EST-CNC-014
        Device tab017 = deviceRepository.findAll().stream()
            .filter(d -> "TAB-017".equals(d.getCode()))
            .findFirst().orElseThrow();
        DeviceAssignment devAssign017 = deviceAssignmentRepository.findByDeviceIdAndValidToIsNull(tab017.getId()).orElseThrow();
        assertThat(devAssign017.getWorkstation().getCode()).isEqualTo("EST-CNC-014");
    }

    @Test
    @DisplayName("DemoDataSeeder rerun preserves existing active machine assignments and does not force re-assignment")
    void phase4IncrementalRerunPreservesActiveMachineAssignments() {
        Machine st20 = machineRepository.findAll().stream()
            .filter(m -> "ST20-01".equals(m.getCode()))
            .findFirst().orElseThrow();
        MachineAssignment initialAssignment = machineAssignmentRepository
            .findByMachineIdAndValidToIsNull(st20.getId()).orElseThrow();
        assertThat(initialAssignment.getWorkstation().getCode()).isEqualTo("EST-CNC-014");

        // Simulate runtime change: close initial assignment and assign ST20-01 to EST-HID-001
        Workstation wsHid001 = workstationRepository.findAll().stream()
            .filter(w -> "EST-HID-001".equals(w.getCode()))
            .findFirst().orElseThrow();

        initialAssignment.close(Instant.now());
        machineAssignmentRepository.saveAndFlush(initialAssignment);

        MachineAssignment runtimeAssignment = new MachineAssignment(
            UUID.randomUUID(),
            st20,
            wsHid001,
            Instant.now(),
            null,
            "Reubicación temporal en runtime",
            "supervisor.planta2",
            Instant.now()
        );
        machineAssignmentRepository.saveAndFlush(runtimeAssignment);

        // Re-run seeder
        demoDataSeeder.run(null);

        // Verify seeder did NOT force ST20-01 back to EST-CNC-014 or create duplicate active assignment
        List<MachineAssignment> activeAssignments = machineAssignmentRepository
            .findByMachineIdOrderByValidFromDesc(st20.getId())
            .stream()
            .filter(a -> a.getValidTo() == null)
            .toList();

        assertThat(activeAssignments).hasSize(1);
        assertThat(activeAssignments.get(0).getWorkstation().getCode()).isEqualTo("EST-HID-001");
        assertThat(activeAssignments.get(0).getReason()).isEqualTo("Reubicación temporal en runtime");

        // Restore clean baseline for subsequent tests
        machineAssignmentRepository.delete(runtimeAssignment);
        machineAssignmentRepository.delete(initialAssignment);
        MachineAssignment restored = new MachineAssignment(
            initialAssignment.getId(),
            st20,
            initialAssignment.getWorkstation(),
            initialAssignment.getValidFrom(),
            null,
            initialAssignment.getReason(),
            initialAssignment.getAssignedBy(),
            initialAssignment.getCreatedAt()
        );
        machineAssignmentRepository.saveAndFlush(restored);
    }

    @Test
    @DisplayName("Second execution of DemoDataSeeder does not duplicate execution permissions or role mappings")
    void demoDataSeederIdempotencyForExecutionPermissions() throws Exception {
        long initialPermCount = permissionRepository.count();
        Role operarioRoleBefore = roleRepository.findByCodeWithPermissions("OPERARIO").orElseThrow();
        int operarioPermCountBefore = operarioRoleBefore.getPermissions().size();

        // Re-run seeder
        demoDataSeeder.run(null);

        long afterPermCount = permissionRepository.count();
        Role operarioRoleAfter = roleRepository.findByCodeWithPermissions("OPERARIO").orElseThrow();
        int operarioPermCountAfter = operarioRoleAfter.getPermissions().size();

        assertThat(afterPermCount).isEqualTo(initialPermCount);
        assertThat(operarioPermCountAfter).isEqualTo(operarioPermCountBefore);
    }

    @Test
    @DisplayName("Phase 8 warehouse permissions and role matrix are properly seeded and reconciled")
    void phase8WarehousePermissionsAndRoleAssignments() {
        // 1. All 7 canonical warehouse permissions exist in WAREHOUSE module
        List<Permission> warehousePerms = permissionRepository.findByModule("WAREHOUSE");
        assertThat(warehousePerms).hasSize(7);
        Set<String> permCodes = warehousePerms.stream().map(Permission::getCode).collect(Collectors.toSet());
        assertThat(permCodes).containsExactlyInAnyOrder(
                "ALMACEN_VER", "ALMACEN_RECIBIR", "ALMACEN_DESPACHAR",
                "ALMACEN_TRANSFERIR", "ALMACEN_AJUSTAR", "ITEM_GESTIONAR", "ALMACEN_GESTIONAR"
        );

        // 2. ALMACEN has all 7 warehouse permissions
        Role almacenRole = roleRepository.findByCodeWithPermissions("ALMACEN").orElseThrow();
        Set<String> almacenPerms = almacenRole.getPermissions().stream().map(Permission::getCode).collect(Collectors.toSet());
        assertThat(almacenPerms).contains(
                "ALMACEN_VER", "ALMACEN_RECIBIR", "ALMACEN_DESPACHAR",
                "ALMACEN_TRANSFERIR", "ALMACEN_AJUSTAR", "ITEM_GESTIONAR", "ALMACEN_GESTIONAR"
        );

        // 3. ADMINISTRADOR has master data and read permissions, NO operational mutations
        Role adminRole = roleRepository.findByCodeWithPermissions("ADMINISTRADOR").orElseThrow();
        Set<String> adminPerms = adminRole.getPermissions().stream().map(Permission::getCode).collect(Collectors.toSet());
        assertThat(adminPerms).contains("ALMACEN_VER", "ITEM_GESTIONAR", "ALMACEN_GESTIONAR");
        assertThat(adminPerms).doesNotContain("ALMACEN_RECIBIR", "ALMACEN_DESPACHAR", "ALMACEN_TRANSFERIR", "ALMACEN_AJUSTAR");

        // 4. Read-only roles have ALMACEN_VER only
        for (String readRoleName : List.of("SUPERVISOR", "JEFE_PRODUCCION", "ANALISTA_PRODUCCION", "CALIDAD")) {
            Role r = roleRepository.findByCodeWithPermissions(readRoleName).orElseThrow();
            Set<String> perms = r.getPermissions().stream().map(Permission::getCode).collect(Collectors.toSet());
            assertThat(perms).contains("ALMACEN_VER");
            assertThat(perms).doesNotContain("ALMACEN_RECIBIR", "ALMACEN_DESPACHAR", "ALMACEN_TRANSFERIR", "ALMACEN_AJUSTAR", "ITEM_GESTIONAR", "ALMACEN_GESTIONAR");
        }

        roleRepository.findByCodeWithPermissions("SIG").ifPresent(sigRole -> {
            Set<String> sigPerms = sigRole.getPermissions().stream().map(Permission::getCode).collect(Collectors.toSet());
            assertThat(sigPerms).contains("ALMACEN_VER");
            assertThat(sigPerms).doesNotContain("ALMACEN_RECIBIR", "ALMACEN_DESPACHAR", "ALMACEN_TRANSFERIR", "ALMACEN_AJUSTAR", "ITEM_GESTIONAR", "ALMACEN_GESTIONAR");
        });

        // 5. OPERARIO and MANTENIMIENTO do NOT receive warehouse permissions
        for (String noWarehouseRole : List.of("OPERARIO", "MANTENIMIENTO")) {
            Optional<Role> roleOpt = roleRepository.findByCodeWithPermissions(noWarehouseRole);
            if (roleOpt.isPresent()) {
                Set<String> perms = roleOpt.get().getPermissions().stream().map(Permission::getCode).collect(Collectors.toSet());
                assertThat(perms).doesNotContain(
                        "ALMACEN_VER", "ALMACEN_RECIBIR", "ALMACEN_DESPACHAR",
                        "ALMACEN_TRANSFERIR", "ALMACEN_AJUSTAR", "ITEM_GESTIONAR", "ALMACEN_GESTIONAR"
                );
            }
        }

        // 6. Demo user for ALMACEN exists
        User userAlm = userRepository.findWithDetailsByUsername("almacen.demo").orElseThrow();
        assertThat(userAlm.getRoles()).extracting(Role::getCode).contains("ALMACEN");
    }

    @Test
    @DisplayName("Phase 9 SIG permissions, role matrix, worker and demo user are properly seeded")
    void phase9SigPermissionsAndRoleAssignments() {
        // 1. All 7 canonical SIG permissions exist in SIG module
        List<Permission> sigPerms = permissionRepository.findByModule("SIG");
        assertThat(sigPerms).hasSize(7);
        Set<String> permCodes = sigPerms.stream().map(Permission::getCode).collect(Collectors.toSet());
        assertThat(permCodes).containsExactlyInAnyOrder(
                "SIG_VER", "SIG_EVENTO_REGISTRAR", "SIG_EVENTO_GESTIONAR",
                "SIG_CERRAR", "SIG_IPERC_GESTIONAR", "SIG_EPP_GESTIONAR", "SIG_RESIDUO_GESTIONAR"
        );

        // 2. SIG role has all 7 SIG permissions plus ALMACEN_VER
        Role sigRole = roleRepository.findByCodeWithPermissions("SIG").orElseThrow();
        Set<String> rolePerms = sigRole.getPermissions().stream().map(Permission::getCode).collect(Collectors.toSet());
        assertThat(rolePerms).contains(
                "SIG_VER", "SIG_EVENTO_REGISTRAR", "SIG_EVENTO_GESTIONAR",
                "SIG_CERRAR", "SIG_IPERC_GESTIONAR", "SIG_EPP_GESTIONAR", "SIG_RESIDUO_GESTIONAR",
                "ALMACEN_VER"
        );

        // 3. ADMINISTRADOR has SIG_VER and SIG_EVENTO_REGISTRAR
        Role adminRole = roleRepository.findByCodeWithPermissions("ADMINISTRADOR").orElseThrow();
        Set<String> adminPerms = adminRole.getPermissions().stream().map(Permission::getCode).collect(Collectors.toSet());
        assertThat(adminPerms).contains("SIG_VER", "SIG_EVENTO_REGISTRAR");
        assertThat(adminPerms).doesNotContain("SIG_EVENTO_GESTIONAR", "SIG_CERRAR", "SIG_IPERC_GESTIONAR", "SIG_EPP_GESTIONAR", "SIG_RESIDUO_GESTIONAR");

        // 4. SUPERVISOR has SIG_VER, SIG_EVENTO_REGISTRAR, SIG_EVENTO_GESTIONAR, SIG_EPP_GESTIONAR, SIG_RESIDUO_GESTIONAR
        Role supervisorRole = roleRepository.findByCodeWithPermissions("SUPERVISOR").orElseThrow();
        Set<String> supPerms = supervisorRole.getPermissions().stream().map(Permission::getCode).collect(Collectors.toSet());
        assertThat(supPerms).contains("SIG_VER", "SIG_EVENTO_REGISTRAR", "SIG_EVENTO_GESTIONAR", "SIG_EPP_GESTIONAR", "SIG_RESIDUO_GESTIONAR");
        assertThat(supPerms).doesNotContain("SIG_CERRAR", "SIG_IPERC_GESTIONAR");

        // 5. OPERARIO has SIG_VER and SIG_EVENTO_REGISTRAR
        Role operarioRole = roleRepository.findByCodeWithPermissions("OPERARIO").orElseThrow();
        Set<String> opPerms = operarioRole.getPermissions().stream().map(Permission::getCode).collect(Collectors.toSet());
        assertThat(opPerms).contains("SIG_VER", "SIG_EVENTO_REGISTRAR");
        assertThat(opPerms).doesNotContain("SIG_EVENTO_GESTIONAR", "SIG_CERRAR", "SIG_IPERC_GESTIONAR", "SIG_EPP_GESTIONAR", "SIG_RESIDUO_GESTIONAR");

        // 6. CALIDAD has SIG_VER and SIG_EVENTO_REGISTRAR
        Role calidadRole = roleRepository.findByCodeWithPermissions("CALIDAD").orElseThrow();
        Set<String> calPerms = calidadRole.getPermissions().stream().map(Permission::getCode).collect(Collectors.toSet());
        assertThat(calPerms).contains("SIG_VER", "SIG_EVENTO_REGISTRAR");
        assertThat(calPerms).doesNotContain("SIG_EVENTO_GESTIONAR", "SIG_CERRAR", "SIG_IPERC_GESTIONAR", "SIG_EPP_GESTIONAR", "SIG_RESIDUO_GESTIONAR");

        // 7. MANTENIMIENTO has SIG_VER and SIG_EVENTO_REGISTRAR if role exists
        roleRepository.findByCodeWithPermissions("MANTENIMIENTO").ifPresent(mantRole -> {
            Set<String> mantPerms = mantRole.getPermissions().stream().map(Permission::getCode).collect(Collectors.toSet());
            assertThat(mantPerms).contains("SIG_VER", "SIG_EVENTO_REGISTRAR");
            assertThat(mantPerms).doesNotContain("SIG_EVENTO_GESTIONAR", "SIG_CERRAR", "SIG_IPERC_GESTIONAR", "SIG_EPP_GESTIONAR", "SIG_RESIDUO_GESTIONAR");
        });

        // 8. ALMACEN has only SIG_VER
        Role almacenRole = roleRepository.findByCodeWithPermissions("ALMACEN").orElseThrow();
        Set<String> almPerms = almacenRole.getPermissions().stream().map(Permission::getCode).collect(Collectors.toSet());
        assertThat(almPerms).contains("SIG_VER");
        assertThat(almPerms).doesNotContain("SIG_EVENTO_REGISTRAR", "SIG_EVENTO_GESTIONAR", "SIG_CERRAR", "SIG_IPERC_GESTIONAR", "SIG_EPP_GESTIONAR", "SIG_RESIDUO_GESTIONAR");

        // 9. JEFE_PRODUCCION has SIG_VER, SIG_EVENTO_REGISTRAR, SIG_EVENTO_GESTIONAR
        Role jefeProdRole = roleRepository.findByCodeWithPermissions("JEFE_PRODUCCION").orElseThrow();
        Set<String> jpPerms = jefeProdRole.getPermissions().stream().map(Permission::getCode).collect(Collectors.toSet());
        assertThat(jpPerms).contains("SIG_VER", "SIG_EVENTO_REGISTRAR", "SIG_EVENTO_GESTIONAR");
        assertThat(jpPerms).doesNotContain("SIG_CERRAR", "SIG_IPERC_GESTIONAR", "SIG_EPP_GESTIONAR", "SIG_RESIDUO_GESTIONAR");

        // 10. ANALISTA_PRODUCCION has only SIG_VER
        Role analistaRole = roleRepository.findByCodeWithPermissions("ANALISTA_PRODUCCION").orElseThrow();
        Set<String> analistaPerms = analistaRole.getPermissions().stream().map(Permission::getCode).collect(Collectors.toSet());
        assertThat(analistaPerms).contains("SIG_VER");
        assertThat(analistaPerms).doesNotContain("SIG_EVENTO_REGISTRAR", "SIG_EVENTO_GESTIONAR", "SIG_CERRAR", "SIG_IPERC_GESTIONAR", "SIG_EPP_GESTIONAR", "SIG_RESIDUO_GESTIONAR");

        // 11. Demo user for SIG exists and has SIG role with company scope
        User userSig = userRepository.findWithDetailsByUsername("sig.demo").orElseThrow();
        assertThat(userSig.getRoles()).extracting(Role::getCode).contains("SIG");
        assertThat(userSig.getScopes()).extracting(s -> s.getScopeType().name()).contains("COMPANY");
    }
}
