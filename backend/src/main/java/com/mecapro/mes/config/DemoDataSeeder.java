package com.mecapro.mes.config;

import com.mecapro.mes.identity.domain.Permission;
import com.mecapro.mes.identity.domain.Role;
import com.mecapro.mes.identity.domain.ScopeType;
import com.mecapro.mes.identity.domain.User;
import com.mecapro.mes.identity.domain.UserScope;
import com.mecapro.mes.identity.domain.UserStatus;
import com.mecapro.mes.identity.domain.Worker;
import com.mecapro.mes.identity.infrastructure.PermissionRepository;
import com.mecapro.mes.identity.infrastructure.RoleRepository;
import com.mecapro.mes.identity.infrastructure.UserRepository;
import com.mecapro.mes.identity.infrastructure.UserScopeRepository;
import com.mecapro.mes.identity.infrastructure.WorkerRepository;
import com.mecapro.mes.organization.domain.Area;
import com.mecapro.mes.organization.domain.AreaStatus;
import com.mecapro.mes.organization.domain.AreaType;
import com.mecapro.mes.organization.domain.Company;
import com.mecapro.mes.organization.domain.Plant;
import com.mecapro.mes.organization.domain.PlantStatus;
import com.mecapro.mes.organization.domain.Shift;
import com.mecapro.mes.organization.domain.Workstation;
import com.mecapro.mes.organization.domain.WorkstationStatus;
import com.mecapro.mes.organization.domain.WorkstationType;
import com.mecapro.mes.organization.infrastructure.AreaRepository;
import com.mecapro.mes.organization.infrastructure.CompanyRepository;
import com.mecapro.mes.organization.infrastructure.PlantRepository;
import com.mecapro.mes.organization.infrastructure.ShiftRepository;
import com.mecapro.mes.organization.infrastructure.WorkstationRepository;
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
import com.mecapro.mes.resources.domain.DeviceStatus;
import com.mecapro.mes.resources.domain.DeviceType;
import com.mecapro.mes.resources.domain.Machine;
import com.mecapro.mes.resources.domain.MachineAssignment;
import com.mecapro.mes.resources.domain.OperationalStatus;
import com.mecapro.mes.resources.infrastructure.CapabilityRepository;
import com.mecapro.mes.resources.infrastructure.DeviceAssignmentRepository;
import com.mecapro.mes.resources.infrastructure.DeviceRepository;
import com.mecapro.mes.resources.infrastructure.MachineAssignmentRepository;
import com.mecapro.mes.resources.infrastructure.MachineRepository;
import com.mecapro.mes.planning.domain.OperationSchedule;
import com.mecapro.mes.planning.domain.OperationScheduleStatus;
import com.mecapro.mes.planning.infrastructure.OperationScheduleRepository;
import com.mecapro.mes.warehouse.domain.Item;
import com.mecapro.mes.warehouse.domain.ItemType;
import com.mecapro.mes.warehouse.infrastructure.ItemRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Deterministic, incrementally idempotent demo data seeder for local development, demo, and integration test environments.
 * Active exclusively with profiles "local", "dev", or "demo" when 'mecapro.demo.seed.enabled=true'.
 *
 * Each entity and association is ensured and reconciled independently by natural key / code,
 * avoiding coarse early-returns and safely supporting iterative schema evolution across project phases.
 */
@Component
@Profile({"local", "dev", "demo"})
@ConditionalOnProperty(name = "mecapro.demo.seed.enabled", havingValue = "true")
public class DemoDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);

    // Phase 8 Warehouse: Item referenced by seeded WorkOrders. Task 3 / Flyway V8 must seed this Item.
    public static final UUID DEMO_ITEM_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");

    private final CompanyRepository companyRepository;
    private final PlantRepository plantRepository;
    private final AreaRepository areaRepository;
    private final WorkstationRepository workstationRepository;
    private final ShiftRepository shiftRepository;
    private final CapabilityRepository capabilityRepository;
    private final MachineRepository machineRepository;
    private final MachineAssignmentRepository machineAssignmentRepository;
    private final DeviceRepository deviceRepository;
    private final DeviceAssignmentRepository deviceAssignmentRepository;
    private final WorkerRepository workerRepository;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PermissionRepository permissionRepository;
    private final UserScopeRepository userScopeRepository;
    private final CustomerRepository customerRepository;
    private final WorkOrderRepository workOrderRepository;
    private final HpRepository hpRepository;
    private final OperationRepository operationRepository;
    private final OperationScheduleRepository operationScheduleRepository;
    private final ItemRepository itemRepository;
    private final Clock clock;
    private final PasswordEncoder passwordEncoder;
    private final String demoSeedPassword;

    public DemoDataSeeder(
            CompanyRepository companyRepository,
            PlantRepository plantRepository,
            AreaRepository areaRepository,
            WorkstationRepository workstationRepository,
            ShiftRepository shiftRepository,
            CapabilityRepository capabilityRepository,
            MachineRepository machineRepository,
            MachineAssignmentRepository machineAssignmentRepository,
            DeviceRepository deviceRepository,
            DeviceAssignmentRepository deviceAssignmentRepository,
            WorkerRepository workerRepository,
            UserRepository userRepository,
            RoleRepository roleRepository,
            PermissionRepository permissionRepository,
            UserScopeRepository userScopeRepository,
            CustomerRepository customerRepository,
            WorkOrderRepository workOrderRepository,
            HpRepository hpRepository,
            OperationRepository operationRepository,
            OperationScheduleRepository operationScheduleRepository,
            ItemRepository itemRepository,
            Clock clock,
            PasswordEncoder passwordEncoder,
            @Value("${mecapro.demo.seed.password:}") String demoSeedPassword) {
        this.companyRepository = companyRepository;
        this.plantRepository = plantRepository;
        this.areaRepository = areaRepository;
        this.workstationRepository = workstationRepository;
        this.shiftRepository = shiftRepository;
        this.capabilityRepository = capabilityRepository;
        this.machineRepository = machineRepository;
        this.machineAssignmentRepository = machineAssignmentRepository;
        this.deviceRepository = deviceRepository;
        this.deviceAssignmentRepository = deviceAssignmentRepository;
        this.workerRepository = workerRepository;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.permissionRepository = permissionRepository;
        this.userScopeRepository = userScopeRepository;
        this.customerRepository = customerRepository;
        this.workOrderRepository = workOrderRepository;
        this.hpRepository = hpRepository;
        this.operationRepository = operationRepository;
        this.operationScheduleRepository = operationScheduleRepository;
        this.itemRepository = itemRepository;
        this.clock = clock != null ? clock : Clock.systemUTC();
        this.passwordEncoder = passwordEncoder;
        this.demoSeedPassword = demoSeedPassword;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (demoSeedPassword == null || demoSeedPassword.isBlank()) {
            throw new IllegalStateException("Property 'mecapro.demo.seed.password' must be specified when mecapro.demo.seed.enabled=true.");
        }

        log.info("DemoDataSeeder: Running incremental demographic and operational seed for Phase 2 and Phase 3...");

        Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        Instant past30d = now.minus(30, ChronoUnit.DAYS);

        // ==========================================
        // PHASE 2: MASTER DATA & INFRASTRUCTURE
        // ==========================================

        // 1. Company
        Company company = ensureCompany(
            "CMP-MECA-01",
            "Meca-PRO Industrial S.A.C.",
            "20123456789",
            true,
            past30d
        );

        // 2. Plants
        Plant plant1 = ensurePlant(
            company,
            "PL-01",
            "Planta Principal",
            "Sede Central y Administración",
            "Av. Industrial 123, Lima",
            PlantStatus.ACTIVA,
            past30d
        );
        Plant plant2 = ensurePlant(
            company,
            "PL-02",
            "Planta Mecanizado",
            "Planta de Mecanizado de Alta Precisión",
            "Calle Los Metalúrgicos 456, Callao",
            PlantStatus.ACTIVA,
            past30d
        );
        Plant plant4 = ensurePlant(
            company,
            "PL-04",
            "Planta Ensamble y Pruebas",
            "Ensamble final y pruebas hidrostáticas",
            "Av. Fabricaciones 789, Lima",
            PlantStatus.ACTIVA,
            past30d
        );

        // 3. Areas
        Area areaMec = ensureArea(
            plant2,
            "ARE-MEC-01",
            "Torno y Fresa CNC",
            AreaType.MECANIZADO,
            AreaStatus.ACTIVA,
            past30d
        );
        Area areaHid = ensureArea(
            plant2,
            "ARE-HID-01",
            "Sistemas Hidráulicos",
            AreaType.HIDRAULICA,
            AreaStatus.ACTIVA,
            past30d
        );
        Area areaEns = ensureArea(
            plant4,
            "ARE-ENS-01",
            "Ensamble Mecánico",
            AreaType.ACABADOS,
            AreaStatus.ACTIVA,
            past30d
        );
        Area areaCal = ensureArea(
            plant4,
            "ARE-CAL-01",
            "Control de Calidad",
            AreaType.CALIDAD,
            AreaStatus.ACTIVA,
            past30d
        );

        // 4. Workstations
        Workstation wsCnc014 = ensureWorkstation(
            areaMec,
            "EST-CNC-014",
            "Torno CNC 01",
            WorkstationType.MAQUINA_CNC,
            WorkstationStatus.ACTIVA,
            past30d
        );
        Workstation wsCnc015 = ensureWorkstation(
            areaMec,
            "EST-CNC-015",
            "Centro de Mecanizado 5 Ejes",
            WorkstationType.MAQUINA_CNC,
            WorkstationStatus.ACTIVA,
            past30d
        );
        Workstation wsHid001 = ensureWorkstation(
            areaHid,
            "EST-HID-001",
            "Banco de Pruebas Hidráulicas",
            WorkstationType.BANCO_HIDRAULICO,
            WorkstationStatus.ACTIVA,
            past30d
        );
        Workstation wsEns001 = ensureWorkstation(
            areaEns,
            "EST-ENS-001",
            "Puesto de Ensamble A",
            WorkstationType.PUESTO_ACABADO,
            WorkstationStatus.ACTIVA,
            past30d
        );

        // 5. Shifts
        ensureShift(
            company,
            "TURNO-1",
            "Turno Mañana",
            LocalTime.of(7, 0),
            LocalTime.of(15, 30),
            true,
            past30d
        );
        ensureShift(
            company,
            "TURNO-2",
            "Turno Tarde",
            LocalTime.of(15, 30),
            LocalTime.of(23, 0),
            true,
            past30d
        );

        // 6. Capabilities
        Capability capTorneado = ensureCapability(
            "TORNEADO_CNC",
            "Torneado CNC",
            "Capacidad de torneado CNC de precisión hasta 4 ejes",
            past30d
        );
        Capability capFresado = ensureCapability(
            "FRESADO_5EJES",
            "Fresado 5 Ejes",
            "Mecanizado simultáneo de 5 ejes para geometrías complejas",
            past30d
        );
        Capability capPresion = ensureCapability(
            "PRUEBA_PRESION",
            "Prueba de Presión Hidráulica",
            "Ensayos hidrostáticos de hasta 5000 PSI",
            past30d
        );

        // 7. Machines & Assignments
        Machine machineVf2 = ensureMachine(
            company,
            "VF2YT-01",
            "Haas VF-2YT",
            "CENTRO_MECANIZADO",
            "Haas Automation",
            "VF-2YT",
            "VF2YT-2024-001",
            OperationalStatus.OPERATIVA,
            true,
            past30d,
            Set.of(capFresado)
        );

        Machine machineSt20 = ensureMachine(
            company,
            "ST20-01",
            "Haas ST-20",
            "TORNO_CNC",
            "Haas Automation",
            "ST-20",
            "ST20-2023-088",
            OperationalStatus.OPERATIVA,
            true,
            past30d,
            Set.of(capTorneado)
        );

        ensureMachineAssignment(
            machineSt20,
            wsCnc014,
            past30d,
            "Asignación operativa inicial",
            "admin.demo",
            past30d
        );

        ensureMachineAssignment(
            machineVf2,
            wsCnc015,
            past30d,
            "Asignación operativa inicial",
            "admin.demo",
            past30d
        );

        // 8. Devices & Device Assignments
        Device devTab017 = ensureDevice(
            company,
            "TAB-017",
            "Tablet Torno 1",
            DeviceType.TABLET,
            DeviceStatus.ACTIVE,
            past30d
        );

        ensureDeviceAssignment(
            devTab017,
            wsCnc014,
            past30d,
            "Asignación inicial de terminal",
            "admin.demo",
            past30d
        );

        ensureDevice(
            company,
            "TAB-044",
            "Tablet Reserva",
            DeviceType.TABLET,
            DeviceStatus.ACTIVE,
            past30d
        );

        // 9. Workers
        Worker workerCarlos = ensureWorker(
            company,
            "WOR-001",
            "Carlos",
            "Mendoza",
            "45892134",
            true,
            past30d
        );
        Worker workerJorge = ensureWorker(
            company,
            "WOR-002",
            "Jorge",
            "Ramírez",
            "41235678",
            true,
            past30d
        );
        Worker workerLaura = ensureWorker(
            company,
            "WOR-003",
            "Laura",
            "Silva",
            "47891234",
            true,
            past30d
        );
        Worker workerMario = ensureWorker(
            company,
            "WOR-004",
            "Mario",
            "Quispe",
            "43567890",
            true,
            past30d
        );
        Worker workerAdmin = ensureWorker(
            company,
            "WOR-000",
            "Admin",
            "Sistema",
            "10000001",
            true,
            past30d
        );

        // 10. Permissions (Phase 2)
        Permission pPlantaVer = ensurePermission("PLANTA_VER", "Ver plantas", "ORGANIZATION", past30d);
        Permission pPlantaGest = ensurePermission("PLANTA_GESTIONAR", "Gestionar plantas", "ORGANIZATION", past30d);
        Permission pEstacionGest = ensurePermission("ESTACION_GESTIONAR", "Gestionar estaciones", "ORGANIZATION", past30d);
        Permission pMaquinaVer = ensurePermission("MAQUINA_VER", "Ver máquinas", "RESOURCES", past30d);
        Permission pMaquinaGest = ensurePermission("MAQUINA_GESTIONAR", "Gestionar máquinas", "RESOURCES", past30d);
        Permission pMaquinaTrasl = ensurePermission("MAQUINA_TRASLADAR", "Trasladar máquinas", "RESOURCES", past30d);
        Permission pDispGest = ensurePermission("DISPOSITIVO_GESTIONAR", "Gestionar dispositivos", "RESOURCES", past30d);
        Permission pDispAsign = ensurePermission("DISPOSITIVO_ASIGNAR_ESTACION", "Asignar dispositivos a estaciones", "RESOURCES", past30d);
        Permission pUsuarioVer = ensurePermission("USUARIO_VER", "Ver usuarios", "IDENTITY", past30d);
        Permission pUsuarioGest = ensurePermission("USUARIO_GESTIONAR", "Gestionar usuarios", "IDENTITY", past30d);
        Permission pScopeAdmin = ensurePermission("SCOPE_ADMINISTRAR", "Administrar scopes", "IDENTITY", past30d);

        // 11. Roles (Phase 2)
        Role roleAdmin = ensureRole(
            "ADMINISTRADOR",
            "Administrador del Sistema",
            "Acceso total administrativo",
            past30d,
            List.of(pPlantaVer, pPlantaGest, pEstacionGest, pMaquinaVer, pMaquinaGest, pMaquinaTrasl, pDispGest, pDispAsign, pUsuarioVer, pUsuarioGest, pScopeAdmin)
        );

        Role roleSupervisor = ensureRole(
            "SUPERVISOR",
            "Supervisor de Producción",
            "Supervisión de planta y traslados",
            past30d,
            List.of(pPlantaVer, pMaquinaVer, pMaquinaTrasl, pDispAsign, pUsuarioVer)
        );

        Role roleOperario = ensureRole(
            "OPERARIO",
            "Operario de Planta",
            "Consulta operacional",
            past30d,
            List.of(pPlantaVer, pMaquinaVer)
        );

        Role roleCalidad = ensureRole(
            "CALIDAD",
            "Inspector de Calidad",
            "Inspección y auditoría",
            past30d,
            List.of(pPlantaVer, pMaquinaVer)
        );

        // 12. Users & Scopes
        String encodedPassword = passwordEncoder.encode(demoSeedPassword);

        // admin.demo -> Role ADMINISTRADOR, Scope COMPANY
        User userAdmin = ensureUser(
            company,
            workerAdmin,
            "admin.demo",
            encodedPassword,
            UserStatus.ACTIVE,
            roleAdmin,
            past30d
        );
        ensureCompanyScope(userAdmin, company, past30d);

        // supervisor.planta2 -> Role SUPERVISOR, Scope PLANT PL-02
        User userSupPl2 = ensureUser(
            company,
            workerJorge,
            "supervisor.planta2",
            encodedPassword,
            UserStatus.ACTIVE,
            roleSupervisor,
            past30d
        );
        ensurePlantScope(userSupPl2, plant2, past30d);

        // supervisor.planta4 -> Role SUPERVISOR, Scope PLANT PL-04
        User userSupPl4 = ensureUser(
            company,
            workerLaura,
            "supervisor.planta4",
            encodedPassword,
            UserStatus.ACTIVE,
            roleSupervisor,
            past30d
        );
        ensurePlantScope(userSupPl4, plant4, past30d);

        // operario.carlos -> Role OPERARIO, Scope AREA ARE-MEC-01
        User userOperario = ensureUser(
            company,
            workerCarlos,
            "operario.carlos",
            encodedPassword,
            UserStatus.ACTIVE,
            roleOperario,
            past30d
        );
        ensureAreaScope(userOperario, areaMec, past30d);

        // inspector.calidad -> Role CALIDAD, Scope COMPANY
        User userCalidad = ensureUser(
            company,
            workerMario,
            "inspector.calidad",
            encodedPassword,
            UserStatus.ACTIVE,
            roleCalidad,
            past30d
        );
        ensureCompanyScope(userCalidad, company, past30d);

        // ==========================================
        // PHASE 3: PRODUCTION (WorkOrder -> HP -> Operation)
        // ==========================================

        // 13. Phase 3 Permissions (16 total)
        Permission pOtVer = ensurePermission("ORDEN_TRABAJO_VER", "Ver órdenes de trabajo", "PRODUCTION", past30d);
        Permission pOtCrear = ensurePermission("ORDEN_TRABAJO_CREAR", "Crear órdenes de trabajo", "PRODUCTION", past30d);
        Permission pOtEditar = ensurePermission("ORDEN_TRABAJO_EDITAR", "Editar órdenes de trabajo", "PRODUCTION", past30d);
        Permission pOtConfirmar = ensurePermission("ORDEN_TRABAJO_CONFIRMAR", "Confirmar órdenes de trabajo", "PRODUCTION", past30d);
        Permission pOtCancelar = ensurePermission("ORDEN_TRABAJO_CANCELAR", "Cancelar órdenes de trabajo", "PRODUCTION", past30d);

        Permission pHpVer = ensurePermission("HP_VER", "Ver HPs", "PRODUCTION", past30d);
        Permission pHpCrear = ensurePermission("HP_CREAR", "Crear HPs", "PRODUCTION", past30d);
        Permission pHpEditar = ensurePermission("HP_EDITAR", "Editar HPs", "PRODUCTION", past30d);
        Permission pHpPriorizar = ensurePermission("HP_PRIORIZAR", "Priorizar HPs", "PRODUCTION", past30d);
        Permission pHpCancelar = ensurePermission("HP_CANCELAR", "Cancelar HPs", "PRODUCTION", past30d);

        Permission pOpVer = ensurePermission("OPERACION_VER", "Ver operaciones", "PRODUCTION", past30d);
        Permission pOpCrear = ensurePermission("OPERACION_CREAR", "Crear operaciones", "PRODUCTION", past30d);
        Permission pOpEditar = ensurePermission("OPERACION_EDITAR", "Editar operaciones", "PRODUCTION", past30d);
        Permission pOpCancelar = ensurePermission("OPERACION_CANCELAR", "Cancelar operaciones", "PRODUCTION", past30d);

        Permission pCliVer = ensurePermission("CLIENTE_VER", "Ver clientes", "PRODUCTION", past30d);
        Permission pCliGest = ensurePermission("CLIENTE_GESTIONAR", "Gestionar clientes", "PRODUCTION", past30d);

        // 14. Phase 3 Role Permissions Reconciliation
        List<Permission> allPhase3Perms = List.of(
            pOtVer, pOtCrear, pOtEditar, pOtConfirmar, pOtCancelar,
            pHpVer, pHpCrear, pHpEditar, pHpPriorizar, pHpCancelar,
            pOpVer, pOpCrear, pOpEditar, pOpCancelar,
            pCliVer, pCliGest
        );
        reconcileRolePermissions(roleAdmin, allPhase3Perms);

        List<Permission> supervisorPhase3Perms = List.of(
            pOtVer, pOtCrear, pOtEditar, pOtConfirmar, pOtCancelar,
            pHpVer, pHpCrear, pHpEditar, pHpPriorizar, pHpCancelar,
            pOpVer, pOpCrear, pOpEditar, pOpCancelar,
            pCliVer
        );
        reconcileRolePermissions(roleSupervisor, supervisorPhase3Perms);

        List<Permission> readOnlyPhase3Perms = List.of(
            pOtVer, pHpVer, pOpVer
        );
        reconcileRolePermissions(roleOperario, readOnlyPhase3Perms);
        reconcileRolePermissions(roleCalidad, readOnlyPhase3Perms);

        // 15. Customers (Master Data)
        Customer customer1 = ensureCustomer(
            company,
            "CLI-001",
            "Cliente Industrial Demo S.A.C.",
            "20555123456",
            CustomerStatus.ACTIVE,
            past30d
        );

        Customer customer2 = ensureCustomer(
            company,
            "CLI-002",
            "Cliente Minero Demo S.A.",
            "20666789012",
            CustomerStatus.ACTIVE,
            past30d
        );

        // 16. WorkOrders, HPs, Operations (Plant 2)
        // Phase 8: Ensure default demo item for WorkOrders
        ensureItem(
            company,
            DEMO_ITEM_ID,
            "ITEM-DEMO-001",
            "Eje de Transmisión Principal Demo",
            "Ítem demo inicial para órdenes de trabajo",
            ItemType.FINISHED_GOOD,
            "UND",
            true,
            BigDecimal.ZERO,
            past30d
        );

        // OT-DEMO-001: CONFIRMED, EXTERNAL, CLI-001, 40 UND
        WorkOrder otDemo001 = ensureWorkOrder(
            company,
            plant2,
            customer1,
            "OT-DEMO-001",
            WorkOrderOrigin.EXTERNAL,
            "PO-IND-2026-001",
            "Fabricación de ejes de transmisión para reductor",
            BigDecimal.valueOf(40),
            "UND",
            past30d,
            LocalDate.of(2026, 10, 15),
            WorkOrderStatus.CONFIRMED,
            userAdmin,
            past30d
        );

        // OT-DEMO-001 -> HP-001 (25 UND, HIGH, PLANNED)
        Hp hp001 = ensureHp(
            otDemo001,
            "HP-001",
            1,
            BigDecimal.valueOf(25),
            "UND",
            HpPriority.HIGH,
            HpStatus.PLANNED,
            "Sub-lote de desbaste y acabado inicial",
            userAdmin,
            past30d
        );

        ensureOperation(
            hp001,
            10,
            "OP-10",
            "TORNEADO_CNC",
            "Torneado CNC previo y acabado",
            45,
            OperationStatus.READY,
            userAdmin,
            past30d,
            Set.of(capTorneado)
        );

        ensureOperation(
            hp001,
            20,
            "OP-20",
            "FRESADO_CNC",
            "Fresado de chaveteros y ranuras",
            30,
            OperationStatus.PENDING,
            userAdmin,
            past30d,
            Set.of(capFresado)
        );

        ensureOperation(
            hp001,
            30,
            "OP-30",
            "CONTROL_DIMENSIONAL",
            "Control dimensional y rugosidad",
            20,
            OperationStatus.PENDING,
            userAdmin,
            past30d,
            Set.of()
        );

        // OT-DEMO-001 -> HP-002 (15 UND, NORMAL, PLANNED)
        Hp hp002 = ensureHp(
            otDemo001,
            "HP-002",
            2,
            BigDecimal.valueOf(15),
            "UND",
            HpPriority.NORMAL,
            HpStatus.PLANNED,
            "Sub-lote de mecanizado complementario",
            userAdmin,
            past30d
        );

        ensureOperation(
            hp002,
            10,
            "OP-10",
            "TORNEADO_CNC",
            "Torneado CNC secundario",
            40,
            OperationStatus.READY,
            userAdmin,
            past30d,
            Set.of(capTorneado)
        );

        ensureOperation(
            hp002,
            20,
            "OP-20",
            "RECTIFICADO",
            "Rectificado cilíndrico de ajuste",
            25,
            OperationStatus.PENDING,
            userAdmin,
            past30d,
            Set.of()
        );

        // OT-DEMO-002: DRAFT, EXTERNAL, CLI-002, 20 UND
        WorkOrder otDemo002 = ensureWorkOrder(
            company,
            plant2,
            customer2,
            "OT-DEMO-002",
            WorkOrderOrigin.EXTERNAL,
            "PO-MIN-2026-088",
            "Fabricación de bridas de acople especial",
            BigDecimal.valueOf(20),
            "UND",
            past30d,
            LocalDate.of(2026, 11, 1),
            WorkOrderStatus.DRAFT,
            userSupPl2,
            past30d
        );

        // OT-DEMO-002 -> HP-003 (20 UND, CRITICAL, PLANNED)
        Hp hp003 = ensureHp(
            otDemo002,
            "HP-003",
            1,
            BigDecimal.valueOf(20),
            "UND",
            HpPriority.CRITICAL,
            HpStatus.PLANNED,
            "Lote completo de bridas de acero especial",
            userSupPl2,
            past30d
        );

        ensureOperation(
            hp003,
            10,
            "OP-10",
            "TORNEADO_CNC",
            "Desbaste de cara y torneado exterior",
            60,
            OperationStatus.PENDING,
            userSupPl2,
            past30d,
            Set.of(capTorneado)
        );

        ensureOperation(
            hp003,
            20,
            "OP-20",
            "RANURADO",
            "Ranurado y taladrado de patrones de agujeros",
            35,
            OperationStatus.PENDING,
            userSupPl2,
            past30d,
            Set.of(capFresado)
        );

        // OT-INT-001: DRAFT, INTERNAL, null customer, 50 UND
        WorkOrder otInt001 = ensureWorkOrder(
            company,
            plant2,
            null,
            "OT-INT-001",
            WorkOrderOrigin.INTERNAL,
            null,
            "Mecanizado interno de bujes estándar para stock",
            BigDecimal.valueOf(50),
            "UND",
            past30d,
            LocalDate.of(2026, 12, 1),
            WorkOrderStatus.DRAFT,
            userSupPl2,
            past30d
        );

        // OT-INT-001 -> HP-004 (30 UND, NORMAL, PLANNED)
        Hp hp004 = ensureHp(
            otInt001,
            "HP-004",
            1,
            BigDecimal.valueOf(30),
            "UND",
            HpPriority.NORMAL,
            HpStatus.PLANNED,
            "Lote parcial preliminar de bujes",
            userSupPl2,
            past30d
        );

        ensureOperation(
            hp004,
            10,
            "OP-10",
            "TORNEADO_CNC",
            "Torneado interno y externo de bujes",
            20,
            OperationStatus.PENDING,
            userSupPl2,
            past30d,
            Set.of(capTorneado)
        );

        // ==========================================
        // PHASE 4: PLANNING & OPERATION SCHEDULE
        // ==========================================

        // 17. Phase 4 Planning Permissions (5 total)
        Permission pProgVer = ensurePermission("PROGRAMACION_VER", "Ver programación", "PLANNING", past30d);
        Permission pProgCrear = ensurePermission("PROGRAMACION_CREAR", "Crear programación", "PLANNING", past30d);
        Permission pProgReprog = ensurePermission("PROGRAMACION_REPROGRAMAR", "Reprogramar operación", "PLANNING", past30d);
        Permission pProgCancel = ensurePermission("PROGRAMACION_CANCELAR", "Cancelar programación", "PLANNING", past30d);
        Permission pColaPrioriz = ensurePermission("COLA_PRIORIZAR", "Priorizar cola de estación", "PLANNING", past30d);

        List<Permission> allPlanningPerms = List.of(
            pProgVer, pProgCrear, pProgReprog, pProgCancel, pColaPrioriz
        );

        // 18. Deferred Production Roles (Phase 3 deferred -> Phase 4)
        List<Permission> jefeProdPerms = List.of(
            pPlantaVer, pMaquinaVer, pUsuarioVer,
            pOtVer, pOtCrear, pOtEditar, pOtConfirmar, pOtCancelar,
            pHpVer, pHpCrear, pHpEditar, pHpPriorizar, pHpCancelar,
            pOpVer, pOpCrear, pOpEditar, pOpCancelar,
            pCliVer,
            pProgVer, pProgCrear, pProgReprog, pProgCancel, pColaPrioriz
        );
        Role roleJefeProd = ensureRole(
            "JEFE_PRODUCCION",
            "Jefe de Producción",
            "Gestión integral de producción y planificación",
            past30d,
            jefeProdPerms
        );

        List<Permission> analistaProdPerms = List.of(
            pPlantaVer, pMaquinaVer,
            pOtVer, pHpVer, pOpVer, pCliVer,
            pProgVer
        );
        Role roleAnalistaProd = ensureRole(
            "ANALISTA_PRODUCCION",
            "Analista de Producción",
            "Análisis, seguimiento y control de producción y planificación",
            past30d,
            analistaProdPerms
        );

        // 19. Phase 4 Role Permissions Reconciliation (Additive)
        reconcileRolePermissions(roleAdmin, allPlanningPerms);
        reconcileRolePermissions(roleSupervisor, allPlanningPerms);
        reconcileRolePermissions(roleJefeProd, allPlanningPerms);
        reconcileRolePermissions(roleAnalistaProd, List.of(pProgVer));
        reconcileRolePermissions(roleOperario, List.of(pProgVer));
        reconcileRolePermissions(roleCalidad, List.of(pProgVer));

        // 20. Planning Baseline Scenario:
        // Schedule OP-10 of HP-001 (OT-DEMO-001) in EST-CNC-014 (compatible with TORNEADO_CNC in Plant 2)
        // Shift: TURNO-1 of Company
        // Queue Position: 1
        // HP-002 OP-10 remains READY for backlog demo
        Operation hp001Op10 = operationRepository.findByHpIdAndSequenceNo(hp001.getId(), 10).orElseThrow();
        Shift shiftTurno1 = shiftRepository.findByCompanyIdAndCode(company.getId(), "TURNO-1").orElseThrow();
        LocalDate demoScheduledDate = LocalDate.now(clock).plusDays(1);

        ensureOperationSchedule(
            stableUuid("schedule:OT-DEMO-001:HP-001:OP-10"),
            hp001Op10,
            wsCnc014,
            shiftTurno1,
            demoScheduledDate,
            1,
            userSupPl2,
            now
        );

        // 21. Phase 5 Execution Permissions (3 total)
        Permission pEjecVer = ensurePermission("EJECUCION_VER", "Ver ejecución de operaciones", "EXECUTION", past30d);
        Permission pEjecIniciar = ensurePermission("EJECUCION_INICIAR", "Iniciar ejecución de operación", "EXECUTION", past30d);
        Permission pEjecFinalizar = ensurePermission("EJECUCION_FINALIZAR", "Finalizar ejecución de operación", "EXECUTION", past30d);

        List<Permission> allExecutionPerms = List.of(pEjecVer, pEjecIniciar, pEjecFinalizar);

        // 22. Phase 5 Role Permissions Reconciliation (Additive)
        reconcileRolePermissions(roleAdmin, allExecutionPerms);
        reconcileRolePermissions(roleOperario, allExecutionPerms);
        reconcileRolePermissions(roleSupervisor, List.of(pEjecVer));
        reconcileRolePermissions(roleJefeProd, List.of(pEjecVer));
        reconcileRolePermissions(roleCalidad, List.of(pEjecVer));
        reconcileRolePermissions(roleAnalistaProd, List.of(pEjecVer));

        // ==========================================
        // PHASE 6: DOWNTIME / PARADAS
        // ==========================================

        // 23. Phase 6 Downtime Permissions (3 total)
        Permission pParadaVer = ensurePermission("PARADA_VER", "Ver paradas de operaciones", "DOWNTIME", past30d);
        Permission pParadaIniciar = ensurePermission("PARADA_INICIAR", "Iniciar parada de operación", "DOWNTIME", past30d);
        Permission pParadaFinalizar = ensurePermission("PARADA_FINALIZAR", "Finalizar parada de operación", "DOWNTIME", past30d);

        // 24. Phase 6 Role Permissions Reconciliation (Additive)
        // OPERARIO: Full physical ownership on active workstation
        reconcileRolePermissions(roleOperario, List.of(pParadaVer, pParadaIniciar, pParadaFinalizar));

        // Read-only / Audit roles: PARADA_VER only (No admin physical mutation bypass)
        reconcileRolePermissions(roleAdmin, List.of(pParadaVer));
        reconcileRolePermissions(roleSupervisor, List.of(pParadaVer));
        reconcileRolePermissions(roleJefeProd, List.of(pParadaVer));
        reconcileRolePermissions(roleAnalistaProd, List.of(pParadaVer));
        reconcileRolePermissions(roleCalidad, List.of(pParadaVer));

        // Optional non-production roles (if present in environment):
        roleRepository.findByCodeWithPermissions("MANTENIMIENTO")
            .ifPresent(roleMantenimiento -> reconcileRolePermissions(roleMantenimiento, List.of(pParadaVer)));

        // ==========================================
        // PHASE 7: QUALITY / CALIDAD Y ENSAYOS
        // ==========================================

        // 25. Phase 7 Quality Permissions (5 total)
        Permission pCalidadVer = ensurePermission("CALIDAD_VER", "Ver inspecciones y calidad", "QUALITY", past30d);
        Permission pCalidadInsp = ensurePermission("CALIDAD_INSPECCIONAR", "Iniciar y completar inspecciones de calidad", "QUALITY", past30d);
        Permission pCalidadLib = ensurePermission("CALIDAD_LIBERAR", "Emitir releases de calidad", "QUALITY", past30d);
        Permission pNcCrear = ensurePermission("NC_CREAR", "Registrar no conformidades", "QUALITY", past30d);
        Permission pNcDisponer = ensurePermission("NC_DISPONER", "Disponer no conformidades", "QUALITY", past30d);

        List<Permission> allQualityPerms = List.of(
            pCalidadVer, pCalidadInsp, pCalidadLib, pNcCrear, pNcDisponer
        );

        // 26. Phase 7 Role Permissions Reconciliation (Additive)
        // CALIDAD: Full inspection, release, and non-conformity lifecycle
        reconcileRolePermissions(roleCalidad, allQualityPerms);

        // Read-only / Audit roles: CALIDAD_VER only (No implicit mutation bypass for ADMINISTRADOR)
        reconcileRolePermissions(roleAdmin, List.of(pCalidadVer));
        reconcileRolePermissions(roleSupervisor, List.of(pCalidadVer));
        reconcileRolePermissions(roleJefeProd, List.of(pCalidadVer));
        reconcileRolePermissions(roleAnalistaProd, List.of(pCalidadVer));

        // Optional non-production roles (if present in environment):
        roleRepository.findByCodeWithPermissions("SIG")
            .ifPresent(roleSig -> reconcileRolePermissions(roleSig, List.of(pCalidadVer)));

        // ==========================================
        // PHASE 8: WAREHOUSE / ALMACÉN E INVENTARIO
        // ==========================================

        // 27. Phase 8 Warehouse Permissions (7 total)
        Permission pAlmacenVer = ensurePermission("ALMACEN_VER", "Ver inventarios y almacenes", "WAREHOUSE", past30d);
        Permission pAlmacenRecibir = ensurePermission("ALMACEN_RECIBIR", "Recibir materiales y producción en almacén", "WAREHOUSE", past30d);
        Permission pAlmacenDespachar = ensurePermission("ALMACEN_DESPACHAR", "Despachar y consumir materiales de almacén", "WAREHOUSE", past30d);
        Permission pAlmacenTransferir = ensurePermission("ALMACEN_TRANSFERIR", "Transferir stock entre ubicaciones de almacén", "WAREHOUSE", past30d);
        Permission pAlmacenAjustar = ensurePermission("ALMACEN_AJUSTAR", "Ajustar stock en almacén", "WAREHOUSE", past30d);
        Permission pItemGestionar = ensurePermission("ITEM_GESTIONAR", "Gestionar catálogo de ítems y materiales", "WAREHOUSE", past30d);
        Permission pAlmacenGestionar = ensurePermission("ALMACEN_GESTIONAR", "Gestionar almacenes y ubicaciones de almacenamiento", "WAREHOUSE", past30d);

        List<Permission> allWarehousePerms = List.of(
            pAlmacenVer, pAlmacenRecibir, pAlmacenDespachar, pAlmacenTransferir, pAlmacenAjustar,
            pItemGestionar, pAlmacenGestionar
        );

        // 28. Phase 8 Role Permissions Reconciliation (Additive)
        Role roleAlmacen = ensureRole(
            "ALMACEN",
            "Encargado de Almacén",
            "Gestión de inventarios, almacenes y movimientos",
            past30d,
            allWarehousePerms
        );
        reconcileRolePermissions(roleAlmacen, allWarehousePerms);
        reconcileRolePermissions(roleAlmacen, List.of(pCalidadVer));

        // ADMINISTRADOR receives master data and read permissions, NO operational mutations
        reconcileRolePermissions(roleAdmin, List.of(pAlmacenVer, pItemGestionar, pAlmacenGestionar));

        // Read-only roles: ALMACEN_VER only
        reconcileRolePermissions(roleSupervisor, List.of(pAlmacenVer));
        reconcileRolePermissions(roleJefeProd, List.of(pAlmacenVer));
        reconcileRolePermissions(roleAnalistaProd, List.of(pAlmacenVer));
        reconcileRolePermissions(roleCalidad, List.of(pAlmacenVer));
        roleRepository.findByCodeWithPermissions("SIG")
            .ifPresent(roleSig -> reconcileRolePermissions(roleSig, List.of(pAlmacenVer)));

        // Ensure demo user for ALMACEN
        Worker workerAlmacen = ensureWorker(company, "W-ALM-001", "Pedro", "Almacenero", "99887766", true, past30d);
        User userAlmacen = ensureUser(
            company,
            workerAlmacen,
            "almacen.demo",
            encodedPassword,
            UserStatus.ACTIVE,
            roleAlmacen,
            past30d
        );
        ensureCompanyScope(userAlmacen, company, past30d);

        // ==========================================
        // PHASE 9: SIG / SISTEMAS INTEGRADOS DE GESTIÓN
        // ==========================================

        // 29. Phase 9 SIG Permissions (7 total)
        Permission pSigVer = ensurePermission("SIG_VER", "Ver eventos, IPERC, EPPs y residuos", "SIG", past30d);
        Permission pSigEventoReg = ensurePermission("SIG_EVENTO_REGISTRAR", "Registrar eventos y accidentes SIG", "SIG", past30d);
        Permission pSigEventoGest = ensurePermission("SIG_EVENTO_GESTIONAR", "Investigar eventos y formular acciones correctivas", "SIG", past30d);
        Permission pSigCerrar = ensurePermission("SIG_CERRAR", "Cerrar eventos, verificar acciones y activar matrices IPERC", "SIG", past30d);
        Permission pSigIpercGest = ensurePermission("SIG_IPERC_GESTIONAR", "Crear y actualizar matrices y evaluaciones IPERC", "SIG", past30d);
        Permission pSigEppGest = ensurePermission("SIG_EPP_GESTIONAR", "Gestionar catálogo, entrega y reemplazo de EPP", "SIG", past30d);
        Permission pSigResiduoGest = ensurePermission("SIG_RESIDUO_GESTIONAR", "Gestionar tipos y registro de residuos", "SIG", past30d);

        List<Permission> allSigPerms = List.of(
            pSigVer, pSigEventoReg, pSigEventoGest, pSigCerrar, pSigIpercGest, pSigEppGest, pSigResiduoGest
        );

        // 30. Phase 9 Canonical Role SIG
        Role roleSig = ensureRole(
            "SIG",
            "Oficial de Seguridad Integral y Medio Ambiente (SIG)",
            "Gestión de seguridad, salud ocupacional, IPERC, EPPs y residuos",
            past30d,
            allSigPerms
        );
        reconcileRolePermissions(roleSig, allSigPerms);
        reconcileRolePermissions(roleSig, List.of(pCalidadVer, pAlmacenVer));

        // 31. Phase 9 Role Permissions Reconciliation (Authoritative Frozen Matrix ADR-012 §2.F)
        reconcileRolePermissions(roleAdmin, List.of(pSigVer, pSigEventoReg));
        revokeRolePermissions(roleAdmin, List.of(pSigEventoGest, pSigCerrar, pSigIpercGest, pSigEppGest, pSigResiduoGest));

        reconcileRolePermissions(roleSupervisor, List.of(pSigVer, pSigEventoReg, pSigEventoGest, pSigEppGest, pSigResiduoGest));
        revokeRolePermissions(roleSupervisor, List.of(pSigCerrar, pSigIpercGest));

        reconcileRolePermissions(roleOperario, List.of(pSigVer, pSigEventoReg));
        revokeRolePermissions(roleOperario, List.of(pSigEventoGest, pSigCerrar, pSigIpercGest, pSigEppGest, pSigResiduoGest));

        reconcileRolePermissions(roleCalidad, List.of(pSigVer, pSigEventoReg));
        revokeRolePermissions(roleCalidad, List.of(pSigEventoGest, pSigCerrar, pSigIpercGest, pSigEppGest, pSigResiduoGest));

        roleRepository.findByCodeWithPermissions("MANTENIMIENTO").ifPresent(roleMantenimiento -> {
            reconcileRolePermissions(roleMantenimiento, List.of(pSigVer, pSigEventoReg));
            revokeRolePermissions(roleMantenimiento, List.of(pSigEventoGest, pSigCerrar, pSigIpercGest, pSigEppGest, pSigResiduoGest));
        });

        reconcileRolePermissions(roleAlmacen, List.of(pSigVer));
        revokeRolePermissions(roleAlmacen, List.of(pSigEventoReg, pSigEventoGest, pSigCerrar, pSigIpercGest, pSigEppGest, pSigResiduoGest));

        reconcileRolePermissions(roleJefeProd, List.of(pSigVer, pSigEventoReg, pSigEventoGest));
        revokeRolePermissions(roleJefeProd, List.of(pSigCerrar, pSigIpercGest, pSigEppGest, pSigResiduoGest));

        reconcileRolePermissions(roleAnalistaProd, List.of(pSigVer));
        revokeRolePermissions(roleAnalistaProd, List.of(pSigEventoReg, pSigEventoGest, pSigCerrar, pSigIpercGest, pSigEppGest, pSigResiduoGest));

        // Ensure demo user for SIG
        Worker workerSig = ensureWorker(company, "W-SIG-001", "Sara", "Seguridad", "99775533", true, past30d);
        User userSig = ensureUser(
            company,
            workerSig,
            "sig.demo",
            encodedPassword,
            UserStatus.ACTIVE,
            roleSig,
            past30d
        );
        ensureCompanyScope(userSig, company, past30d);

        // ==========================================
        // PHASE 10: MANTENIMIENTO INDUSTRIAL (ADR-013)
        // ==========================================
        Permission pMntVer = ensurePermission("MANTENIMIENTO_VER", "Consultar fallas, intervenciones e historial técnico", "MANTENIMIENTO", past30d);
        Permission pMntReportar = ensurePermission("MANTENIMIENTO_REPORTAR", "Registrar reportes de falla correctiva", "MANTENIMIENTO", past30d);
        Permission pMntAsignar = ensurePermission("MANTENIMIENTO_ASIGNAR", "Asignar reportes de falla a técnicos", "MANTENIMIENTO", past30d);
        Permission pMntIntervenir = ensurePermission("MANTENIMIENTO_INTERVENIR", "Ejecutar y documentar intervenciones técnicas", "MANTENIMIENTO", past30d);
        Permission pMntCerrar = ensurePermission("MANTENIMIENTO_CERRAR", "Cerrar o cancelar reportes de falla", "MANTENIMIENTO", past30d);
        Permission pMntLiberar = ensurePermission("MANTENIMIENTO_LIBERAR", "Autorizar liberación formal de máquinas", "MANTENIMIENTO", past30d);

        reconcileRolePermissions(roleOperario, List.of(pMntVer, pMntReportar));
        revokeRolePermissions(roleOperario, List.of(pMntAsignar, pMntIntervenir, pMntCerrar, pMntLiberar));

        reconcileRolePermissions(roleSupervisor, List.of(pMntVer, pMntReportar));
        revokeRolePermissions(roleSupervisor, List.of(pMntAsignar, pMntIntervenir, pMntCerrar, pMntLiberar));

        reconcileRolePermissions(roleJefeProd, List.of(pMntVer, pMntReportar));
        revokeRolePermissions(roleJefeProd, List.of(pMntAsignar, pMntIntervenir, pMntCerrar, pMntLiberar));

        reconcileRolePermissions(roleCalidad, List.of(pMntVer, pMntReportar, pMntIntervenir));
        revokeRolePermissions(roleCalidad, List.of(pMntAsignar, pMntCerrar, pMntLiberar));

        reconcileRolePermissions(roleAlmacen, List.of(pMntVer));
        revokeRolePermissions(roleAlmacen, List.of(pMntReportar, pMntAsignar, pMntIntervenir, pMntCerrar, pMntLiberar));

        reconcileRolePermissions(roleSig, List.of(pMntVer, pMntReportar));
        revokeRolePermissions(roleSig, List.of(pMntAsignar, pMntIntervenir, pMntCerrar, pMntLiberar));

        reconcileRolePermissions(roleAnalistaProd, List.of(pMntVer));
        revokeRolePermissions(roleAnalistaProd, List.of(pMntReportar, pMntAsignar, pMntIntervenir, pMntCerrar, pMntLiberar));

        // MNT-INV-005 & DB-MNT-001: ADMINISTRADOR has no release/intervention bypass by default
        reconcileRolePermissions(roleAdmin, List.of(pMntVer, pMntReportar));
        revokeRolePermissions(roleAdmin, List.of(pMntAsignar, pMntIntervenir, pMntCerrar, pMntLiberar));

        // MCPD-MNT-001: Canonical MANTENIMIENTO role = technician profile (no ASIGNAR, no LIBERAR)
        roleRepository.findByCodeWithPermissions("MANTENIMIENTO").ifPresent(roleMantenimiento -> {
            reconcileRolePermissions(roleMantenimiento, List.of(pMntVer, pMntReportar, pMntIntervenir, pMntCerrar));
            revokeRolePermissions(roleMantenimiento, List.of(pMntAsignar, pMntLiberar));
        });

        // Elevated profile for Maintenance Lead (marcos.mantenimiento)
        Role roleMntResponsable = ensureRole(
            "MANTENIMIENTO_RESPONSABLE",
            "Responsable de Mantenimiento",
            "Asignación de fallas y liberación formal de máquinas",
            past30d,
            List.of(pMntVer, pMntReportar, pMntAsignar, pMntIntervenir, pMntCerrar, pMntLiberar)
        );
        reconcileRolePermissions(roleMntResponsable, List.of(
            pMntVer, pMntReportar, pMntAsignar, pMntIntervenir, pMntCerrar, pMntLiberar
        ));

        Worker workerMarcos = ensureWorker(company, "W-MNT-001", "Marcos", "Mantenimiento", "99881122", true, past30d);
        User userMarcos = ensureUser(
            company,
            workerMarcos,
            "marcos.mantenimiento",
            encodedPassword,
            UserStatus.ACTIVE,
            roleMntResponsable,
            past30d
        );
        ensureCompanyScope(userMarcos, company, past30d);

        // ==========================================
        // Phase 11: Audit Permission Reconciliation
        // ==========================================
        Permission pAuditoriaVer = ensurePermission("AUDITORIA_VER", "Ver Auditoría", "AUDIT", past30d);
        reconcileRolePermissions(roleAdmin, List.of(pAuditoriaVer));

        log.info("DemoDataSeeder: Successfully verified and reconciled demo Phase 2-11 domain!");
    }

    private Company ensureCompany(String code, String name, String taxId, boolean active, Instant createdAt) {
        return companyRepository.findByCode(code)
            .orElseGet(() -> companyRepository.save(new Company(
                stableUuid("company:" + code),
                code,
                name,
                taxId,
                active,
                createdAt,
                createdAt
            )));
    }

    private Plant ensurePlant(Company company, String code, String name, String desc, String address, PlantStatus status, Instant createdAt) {
        return plantRepository.findByCompanyIdAndCode(company.getId(), code)
            .orElseGet(() -> plantRepository.save(new Plant(
                stableUuid("plant:" + code),
                company,
                code,
                name,
                desc,
                address,
                status,
                createdAt,
                createdAt
            )));
    }

    private Area ensureArea(Plant plant, String code, String name, AreaType areaType, AreaStatus status, Instant createdAt) {
        return areaRepository.findByPlantIdAndCode(plant.getId(), code)
            .orElseGet(() -> areaRepository.save(new Area(
                stableUuid("area:" + code),
                plant,
                code,
                name,
                areaType,
                status,
                createdAt,
                createdAt
            )));
    }

    private Workstation ensureWorkstation(Area area, String code, String name, WorkstationType type, WorkstationStatus status, Instant createdAt) {
        return workstationRepository.findByAreaIdAndCode(area.getId(), code)
            .orElseGet(() -> workstationRepository.save(new Workstation(
                stableUuid("ws:" + code),
                area,
                code,
                name,
                type,
                status,
                createdAt,
                createdAt
            )));
    }

    private Shift ensureShift(Company company, String code, String name, LocalTime start, LocalTime end, boolean active, Instant createdAt) {
        return shiftRepository.findByCompanyIdAndCode(company.getId(), code)
            .orElseGet(() -> shiftRepository.save(new Shift(
                stableUuid("shift:" + code),
                company,
                code,
                name,
                start,
                end,
                active,
                createdAt
            )));
    }

    private Capability ensureCapability(String code, String name, String desc, Instant createdAt) {
        return capabilityRepository.findByCode(code)
            .orElseGet(() -> capabilityRepository.save(new Capability(
                stableUuid("cap:" + code),
                code,
                name,
                desc,
                createdAt
            )));
    }

    private Machine ensureMachine(Company company, String code, String name, String machineType,
                                  String manufacturer, String model, String serialNumber,
                                  OperationalStatus operationalStatus, boolean active,
                                  Instant createdAt, Set<Capability> capabilities) {
        Machine machine = machineRepository.findByCompanyIdAndCode(company.getId(), code)
            .orElseGet(() -> {
                Machine m = new Machine(
                    stableUuid("machine:" + code),
                    company,
                    code,
                    name,
                    machineType,
                    manufacturer,
                    model,
                    serialNumber,
                    operationalStatus,
                    active,
                    createdAt,
                    createdAt
                );
                if (capabilities != null) {
                    capabilities.forEach(m::addCapability);
                }
                return machineRepository.save(m);
            });

        if (capabilities != null && !capabilities.isEmpty()) {
            boolean modified = false;
            for (Capability cap : capabilities) {
                if (!machine.getCapabilities().contains(cap)) {
                    machine.addCapability(cap);
                    modified = true;
                }
            }
            if (modified) {
                machine = machineRepository.save(machine);
            }
        }
        return machine;
    }

    private MachineAssignment ensureMachineAssignment(Machine machine, Workstation workstation, Instant validFrom, String notes, String assignedBy, Instant createdAt) {
        return machineAssignmentRepository.findByMachineIdAndValidToIsNull(machine.getId())
            .orElseGet(() -> machineAssignmentRepository.save(new MachineAssignment(
                stableUuid("ma:" + machine.getCode() + ":" + workstation.getCode()),
                machine,
                workstation,
                validFrom,
                null,
                notes,
                assignedBy,
                createdAt
            )));
    }

    private Device ensureDevice(Company company, String code, String name, DeviceType deviceType, DeviceStatus status, Instant createdAt) {
        return deviceRepository.findByCompanyIdAndCode(company.getId(), code)
            .orElseGet(() -> deviceRepository.save(new Device(
                stableUuid("device:" + code),
                company,
                code,
                name,
                deviceType,
                status,
                null,
                null,
                createdAt,
                createdAt
            )));
    }

    private DeviceAssignment ensureDeviceAssignment(Device device, Workstation workstation, Instant validFrom, String notes, String assignedBy, Instant createdAt) {
        return deviceAssignmentRepository.findByDeviceIdAndValidToIsNull(device.getId())
            .orElseGet(() -> deviceAssignmentRepository.save(new DeviceAssignment(
                stableUuid("da:" + device.getCode() + ":" + workstation.getCode()),
                device,
                workstation,
                validFrom,
                null,
                notes,
                assignedBy,
                createdAt
            )));
    }

    private Worker ensureWorker(Company company, String code, String firstName, String lastName, String documentNumber, boolean active, Instant createdAt) {
        return workerRepository.findByCompanyIdAndEmployeeCode(company.getId(), code)
            .orElseGet(() -> workerRepository.save(new Worker(
                stableUuid("worker:" + code),
                company,
                code,
                firstName,
                lastName,
                documentNumber,
                active,
                createdAt,
                createdAt
            )));
    }

    private Permission ensurePermission(String code, String name, String module, Instant createdAt) {
        return permissionRepository.findByCode(code)
            .orElseGet(() -> permissionRepository.save(new Permission(
                stableUuid("perm:" + code),
                code,
                name,
                name,
                module,
                createdAt
            )));
    }

    private Role ensureRole(String code, String name, String description, Instant createdAt, Collection<Permission> permissions) {
        Role role = roleRepository.findByCodeWithPermissions(code)
            .orElseGet(() -> roleRepository.save(new Role(
                stableUuid("role:" + code),
                code,
                name,
                description,
                createdAt
            )));
        return reconcileRolePermissions(role, permissions);
    }

    private Role reconcileRolePermissions(Role role, Collection<Permission> permissions) {
        if (permissions != null && !permissions.isEmpty()) {
            boolean modified = false;
            for (Permission perm : permissions) {
                if (!role.getPermissions().contains(perm)) {
                    role.addPermission(perm);
                    modified = true;
                }
            }
            if (modified) {
                return roleRepository.save(role);
            }
        }
        return role;
    }

    private Role revokeRolePermissions(Role role, Collection<Permission> permissions) {
        if (permissions != null && !permissions.isEmpty() && role.getPermissions() != null) {
            boolean modified = false;
            for (Permission perm : permissions) {
                if (role.getPermissions().contains(perm)) {
                    role.removePermission(perm);
                    modified = true;
                }
            }
            if (modified) {
                return roleRepository.save(role);
            }
        }
        return role;
    }

    private User ensureUser(Company company, Worker worker, String username, String encodedPassword, UserStatus status, Role role, Instant createdAt) {
        User user = userRepository.findByUsername(username)
            .orElseGet(() -> {
                User u = new User(
                    stableUuid("user:" + username),
                    company,
                    worker,
                    username,
                    encodedPassword,
                    status,
                    createdAt,
                    createdAt
                );
                if (role != null) {
                    u.addRole(role);
                }
                return userRepository.save(u);
            });

        if (role != null && !user.getRoles().contains(role)) {
            user.addRole(role);
            user = userRepository.save(user);
        }
        return user;
    }

    private void ensureCompanyScope(User user, Company company, Instant createdAt) {
        List<UserScope> scopes = userScopeRepository.findByUserId(user.getId());
        boolean exists = scopes.stream().anyMatch(s -> s.getScopeType() == ScopeType.COMPANY && s.getCompany() != null && s.getCompany().getId().equals(company.getId()));
        if (!exists) {
            userScopeRepository.save(new UserScope(
                stableUuid("scope:" + user.getUsername() + ":COMPANY:" + company.getCode()),
                user,
                ScopeType.COMPANY,
                company,
                null,
                null,
                createdAt
            ));
        }
    }

    private void ensurePlantScope(User user, Plant plant, Instant createdAt) {
        List<UserScope> scopes = userScopeRepository.findByUserId(user.getId());
        boolean exists = scopes.stream().anyMatch(s -> s.getScopeType() == ScopeType.PLANT && s.getPlant() != null && s.getPlant().getId().equals(plant.getId()));
        if (!exists) {
            userScopeRepository.save(new UserScope(
                stableUuid("scope:" + user.getUsername() + ":PLANT:" + plant.getCode()),
                user,
                ScopeType.PLANT,
                null,
                plant,
                null,
                createdAt
            ));
        }
    }

    private void ensureAreaScope(User user, Area area, Instant createdAt) {
        List<UserScope> scopes = userScopeRepository.findByUserId(user.getId());
        boolean exists = scopes.stream().anyMatch(s -> s.getScopeType() == ScopeType.AREA && s.getArea() != null && s.getArea().getId().equals(area.getId()));
        if (!exists) {
            userScopeRepository.save(new UserScope(
                stableUuid("scope:" + user.getUsername() + ":AREA:" + area.getCode()),
                user,
                ScopeType.AREA,
                null,
                null,
                area,
                createdAt
            ));
        }
    }

    private Customer ensureCustomer(Company company, String code, String name, String taxId, CustomerStatus status, Instant createdAt) {
        return customerRepository.findByCompanyIdAndCode(company.getId(), code)
            .orElseGet(() -> customerRepository.save(new Customer(
                stableUuid("customer:" + code),
                company,
                code,
                name,
                taxId,
                status,
                createdAt,
                createdAt
            )));
    }

    private Item ensureItem(Company company, UUID id, String code, String name, String description,
                            ItemType itemType, String unitOfMeasure, boolean lotTracked,
                            BigDecimal minStock, Instant createdAt) {
        return itemRepository.findById(id)
            .orElseGet(() -> itemRepository.findByCompanyIdAndCode(company.getId(), code)
                .orElseGet(() -> itemRepository.save(new Item(
                    id,
                    company.getId(),
                    code,
                    name,
                    description,
                    itemType,
                    unitOfMeasure,
                    lotTracked,
                    minStock,
                    true,
                    createdAt,
                    createdAt
                ))));
    }

    private WorkOrder ensureWorkOrder(Company company, Plant plant, Customer customer, String code,
                                      WorkOrderOrigin origin, String customerReference, String description,
                                      BigDecimal requestedQty, String unitOfMeasure, Instant receivedAt,
                                      LocalDate requiredDate, WorkOrderStatus status, User createdBy,
                                      Instant createdAt) {
        return workOrderRepository.findByCompanyIdAndCode(company.getId(), code)
            .orElseGet(() -> workOrderRepository.save(new WorkOrder(
                stableUuid("wo:" + code),
                company,
                plant,
                customer,
                code,
                DEMO_ITEM_ID,
                origin,
                customerReference,
                description,
                requestedQty,
                unitOfMeasure,
                receivedAt,
                requiredDate,
                status,
                createdBy,
                createdAt,
                createdAt
            )));
    }

    private Hp ensureHp(WorkOrder workOrder, String code, Integer sequenceInOrder,
                        BigDecimal plannedQty, String unitOfMeasure, HpPriority priority,
                        HpStatus status, String description, User createdBy,
                        Instant createdAt) {
        return hpRepository.findByWorkOrderIdAndCode(workOrder.getId(), code)
            .orElseGet(() -> hpRepository.save(new Hp(
                stableUuid("hp:" + code),
                workOrder,
                code,
                sequenceInOrder,
                plannedQty,
                unitOfMeasure,
                priority,
                status,
                description,
                createdBy,
                createdAt,
                createdAt
            )));
    }

    private Operation ensureOperation(Hp hp, Integer sequenceNo, String code, String operationType,
                                      String description, Integer estimatedDurationMinutes, OperationStatus status,
                                      User createdBy, Instant createdAt, Set<Capability> capabilities) {
        Operation op = operationRepository.findByHpIdAndCode(hp.getId(), code)
            .orElseGet(() -> {
                Operation newOp = new Operation(
                    stableUuid("op:" + hp.getCode() + ":" + sequenceNo),
                    hp,
                    sequenceNo,
                    code,
                    operationType,
                    description,
                    estimatedDurationMinutes,
                    status,
                    createdBy,
                    createdAt,
                    createdAt
                );
                if (capabilities != null) {
                    capabilities.forEach(newOp::addRequiredCapability);
                }
                return operationRepository.save(newOp);
            });

        if (capabilities != null && !capabilities.isEmpty()) {
            boolean modified = false;
            for (Capability cap : capabilities) {
                if (!op.getRequiredCapabilities().contains(cap)) {
                    op.addRequiredCapability(cap);
                    modified = true;
                }
            }
            if (modified) {
                op = operationRepository.save(op);
            }
        }
        return op;
    }

    private OperationSchedule ensureOperationSchedule(UUID scheduleId, Operation operation,
                                                      Workstation workstation, Shift shift,
                                                      LocalDate scheduledDate, int queuePosition,
                                                      User scheduledBy, Instant createdAt) {
        Optional<OperationSchedule> existingById = operationScheduleRepository.findById(scheduleId);
        if (existingById.isPresent()) {
            return existingById.get();
        }

        Optional<OperationSchedule> existingActive = operationScheduleRepository.findActiveByOperationId(operation.getId());
        if (existingActive.isPresent()) {
            return existingActive.get();
        }

        if (operation.getStatus() != OperationStatus.READY && operation.getStatus() != OperationStatus.SCHEDULED) {
            return null;
        }

        int targetPosition = queuePosition;
        int maxPos = operationScheduleRepository.findMaxQueuePosition(workstation.getId(), scheduledDate, shift.getId());
        if (targetPosition <= maxPos) {
            targetPosition = maxPos + 1;
        }

        OperationSchedule schedule = new OperationSchedule(
            scheduleId,
            operation,
            workstation,
            shift,
            null,
            scheduledDate,
            targetPosition,
            scheduledBy,
            createdAt,
            createdAt,
            createdAt
        );
        schedule = operationScheduleRepository.save(schedule);

        if (operation.getStatus() == OperationStatus.READY) {
            operation.setStatus(OperationStatus.SCHEDULED);
            operation.setUpdatedAt(createdAt);
            operationRepository.save(operation);
        }

        return schedule;
    }

    private UUID stableUuid(String seed) {
        return UUID.nameUUIDFromBytes(seed.getBytes(StandardCharsets.UTF_8));
    }
}
