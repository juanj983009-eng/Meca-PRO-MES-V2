package com.mecapro.mes.domain;

import com.mecapro.mes.identity.domain.*;
import com.mecapro.mes.identity.infrastructure.*;
import com.mecapro.mes.infrastructure.PostgresContainerBase;
import com.mecapro.mes.organization.domain.*;
import com.mecapro.mes.organization.infrastructure.*;
import com.mecapro.mes.resources.domain.*;
import com.mecapro.mes.resources.infrastructure.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Transactional
@DisplayName("Task 3 - Domain Repositories and Services Integration Test")
class DomainRepositoriesIT extends PostgresContainerBase {

    @Autowired private CompanyRepository companyRepository;
    @Autowired private PlantRepository plantRepository;
    @Autowired private AreaRepository areaRepository;
    @Autowired private WorkstationRepository workstationRepository;
    @Autowired private ShiftRepository shiftRepository;
    @Autowired private CapabilityRepository capabilityRepository;
    @Autowired private MachineRepository machineRepository;
    @Autowired private MachineAssignmentRepository machineAssignmentRepository;
    @Autowired private DeviceRepository deviceRepository;
    @Autowired private DeviceAssignmentRepository deviceAssignmentRepository;
    @Autowired private WorkerRepository workerRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private RoleRepository roleRepository;
    @Autowired private PermissionRepository permissionRepository;
    @Autowired private UserScopeRepository userScopeRepository;
    @Autowired private MachineAssignmentDomainService machineAssignmentDomainService;
    @Autowired private DeviceAssignmentDomainService deviceAssignmentDomainService;

    private Company company;
    private Plant plant1;
    private Plant plant2;
    private Area area1;
    private Workstation ws1;
    private Workstation ws2;

    @BeforeEach
    void setUp() {
        Instant now = Instant.now();
        String suffix = UUID.randomUUID().toString().substring(0, 8);

        company = companyRepository.save(new Company(
                UUID.randomUUID(), "CMP-" + suffix, "Company " + suffix, "TAX-" + suffix, true, now, now
        ));

        plant1 = plantRepository.save(new Plant(
                UUID.randomUUID(), company, "PL1-" + suffix, "Planta Norte", "Desc", "Loc 1",
                PlantStatus.ACTIVA, now, now
        ));
        plant2 = plantRepository.save(new Plant(
                UUID.randomUUID(), company, "PL2-" + suffix, "Planta Sur", "Desc", "Loc 2",
                PlantStatus.ACTIVA, now, now
        ));

        area1 = areaRepository.save(new Area(
                UUID.randomUUID(), plant1, "AR1-" + suffix, "Area Mecanizado",
                AreaType.MECANIZADO, AreaStatus.ACTIVA, now, now
        ));

        ws1 = workstationRepository.save(new Workstation(
                UUID.randomUUID(), area1, "WS1-" + suffix, "Estacion 1",
                WorkstationType.MAQUINA_CNC, WorkstationStatus.ACTIVA, now, now
        ));
        ws2 = workstationRepository.save(new Workstation(
                UUID.randomUUID(), area1, "WS2-" + suffix, "Estacion 2",
                WorkstationType.MAQUINA_CNC, WorkstationStatus.ACTIVA, now, now
        ));
    }

    @Test
    @DisplayName("Should persist and query Shift")
    void testShiftPersistence() {
        Instant now = Instant.now();
        Shift shift = shiftRepository.save(new Shift(
                UUID.randomUUID(), company, "TUR-M", "Turno Manana",
                LocalTime.of(6, 0), LocalTime.of(14, 0), true, now
        ));

        Optional<Shift> found = shiftRepository.findById(shift.getId());
        assertThat(found).isPresent();
        assertThat(found.get().getCode()).isEqualTo("TUR-M");
        assertThat(found.get().getStartTime()).isEqualTo(LocalTime.of(6, 0));
    }

    @Test
    @DisplayName("Should persist Capability and link to Machine and Workstation")
    void testCapabilityManyToMany() {
        Instant now = Instant.now();
        String suffix = UUID.randomUUID().toString().substring(0, 6);

        Capability cap1 = capabilityRepository.save(new Capability(
                UUID.randomUUID(), "CAP-CNC-" + suffix, "CNC 5 Ejes", "Mecanizado de precision", now
        ));

        ws1.addCapability(cap1);
        workstationRepository.save(ws1);

        Machine machine = new Machine(
                UUID.randomUUID(), company, "MAC-" + suffix, "Centro Haas", "CNC",
                "Haas", "VF-2", "SN-" + suffix, OperationalStatus.OPERATIVA, true, now, now
        );
        machine.addCapability(cap1);
        machineRepository.save(machine);

        Machine savedMachine = machineRepository.findById(machine.getId()).orElseThrow();
        assertThat(savedMachine.getCapabilities()).extracting(Capability::getCode)
                .contains("CAP-CNC-" + suffix);

        Workstation savedWs = workstationRepository.findById(ws1.getId()).orElseThrow();
        assertThat(savedWs.getCapabilities()).extracting(Capability::getCode)
                .contains("CAP-CNC-" + suffix);
    }

    @Test
    @DisplayName("Machine transfer domain service closes previous assignment and enforces exclusivity")
    void testMachineTransferFlow() {
        Instant t0 = Instant.now();
        String suffix = UUID.randomUUID().toString().substring(0, 6);

        Machine machine = machineRepository.save(new Machine(
                UUID.randomUUID(), company, "MC-T-" + suffix, "Torno Okuma", "TORNO",
                "Okuma", "GENOS", "SN-" + suffix, OperationalStatus.OPERATIVA, true, t0, t0
        ));

        // Initial assignment to ws1
        MachineAssignment initial = machineAssignmentDomainService.transferMachine(
                machine, ws1, "Asignacion inicial", "admin", t0
        );
        assertThat(initial.isActive()).isTrue();
        assertThat(initial.getWorkstation().getId()).isEqualTo(ws1.getId());

        // Transfer to ws2 at t1
        Instant t1 = t0.plusSeconds(3600);
        MachineAssignment transferred = machineAssignmentDomainService.transferMachine(
                machine, ws2, "Traslado por mantenimiento", "supervisor", t1
        );
        assertThat(transferred.isActive()).isTrue();
        assertThat(transferred.getWorkstation().getId()).isEqualTo(ws2.getId());

        // Verify previous assignment on ws1 was closed
        MachineAssignment previous = machineAssignmentRepository.findById(initial.getId()).orElseThrow();
        assertThat(previous.isActive()).isFalse();
        assertThat(previous.getValidTo()).isEqualTo(t1);

        // Verify another machine cannot be transferred to occupied ws2
        Machine machine2 = machineRepository.save(new Machine(
                UUID.randomUUID(), company, "MC-T2-" + suffix, "Fresadora", "FRESA",
                "Bridgeport", "V2", "SN2-" + suffix, OperationalStatus.OPERATIVA, true, t0, t0
        ));

        assertThatThrownBy(() -> machineAssignmentDomainService.transferMachine(
                machine2, ws2, "Intento ocupar", "admin", t1.plusSeconds(60)
        )).isInstanceOf(ResourceDomainException.class)
                .hasMessageContaining("already occupied");
    }

    @Test
    @DisplayName("Device reassignment closes previous and rejects revoked device")
    void testDeviceReassignmentFlow() {
        Instant t0 = Instant.now();
        String suffix = UUID.randomUUID().toString().substring(0, 6);

        Device device = deviceRepository.save(new Device(
                UUID.randomUUID(), company, "TAB-" + suffix, "Samsung Tab A9",
                DeviceType.TABLET, DeviceStatus.ACTIVE, "tok_hash_" + suffix, null, t0, t0
        ));

        // Initial assign to ws1
        DeviceAssignment initial = deviceAssignmentDomainService.reassignDevice(
                device, ws1, "Asignacion tablet 1", "admin", t0
        );
        assertThat(initial.isActive()).isTrue();

        // Reassign to ws2
        Instant t1 = t0.plusSeconds(600);
        DeviceAssignment reassigned = deviceAssignmentDomainService.reassignDevice(
                device, ws2, "Cambio a estacion 2", "admin", t1
        );
        assertThat(reassigned.isActive()).isTrue();
        assertThat(reassigned.getWorkstation().getId()).isEqualTo(ws2.getId());

        DeviceAssignment closedPrev = deviceAssignmentRepository.findById(initial.getId()).orElseThrow();
        assertThat(closedPrev.isActive()).isFalse();
        assertThat(closedPrev.getValidTo()).isEqualTo(t1);

        // Revoke device and try to reassign
        device.revoke(t1.plusSeconds(10));
        deviceRepository.save(device);

        assertThatThrownBy(() -> deviceAssignmentDomainService.reassignDevice(
                device, ws1, "Intento asignar revocado", "admin", t1.plusSeconds(20)
        )).isInstanceOf(ResourceDomainException.class)
                .hasMessageContaining("revoked");
    }

    @Test
    @DisplayName("Should persist Worker, User, Roles, Permissions and UserScopes")
    @Transactional
    void testIdentityAndScopesPersistence() {
        Instant now = Instant.now();
        String suffix = UUID.randomUUID().toString().substring(0, 6);

        Worker worker = workerRepository.save(new Worker(
                UUID.randomUUID(), company, "EMP-" + suffix, "Juan", "Perez",
                "12345678", true, now, now
        ));

        Permission permPlantView = permissionRepository.save(new Permission(
                UUID.randomUUID(), "PLANTA_VER_" + suffix, "Ver Planta", "Permite ver planta", "ORGANIZACION", now
        ));
        Permission permMachTransfer = permissionRepository.save(new Permission(
                UUID.randomUUID(), "MAQUINA_TRASLADAR_" + suffix, "Trasladar Maquina", "Permite trasladar", "MAQUINAS", now
        ));

        Role supervisorRole = new Role(
                UUID.randomUUID(), "SUPERVISOR_" + suffix, "Supervisor", "Rol de planta", now
        );
        supervisorRole.addPermission(permPlantView);
        supervisorRole.addPermission(permMachTransfer);
        roleRepository.save(supervisorRole);

        User user = new User(
                UUID.randomUUID(), company, worker, "usr_" + suffix, "hashed_pw",
                UserStatus.ACTIVE, now, now
        );
        user.addRole(supervisorRole);
        user.addScope(UserScope.ofPlant(user, plant1, now));
        user = userRepository.save(user);

        User foundUser = userRepository.findWithDetailsByUsername("usr_" + suffix).orElseThrow();
        assertThat(foundUser.getRoles()).hasSize(1);
        Role userRole = foundUser.getRoles().iterator().next();
        assertThat(userRole.getPermissions()).hasSize(2);
        assertThat(foundUser.getScopes()).hasSize(1);

        UserScope scope = foundUser.getScopes().iterator().next();
        assertThat(scope.getScopeType()).isEqualTo(ScopeType.PLANT);
        assertThat(scope.getPlant().getId()).isEqualTo(plant1.getId());
    }

    @Test
    @DisplayName("Query active machines by allowed plant IDs")
    void testFindActiveMachinesByPlantIds() {
        Instant now = Instant.now();
        String suffix = UUID.randomUUID().toString().substring(0, 6);

        Machine m1 = machineRepository.save(new Machine(
                UUID.randomUUID(), company, "M1-" + suffix, "CNC 1", "CNC",
                "Haas", "VF", "S1", OperationalStatus.OPERATIVA, true, now, now
        ));

        machineAssignmentDomainService.transferMachine(m1, ws1, "Init", "admin", now);

        List<Machine> plant1Machines = machineRepository.findActiveByPlantIds(List.of(plant1.getId()));
        assertThat(plant1Machines).extracting(Machine::getId).contains(m1.getId());

        List<Machine> plant2Machines = machineRepository.findActiveByPlantIds(List.of(plant2.getId()));
        assertThat(plant2Machines).doesNotContain(m1);
    }
}
