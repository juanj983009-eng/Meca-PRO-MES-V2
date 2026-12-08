package com.mecapro.mes.planning.api;

import com.mecapro.mes.identity.domain.Permission;
import com.mecapro.mes.identity.domain.Role;
import com.mecapro.mes.identity.domain.User;
import com.mecapro.mes.identity.domain.UserScope;
import com.mecapro.mes.identity.domain.UserStatus;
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
import com.mecapro.mes.organization.infrastructure.ShiftRepository;
import com.mecapro.mes.organization.infrastructure.WorkstationRepository;
import com.mecapro.mes.planning.application.PlanningService;
import com.mecapro.mes.planning.application.dto.ScheduleOperationCommand;
import com.mecapro.mes.planning.domain.OperationSchedule;
import com.mecapro.mes.planning.domain.OperationScheduleStatus;
import com.mecapro.mes.planning.infrastructure.OperationScheduleRepository;
import com.mecapro.mes.production.api.ProductionApiBaseIT;
import com.mecapro.mes.production.domain.Hp;
import com.mecapro.mes.production.domain.HpPriority;
import com.mecapro.mes.production.domain.Operation;
import com.mecapro.mes.production.domain.OperationStatus;
import com.mecapro.mes.production.domain.WorkOrder;
import com.mecapro.mes.production.domain.WorkOrderOrigin;
import com.mecapro.mes.resources.domain.Capability;
import com.mecapro.mes.resources.domain.Machine;
import com.mecapro.mes.resources.domain.MachineAssignment;
import com.mecapro.mes.resources.domain.OperationalStatus;
import com.mecapro.mes.resources.infrastructure.MachineAssignmentRepository;
import com.mecapro.mes.resources.infrastructure.MachineRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("Fase 4 — Task 5 Planning REST API and Security Integration Tests")
class PlanningControllerSecurityIT extends ProductionApiBaseIT {

    @Autowired private WorkstationRepository workstationRepository;
    @Autowired private ShiftRepository shiftRepository;
    @Autowired private MachineRepository machineRepository;
    @Autowired private MachineAssignmentRepository machineAssignmentRepository;
    @Autowired private OperationScheduleRepository operationScheduleRepository;
    @Autowired private PlanningService planningService;

    private Shift shiftPlant2;
    private Shift shiftOtherCompany;
    private Area areaPlant4;
    private Area areaEnsamblePlant2;
    private Workstation wsPlant2Torno;
    private Workstation wsPlant2Fresa;
    private Workstation wsPlant2Ensamble;
    private Workstation wsPlant4Torno;
    private Workstation wsIncompatible;

    private String plannerPlant2Username;
    private String plannerPlant4Username;
    private String plannerCompanyUsername;
    private String plannerArea2Username;
    private String readOnlyPlant2Username;
    private String adminNoPermUsername;

    private UUID plannerPlant2UserId;
    private Plant plantOtherCompany;
    private String plannerOtherCompanyUsername;

    @BeforeEach
    void setUpPlanningFixtures() {
        Instant now = Instant.now();
        String encodedPwd = passwordEncoder.encode(TEST_PASSWORD);

        // Canonical permissions
        Permission permVer = getOrCreatePermission("PROGRAMACION_VER", "Ver Programacion", "PLANNING");
        Permission permCrear = getOrCreatePermission("PROGRAMACION_CREAR", "Crear Programacion", "PLANNING");
        Permission permReprog = getOrCreatePermission("PROGRAMACION_REPROGRAMAR", "Reprogramar Operacion", "PLANNING");
        Permission permCancel = getOrCreatePermission("PROGRAMACION_CANCELAR", "Cancelar Programacion", "PLANNING");
        Permission permReorder = getOrCreatePermission("COLA_PRIORIZAR", "Priorizar Cola", "PLANNING");

        List<Permission> allPlanningPerms = List.of(permVer, permCrear, permReprog, permCancel, permReorder);

        // Roles
        Role rolePlanner = new Role(UUID.randomUUID(), "ROLE_PLANNER_" + suffix, "Planner Role", null, now);
        for (Permission p : allPlanningPerms) {
            rolePlanner.addPermission(p);
        }
        rolePlanner = roleRepository.save(rolePlanner);

        Role roleReadOnly = new Role(UUID.randomUUID(), "ROLE_RO_" + suffix, "ReadOnly Role", null, now);
        roleReadOnly.addPermission(permVer);
        roleReadOnly = roleRepository.save(roleReadOnly);

        // Role with admin code but NO planning authorities (to verify absence of role-based bypass)
        Role roleAdminNoPerm = roleRepository.save(
                new Role(UUID.randomUUID(), "ROLE_ADMIN_NOPLAN_" + suffix, "Admin without planning perms", null, now)
        );

        // Users
        plannerPlant2Username = "planner.pl2." + suffix;
        User userPlannerP2 = new User(UUID.randomUUID(), company, null, plannerPlant2Username, encodedPwd, UserStatus.ACTIVE, now, now);
        userPlannerP2.addRole(rolePlanner);
        userPlannerP2 = userRepository.save(userPlannerP2);
        userScopeRepository.save(UserScope.ofPlant(userPlannerP2, plant2, now));
        plannerPlant2UserId = userPlannerP2.getId();

        plannerPlant4Username = "planner.pl4." + suffix;
        User userPlannerP4 = new User(UUID.randomUUID(), company, null, plannerPlant4Username, encodedPwd, UserStatus.ACTIVE, now, now);
        userPlannerP4.addRole(rolePlanner);
        userPlannerP4 = userRepository.save(userPlannerP4);
        userScopeRepository.save(UserScope.ofPlant(userPlannerP4, plant4, now));

        plannerCompanyUsername = "planner.cmp." + suffix;
        User userPlannerCmp = new User(UUID.randomUUID(), company, null, plannerCompanyUsername, encodedPwd, UserStatus.ACTIVE, now, now);
        userPlannerCmp.addRole(rolePlanner);
        userPlannerCmp = userRepository.save(userPlannerCmp);
        userScopeRepository.save(UserScope.ofCompany(userPlannerCmp, company, now));

        plannerArea2Username = "planner.area2." + suffix;
        User userPlannerArea2 = new User(UUID.randomUUID(), company, null, plannerArea2Username, encodedPwd, UserStatus.ACTIVE, now, now);
        userPlannerArea2.addRole(rolePlanner);
        userPlannerArea2 = userRepository.save(userPlannerArea2);
        userScopeRepository.save(UserScope.ofArea(userPlannerArea2, areaMec2, now));

        readOnlyPlant2Username = "ro.pl2." + suffix;
        User userRoP2 = new User(UUID.randomUUID(), company, null, readOnlyPlant2Username, encodedPwd, UserStatus.ACTIVE, now, now);
        userRoP2.addRole(roleReadOnly);
        userRoP2 = userRepository.save(userRoP2);
        userScopeRepository.save(UserScope.ofPlant(userRoP2, plant2, now));

        adminNoPermUsername = "admin.noperm." + suffix;
        User userAdminNoPerm = new User(UUID.randomUUID(), company, null, adminNoPermUsername, encodedPwd, UserStatus.ACTIVE, now, now);
        userAdminNoPerm.addRole(roleAdminNoPerm);
        userAdminNoPerm = userRepository.save(userAdminNoPerm);
        userScopeRepository.save(UserScope.ofCompany(userAdminNoPerm, company, now));

        // Areas
        areaPlant4 = areaRepository.save(new Area(
                UUID.randomUUID(), plant4, "ARE-P4-" + suffix, "Area P4",
                AreaType.MECANIZADO, AreaStatus.ACTIVA, now, now
        ));

        areaEnsamblePlant2 = areaRepository.save(new Area(
                UUID.randomUUID(), plant2, "ARE-ENS-" + suffix, "Area Ensamble P2",
                AreaType.HIDRAULICA, AreaStatus.ACTIVA, now, now
        ));

        // Shifts
        shiftPlant2 = shiftRepository.save(new Shift(
                UUID.randomUUID(), company, "SH-01-" + suffix, "Turno 1",
                LocalTime.of(7, 0), LocalTime.of(15, 0), true, now
        ));

        Company otherCompany = companyRepository.save(new Company(
                UUID.randomUUID(), "CMP-OTH-" + suffix, "Other Co " + suffix, "TAX-OTH-" + suffix, true, now, now
        ));
        shiftOtherCompany = shiftRepository.save(new Shift(
                UUID.randomUUID(), otherCompany, "SH-OTH-" + suffix, "Turno Other",
                LocalTime.of(7, 0), LocalTime.of(15, 0), true, now
        ));
        plantOtherCompany = plantRepository.save(new Plant(
                UUID.randomUUID(), otherCompany, "PL-OTH-" + suffix, "Plant Other " + suffix,
                "Ciudad", "Direccion", PlantStatus.ACTIVA, now, now
        ));
        plannerOtherCompanyUsername = "planner.oth." + suffix;
        User userOtherCmp = new User(UUID.randomUUID(), otherCompany, null, plannerOtherCompanyUsername, encodedPwd, UserStatus.ACTIVE, now, now);
        userOtherCmp.addRole(rolePlanner);
        userOtherCmp = userRepository.save(userOtherCmp);
        userScopeRepository.save(UserScope.ofCompany(userOtherCmp, otherCompany, now));

        // Workstations & Machines
        wsPlant2Torno = workstationRepository.save(new Workstation(
                UUID.randomUUID(), areaMec2, "WS-T2-" + suffix, "Torno CNC P2",
                WorkstationType.MAQUINA_CNC, WorkstationStatus.ACTIVA, now, now
        ));
        Machine mchTorno = machineRepository.save(new Machine(
                UUID.randomUUID(), company, "MCH-T2-" + suffix, "Haas ST20", "CNC", "Haas", "ST-20",
                "SN-T2-" + suffix, OperationalStatus.OPERATIVA, true, now, now
        ));
        mchTorno.getCapabilities().add(capTorno);
        mchTorno = machineRepository.save(mchTorno);
        machineAssignmentRepository.save(MachineAssignment.create(mchTorno, wsPlant2Torno, "Init", "admin", now));

        wsPlant2Fresa = workstationRepository.save(new Workstation(
                UUID.randomUUID(), areaMec2, "WS-F2-" + suffix, "Fresa CNC P2",
                WorkstationType.MAQUINA_CNC, WorkstationStatus.ACTIVA, now, now
        ));
        Machine mchFresa = machineRepository.save(new Machine(
                UUID.randomUUID(), company, "MCH-F2-" + suffix, "Haas VF2", "CNC", "Haas", "VF-2",
                "SN-F2-" + suffix, OperationalStatus.OPERATIVA, true, now, now
        ));
        mchFresa.getCapabilities().add(capFresa);
        mchFresa = machineRepository.save(mchFresa);
        machineAssignmentRepository.save(MachineAssignment.create(mchFresa, wsPlant2Fresa, "Init", "admin", now));

        wsPlant2Ensamble = workstationRepository.save(new Workstation(
                UUID.randomUUID(), areaEnsamblePlant2, "WS-ENS-" + suffix, "Banco Ensamble P2",
                WorkstationType.BANCO_HIDRAULICO, WorkstationStatus.ACTIVA, now, now
        ));

        wsPlant4Torno = workstationRepository.save(new Workstation(
                UUID.randomUUID(), areaPlant4, "WS-T4-" + suffix, "Torno CNC P4",
                WorkstationType.MAQUINA_CNC, WorkstationStatus.ACTIVA, now, now
        ));
        Machine mchTorno4 = machineRepository.save(new Machine(
                UUID.randomUUID(), company, "MCH-T4-" + suffix, "Haas ST20 P4", "CNC", "Haas", "ST-20",
                "SN-T4-" + suffix, OperationalStatus.OPERATIVA, true, now, now
        ));
        mchTorno4.getCapabilities().add(capTorno);
        mchTorno4 = machineRepository.save(mchTorno4);
        machineAssignmentRepository.save(MachineAssignment.create(mchTorno4, wsPlant4Torno, "Init", "admin", now));

        // Incompatible workstation: BANCO without Torno capability
        wsIncompatible = workstationRepository.save(new Workstation(
                UUID.randomUUID(), areaMec2, "WS-INCOMP-" + suffix, "Banco Sin Capacidad",
                WorkstationType.BANCO_HIDRAULICO, WorkstationStatus.ACTIVA, now, now
        ));
    }

    private Permission getOrCreatePermission(String code, String name, String module) {
        return permissionRepository.findByCode(code)
                .orElseGet(() -> permissionRepository.save(new Permission(UUID.randomUUID(), code, name, null, module, Instant.now())));
    }

    private Operation createReadyOperation(Plant plant, String opSuffix, Capability capability) {
        User creator = userRepository.findByUsername(adminUsername).orElseThrow();
        WorkOrder wo = workOrderService.createWorkOrder(
                company.getId(), plant.getId(), customer.getId(), "WO-PLN-" + opSuffix,
                item.getId(),
                WorkOrderOrigin.EXTERNAL, "PO-PLN", "Desc PLN", BigDecimal.valueOf(50), "UND",
                null, LocalDate.now().plusDays(5), creator.getId()
        );
        Hp hp = hpService.createHp(
                wo.getId(), "HP-PLN-" + opSuffix, 1, BigDecimal.valueOf(50), "UND",
                HpPriority.HIGH, "HP desc", creator.getId()
        );
        Set<UUID> capIds = capability != null ? Set.of(capability.getId()) : Set.of();
        Operation op = operationService.addOperation(
                hp.getId(), 1, "OP-10-" + opSuffix, "TORNEADO", "Torneado 1",
                45, capIds, creator.getId()
        );
        workOrderService.confirmWorkOrder(wo.getId());
        return operationRepository.findById(op.getId()).orElseThrow();
    }

    private Operation createReadyOperationWithPriority(Plant plant, String opSuffix, Capability capability, HpPriority priority, LocalDate reqDate, String hpCode) {
        User creator = userRepository.findByUsername(adminUsername).orElseThrow();
        WorkOrder wo = workOrderService.createWorkOrder(
                company.getId(), plant.getId(), customer.getId(), "WO-PRIO-" + opSuffix,
                item.getId(),
                WorkOrderOrigin.EXTERNAL, "PO-PRIO", "Desc PRIO", BigDecimal.valueOf(50), "UND",
                null, reqDate, creator.getId()
        );
        Hp hp = hpService.createHp(
                wo.getId(), hpCode, 1, BigDecimal.valueOf(50), "UND",
                priority, "HP desc", creator.getId()
        );
        Set<UUID> capIds = capability != null ? Set.of(capability.getId()) : Set.of();
        Operation op = operationService.addOperation(
                hp.getId(), 1, "OP-10-" + opSuffix, "TORNEADO", "Torneado 1",
                45, capIds, creator.getId()
        );
        workOrderService.confirmWorkOrder(wo.getId());
        return operationRepository.findById(op.getId()).orElseThrow();
    }

    // =========================================================================
    // 1. Tests de Autenticación / Permisos (Section 31)
    // =========================================================================
    @Nested
    @DisplayName("1. Authentication and Permissions")
    class AuthenticationAndPermissions {

        @Test
        @DisplayName("1. Anonymous planning GET returns 401 UNAUTHENTICATED")
        void anonymousPlanningGet_returns401() throws Exception {
            getUnauthenticated("/api/v1/planning/ready-operations?plantId=" + plant2.getId())
                    .andExpect(status().isUnauthorized())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        }

        @Test
        @DisplayName("2. Authenticated missing PROGRAMACION_VER returns 403 ACCESS_DENIED")
        void authenticatedMissingProgramacionVer_returns403() throws Exception {
            SessionHolder session = login(noPermUsername);
            getWithAuth("/api/v1/planning/ready-operations?plantId=" + plant2.getId(), session)
                    .andExpect(status().isForbidden())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }

        @Test
        @DisplayName("3. Role admin without planning authority returns 403 ACCESS_DENIED")
        void administradorRoleWithoutAuthority_returns403() throws Exception {
            SessionHolder session = login(adminNoPermUsername);
            getWithAuth("/api/v1/planning/ready-operations?plantId=" + plant2.getId(), session)
                    .andExpect(status().isForbidden())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }

        @Test
        @DisplayName("4. PROGRAMACION_VER + authorized PLANT returns ready backlog 200 OK")
        void programacionVerWithAuthorizedPlant_returns200() throws Exception {
            createReadyOperation(plant2, "AUTH-4-" + suffix, capTorno);
            SessionHolder session = login(plannerPlant2Username);
            getWithAuth("/api/v1/planning/ready-operations?plantId=" + plant2.getId(), session)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$").isArray());
        }

        @Test
        @DisplayName("5. PROGRAMACION_VER + wrong PLANT returns 403 ACCESS_DENIED")
        void programacionVerWithWrongPlant_returns403() throws Exception {
            SessionHolder session = login(plannerPlant2Username);
            getWithAuth("/api/v1/planning/ready-operations?plantId=" + plant4.getId(), session)
                    .andExpect(status().isForbidden())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }

        @Test
        @DisplayName("6. AREA-only scope returns ready backlog 403 ACCESS_DENIED")
        void areaOnlyScope_readyBacklog_returns403() throws Exception {
            SessionHolder session = login(plannerArea2Username);
            getWithAuth("/api/v1/planning/ready-operations?plantId=" + plant2.getId(), session)
                    .andExpect(status().isForbidden())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }
    }

    // =========================================================================
    // 2. Tests de Floor Queue (Section 32)
    // =========================================================================
    @Nested
    @DisplayName("2. Floor Queue Projection")
    class FloorQueueProjection {

        @Test
        @DisplayName("7. AREA scope + workstation within area returns 200 OK")
        void areaScope_workstationWithinArea_returns200() throws Exception {
            SessionHolder session = login(plannerArea2Username);
            getWithAuth("/api/v1/workstations/" + wsPlant2Torno.getId() + "/queue?scheduledDate=" + LocalDate.now() + "&shiftId=" + shiftPlant2.getId(), session)
                    .andExpect(status().isOk());
        }

        @Test
        @DisplayName("8. AREA scope + workstation outside area returns 403 ACCESS_DENIED")
        void areaScope_workstationOutsideArea_returns403() throws Exception {
            SessionHolder session = login(plannerArea2Username);
            getWithAuth("/api/v1/workstations/" + wsPlant2Ensamble.getId() + "/queue?scheduledDate=" + LocalDate.now() + "&shiftId=" + shiftPlant2.getId(), session)
                    .andExpect(status().isForbidden())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }

        @Test
        @DisplayName("9 & 10. Floor DTO contains allowed fields and excludes forbidden internal IDs")
        void floorDtoContainsAllowedFieldsAndExcludesForbidden() throws Exception {
            Operation op = createReadyOperation(plant2, "FLR-9-" + suffix, capTorno);
            LocalDate date = LocalDate.now().plusDays(1);
            planningService.scheduleOperation(new ScheduleOperationCommand(
                    op.getId(), wsPlant2Torno.getId(), shiftPlant2.getId(), date, 1, plannerPlant2UserId
            ));

            SessionHolder session = login(plannerArea2Username);
            getWithAuth("/api/v1/workstations/" + wsPlant2Torno.getId() + "/queue?scheduledDate=" + date + "&shiftId=" + shiftPlant2.getId(), session)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].queuePosition").value(1))
                    .andExpect(jsonPath("$[0].operationCode").value("OP-10-FLR-9-" + suffix))
                    .andExpect(jsonPath("$[0].hpCode").isNotEmpty())
                    .andExpect(jsonPath("$[0].hpPriority").value("HIGH"))
                    .andExpect(jsonPath("$[0].workOrderCode").isNotEmpty())
                    .andExpect(jsonPath("$[0].estimatedDurationMinutes").value(45))
                    .andExpect(jsonPath("$[0].scheduledDate").value(date.toString()))
                    // Specifically prohibited fields:
                    .andExpect(jsonPath("$[0].scheduleId").doesNotExist())
                    .andExpect(jsonPath("$[0].operationId").doesNotExist())
                    .andExpect(jsonPath("$[0].hpId").doesNotExist())
                    .andExpect(jsonPath("$[0].workOrderId").doesNotExist())
                    .andExpect(jsonPath("$[0].scheduledByUserId").doesNotExist())
                    .andExpect(jsonPath("$[0].previousScheduleId").doesNotExist());
        }
    }

    // =========================================================================
    // 3. Tests Admin Queue / History (Section 33)
    // =========================================================================
    @Nested
    @DisplayName("3. Admin Queue and History")
    class AdminQueueAndHistory {

        @Test
        @DisplayName("11. PLANT scope admin queue returns 200 OK")
        void plantScopeAdminQueue_returns200() throws Exception {
            SessionHolder session = login(plannerPlant2Username);
            getWithAuth("/api/v1/planning/workstations/" + wsPlant2Torno.getId() + "/queue?scheduledDate=" + LocalDate.now() + "&shiftId=" + shiftPlant2.getId(), session)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$").isArray());
        }

        @Test
        @DisplayName("12. AREA-only scope admin queue returns 403 ACCESS_DENIED")
        void areaOnlyAdminQueue_returns403() throws Exception {
            SessionHolder session = login(plannerArea2Username);
            getWithAuth("/api/v1/planning/workstations/" + wsPlant2Torno.getId() + "/queue?scheduledDate=" + LocalDate.now() + "&shiftId=" + shiftPlant2.getId(), session)
                    .andExpect(status().isForbidden())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }

        @Test
        @DisplayName("13. History PLANT scope returns 200 OK")
        void historyPlantScope_returns200() throws Exception {
            Operation op = createReadyOperation(plant2, "HIST-13-" + suffix, capTorno);
            SessionHolder session = login(plannerPlant2Username);
            getWithAuth("/api/v1/planning/operations/" + op.getId() + "/schedules", session)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$").isArray());
        }

        @Test
        @DisplayName("14. History cross-plant returns 403 ACCESS_DENIED")
        void historyCrossPlant_returns403() throws Exception {
            Operation opP4 = createReadyOperation(plant4, "HIST-14-" + suffix, capTorno);
            SessionHolder session = login(plannerPlant2Username);
            getWithAuth("/api/v1/planning/operations/" + opP4.getId() + "/schedules", session)
                    .andExpect(status().isForbidden())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }

        @Test
        @DisplayName("15. History AREA-only returns 403 ACCESS_DENIED")
        void historyAreaOnly_returns403() throws Exception {
            Operation op = createReadyOperation(plant2, "HIST-15-" + suffix, capTorno);
            SessionHolder session = login(plannerArea2Username);
            getWithAuth("/api/v1/planning/operations/" + op.getId() + "/schedules", session)
                    .andExpect(status().isForbidden())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }

        @Test
        @DisplayName("16. Admin queue returns items ordered by queuePosition ASC")
        void adminQueueOrdersByQueuePositionAsc() throws Exception {
            Operation op1 = createReadyOperation(plant2, "ORD-1-" + suffix, capTorno);
            Operation op2 = createReadyOperation(plant2, "ORD-2-" + suffix, capTorno);
            LocalDate date = LocalDate.now().plusDays(2);

            planningService.scheduleOperation(new ScheduleOperationCommand(
                    op1.getId(), wsPlant2Torno.getId(), shiftPlant2.getId(), date, 1, plannerPlant2UserId
            ));
            planningService.scheduleOperation(new ScheduleOperationCommand(
                    op2.getId(), wsPlant2Torno.getId(), shiftPlant2.getId(), date, 2, plannerPlant2UserId
            ));

            SessionHolder session = login(plannerPlant2Username);
            getWithAuth("/api/v1/planning/workstations/" + wsPlant2Torno.getId() + "/queue?scheduledDate=" + date + "&shiftId=" + shiftPlant2.getId(), session)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(2)))
                    .andExpect(jsonPath("$[0].queuePosition").value(1))
                    .andExpect(jsonPath("$[1].queuePosition").value(2));
        }
    }

    // =========================================================================
    // 4. Tests Schedule (Section 34)
    // =========================================================================
    @Nested
    @DisplayName("4. Schedule Operations")
    class ScheduleOperations {

        @Test
        @DisplayName("17. PROGRAMACION_CREAR + valid scope + CSRF -> schedule success (201 Created)")
        void scheduleSuccess_returns201() throws Exception {
            Operation op = createReadyOperation(plant2, "SCH-17-" + suffix, capTorno);
            LocalDate date = LocalDate.now().plusDays(1);
            String payload = """
                    {
                        "workstationId": "%s",
                        "shiftId": "%s",
                        "scheduledDate": "%s",
                        "queuePosition": 1
                    }
                    """.formatted(wsPlant2Torno.getId(), shiftPlant2.getId(), date);

            SessionHolder session = login(plannerPlant2Username);
            postWithAuth("/api/v1/planning/operations/" + op.getId() + "/schedule", payload, session)
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.id").isNotEmpty())
                    .andExpect(jsonPath("$.operationId").value(op.getId().toString()))
                    .andExpect(jsonPath("$.status").value("SCHEDULED"))
                    .andExpect(jsonPath("$.queuePosition").value(1));
        }

        @Test
        @DisplayName("18. Missing CSRF returns 403 Forbidden")
        void scheduleMissingCsrf_returns403() throws Exception {
            Operation op = createReadyOperation(plant2, "SCH-18-" + suffix, capTorno);
            LocalDate date = LocalDate.now().plusDays(1);
            String payload = """
                    {
                        "workstationId": "%s",
                        "shiftId": "%s",
                        "scheduledDate": "%s",
                        "queuePosition": 1
                    }
                    """.formatted(wsPlant2Torno.getId(), shiftPlant2.getId(), date);

            SessionHolder session = login(plannerPlant2Username);
            postWithoutCsrf("/api/v1/planning/operations/" + op.getId() + "/schedule", payload, session)
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("19. Missing PROGRAMACION_CREAR returns 403 ACCESS_DENIED")
        void scheduleMissingAuthority_returns403() throws Exception {
            Operation op = createReadyOperation(plant2, "SCH-19-" + suffix, capTorno);
            LocalDate date = LocalDate.now().plusDays(1);
            String payload = """
                    {
                        "workstationId": "%s",
                        "shiftId": "%s",
                        "scheduledDate": "%s",
                        "queuePosition": 1
                    }
                    """.formatted(wsPlant2Torno.getId(), shiftPlant2.getId(), date);

            SessionHolder session = login(readOnlyPlant2Username);
            postWithAuth("/api/v1/planning/operations/" + op.getId() + "/schedule", payload, session)
                    .andExpect(status().isForbidden())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }

        @Test
        @DisplayName("20. AREA scope even with authority returns 403 ACCESS_DENIED")
        void scheduleAreaScope_returns403() throws Exception {
            Operation op = createReadyOperation(plant2, "SCH-20-" + suffix, capTorno);
            LocalDate date = LocalDate.now().plusDays(1);
            String payload = """
                    {
                        "workstationId": "%s",
                        "shiftId": "%s",
                        "scheduledDate": "%s",
                        "queuePosition": 1
                    }
                    """.formatted(wsPlant2Torno.getId(), shiftPlant2.getId(), date);

            SessionHolder session = login(plannerArea2Username);
            postWithAuth("/api/v1/planning/operations/" + op.getId() + "/schedule", payload, session)
                    .andExpect(status().isForbidden())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }

        @Test
        @DisplayName("21. Operation outside scope returns 403 ACCESS_DENIED")
        void scheduleOperationOutsideScope_returns403() throws Exception {
            Operation opP4 = createReadyOperation(plant4, "SCH-21-" + suffix, capTorno);
            LocalDate date = LocalDate.now().plusDays(1);
            String payload = """
                    {
                        "workstationId": "%s",
                        "shiftId": "%s",
                        "scheduledDate": "%s",
                        "queuePosition": 1
                    }
                    """.formatted(wsPlant2Torno.getId(), shiftPlant2.getId(), date);

            SessionHolder session = login(plannerPlant2Username);
            postWithAuth("/api/v1/planning/operations/" + opP4.getId() + "/schedule", payload, session)
                    .andExpect(status().isForbidden())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }

        @Test
        @DisplayName("22. Target Workstation outside scope returns 403 ACCESS_DENIED")
        void scheduleTargetWorkstationOutsideScope_returns403() throws Exception {
            Operation opP2 = createReadyOperation(plant2, "SCH-22-" + suffix, capTorno);
            LocalDate date = LocalDate.now().plusDays(1);
            String payload = """
                    {
                        "workstationId": "%s",
                        "shiftId": "%s",
                        "scheduledDate": "%s",
                        "queuePosition": 1
                    }
                    """.formatted(wsPlant4Torno.getId(), shiftPlant2.getId(), date);

            SessionHolder session = login(plannerPlant2Username);
            postWithAuth("/api/v1/planning/operations/" + opP2.getId() + "/schedule", payload, session)
                    .andExpect(status().isForbidden())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }

        @Test
        @DisplayName("23. COMPANY scope with Operation and Workstation cross-plant returns 422 ORGANIZATIONAL_INCONSISTENCY")
        void companyScopeCrossPlant_returns422() throws Exception {
            Operation opP2 = createReadyOperation(plant2, "SCH-23-" + suffix, capTorno);
            LocalDate date = LocalDate.now().plusDays(1);
            String payload = """
                    {
                        "workstationId": "%s",
                        "shiftId": "%s",
                        "scheduledDate": "%s",
                        "queuePosition": 1
                    }
                    """.formatted(wsPlant4Torno.getId(), shiftPlant2.getId(), date);

            SessionHolder session = login(plannerCompanyUsername);
            postWithAuth("/api/v1/planning/operations/" + opP2.getId() + "/schedule", payload, session)
                    .andExpect(status().isUnprocessableEntity())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("ORGANIZATIONAL_INCONSISTENCY"));
        }

        @Test
        @DisplayName("24. queuePosition omitted/null results in atomic append")
        void scheduleQueuePositionOmitted_appends() throws Exception {
            Operation op1 = createReadyOperation(plant2, "APP-1-" + suffix, capTorno);
            Operation op2 = createReadyOperation(plant2, "APP-2-" + suffix, capTorno);
            LocalDate date = LocalDate.now().plusDays(3);

            SessionHolder session = login(plannerPlant2Username);

            // First append -> queue position 1
            String payload1 = """
                    {
                        "workstationId": "%s",
                        "shiftId": "%s",
                        "scheduledDate": "%s"
                    }
                    """.formatted(wsPlant2Torno.getId(), shiftPlant2.getId(), date);
            postWithAuth("/api/v1/planning/operations/" + op1.getId() + "/schedule", payload1, session)
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.queuePosition").value(1));

            // Second append -> queue position 2
            String payload2 = """
                    {
                        "workstationId": "%s",
                        "shiftId": "%s",
                        "scheduledDate": "%s",
                        "queuePosition": null
                    }
                    """.formatted(wsPlant2Torno.getId(), shiftPlant2.getId(), date);
            postWithAuth("/api/v1/planning/operations/" + op2.getId() + "/schedule", payload2, session)
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.queuePosition").value(2));
        }

        @Test
        @DisplayName("25 & 26. Persisted audit actor equals authenticated user and client cannot spoof it")
        void scheduleAuditActor_equalsAuthenticatedUser() throws Exception {
            Operation op = createReadyOperation(plant2, "ACT-25-" + suffix, capTorno);
            LocalDate date = LocalDate.now().plusDays(1);
            // Payload attempts to spoof actor
            String payload = """
                    {
                        "workstationId": "%s",
                        "shiftId": "%s",
                        "scheduledDate": "%s",
                        "queuePosition": 1,
                        "scheduledByUserId": "%s"
                    }
                    """.formatted(wsPlant2Torno.getId(), shiftPlant2.getId(), date, UUID.randomUUID());

            SessionHolder session = login(plannerPlant2Username);
            var result = postWithAuth("/api/v1/planning/operations/" + op.getId() + "/schedule", payload, session)
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.scheduledByUserId").value(plannerPlant2UserId.toString()))
                    .andReturn();

            OperationSchedule persisted = operationScheduleRepository.findActiveByOperationId(op.getId()).orElseThrow();
            assertThat(persisted.getScheduledBy().getId()).isEqualTo(plannerPlant2UserId);
        }
    }

    // =========================================================================
    // 5. Tests Reschedule (Section 35)
    // =========================================================================
    @Nested
    @DisplayName("5. Reschedule Operations")
    class RescheduleOperations {

        @Test
        @DisplayName("27. PROGRAMACION_REPROGRAMAR valid returns 200 OK")
        void rescheduleValid_returns200() throws Exception {
            Operation op = createReadyOperation(plant2, "RES-27-" + suffix, capTorno);
            LocalDate date1 = LocalDate.now().plusDays(1);
            OperationSchedule s1 = planningService.scheduleOperation(new ScheduleOperationCommand(
                    op.getId(), wsPlant2Torno.getId(), shiftPlant2.getId(), date1, 1, plannerPlant2UserId
            ));

            LocalDate date2 = LocalDate.now().plusDays(2);
            String payload = """
                    {
                        "targetWorkstationId": "%s",
                        "targetShiftId": "%s",
                        "targetScheduledDate": "%s",
                        "targetQueuePosition": 1,
                        "reason": "Cambio de fecha por mantenimiento"
                    }
                    """.formatted(wsPlant2Torno.getId(), shiftPlant2.getId(), date2);

            SessionHolder session = login(plannerPlant2Username);
            postWithAuth("/api/v1/planning/schedules/" + s1.getId() + "/reschedule", payload, session)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").isNotEmpty())
                    .andExpect(jsonPath("$.previousScheduleId").value(s1.getId().toString()))
                    .andExpect(jsonPath("$.status").value("SCHEDULED"))
                    .andExpect(jsonPath("$.scheduledDate").value(date2.toString()));
        }

        @Test
        @DisplayName("28. Missing authority returns 403 ACCESS_DENIED")
        void rescheduleMissingAuthority_returns403() throws Exception {
            Operation op = createReadyOperation(plant2, "RES-28-" + suffix, capTorno);
            LocalDate date1 = LocalDate.now().plusDays(1);
            OperationSchedule s1 = planningService.scheduleOperation(new ScheduleOperationCommand(
                    op.getId(), wsPlant2Torno.getId(), shiftPlant2.getId(), date1, 1, plannerPlant2UserId
            ));

            String payload = """
                    {
                        "targetWorkstationId": "%s",
                        "targetShiftId": "%s",
                        "targetScheduledDate": "%s",
                        "reason": "Test"
                    }
                    """.formatted(wsPlant2Torno.getId(), shiftPlant2.getId(), date1.plusDays(1));

            SessionHolder session = login(readOnlyPlant2Username);
            postWithAuth("/api/v1/planning/schedules/" + s1.getId() + "/reschedule", payload, session)
                    .andExpect(status().isForbidden())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }

        @Test
        @DisplayName("29. Target Workstation outside scope returns 403 ACCESS_DENIED")
        void rescheduleTargetWorkstationOutsideScope_returns403() throws Exception {
            Operation op = createReadyOperation(plant2, "RES-29-" + suffix, capTorno);
            LocalDate date1 = LocalDate.now().plusDays(1);
            OperationSchedule s1 = planningService.scheduleOperation(new ScheduleOperationCommand(
                    op.getId(), wsPlant2Torno.getId(), shiftPlant2.getId(), date1, 1, plannerPlant2UserId
            ));

            String payload = """
                    {
                        "targetWorkstationId": "%s",
                        "targetShiftId": "%s",
                        "targetScheduledDate": "%s",
                        "reason": "Test"
                    }
                    """.formatted(wsPlant4Torno.getId(), shiftPlant2.getId(), date1.plusDays(1));

            SessionHolder session = login(plannerPlant2Username);
            postWithAuth("/api/v1/planning/schedules/" + s1.getId() + "/reschedule", payload, session)
                    .andExpect(status().isForbidden())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }

        @Test
        @DisplayName("30. Schedule outside scope returns 403 ACCESS_DENIED")
        void rescheduleScheduleOutsideScope_returns403() throws Exception {
            Operation opP4 = createReadyOperation(plant4, "RES-30-" + suffix, capTorno);
            LocalDate date1 = LocalDate.now().plusDays(1);
            OperationSchedule sP4 = planningService.scheduleOperation(new ScheduleOperationCommand(
                    opP4.getId(), wsPlant4Torno.getId(), shiftPlant2.getId(), date1, 1, plannerPlant2UserId
            ));

            String payload = """
                    {
                        "targetWorkstationId": "%s",
                        "targetShiftId": "%s",
                        "targetScheduledDate": "%s",
                        "reason": "Test"
                    }
                    """.formatted(wsPlant2Torno.getId(), shiftPlant2.getId(), date1.plusDays(1));

            SessionHolder session = login(plannerPlant2Username);
            postWithAuth("/api/v1/planning/schedules/" + sP4.getId() + "/reschedule", payload, session)
                    .andExpect(status().isForbidden())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }

        @Test
        @DisplayName("31. Stale schedule returns 409 INVALID_STATE_TRANSITION")
        void rescheduleStaleSchedule_returns409() throws Exception {
            Operation op = createReadyOperation(plant2, "RES-31-" + suffix, capTorno);
            LocalDate date1 = LocalDate.now().plusDays(1);
            OperationSchedule s1 = planningService.scheduleOperation(new ScheduleOperationCommand(
                    op.getId(), wsPlant2Torno.getId(), shiftPlant2.getId(), date1, 1, plannerPlant2UserId
            ));

            // Reschedule once
            planningService.rescheduleOperation(new com.mecapro.mes.planning.application.dto.RescheduleOperationCommand(
                    s1.getId(), wsPlant2Torno.getId(), shiftPlant2.getId(), date1.plusDays(1), 1, "First change", plannerPlant2UserId
            ));

            // Attempt to reschedule s1 again (it is now RESCHEDULED / stale)
            String payload = """
                    {
                        "targetWorkstationId": "%s",
                        "targetShiftId": "%s",
                        "targetScheduledDate": "%s",
                        "reason": "Second change"
                    }
                    """.formatted(wsPlant2Torno.getId(), shiftPlant2.getId(), date1.plusDays(2));

            SessionHolder session = login(plannerPlant2Username);
            postWithAuth("/api/v1/planning/schedules/" + s1.getId() + "/reschedule", payload, session)
                    .andExpect(status().isConflict())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("INVALID_STATE_TRANSITION"));
        }

        @Test
        @DisplayName("32. Blank reason returns 400 VALIDATION_ERROR")
        void rescheduleBlankReason_returns400() throws Exception {
            Operation op = createReadyOperation(plant2, "RES-32-" + suffix, capTorno);
            LocalDate date1 = LocalDate.now().plusDays(1);
            OperationSchedule s1 = planningService.scheduleOperation(new ScheduleOperationCommand(
                    op.getId(), wsPlant2Torno.getId(), shiftPlant2.getId(), date1, 1, plannerPlant2UserId
            ));

            String payload = """
                    {
                        "targetWorkstationId": "%s",
                        "targetShiftId": "%s",
                        "targetScheduledDate": "%s",
                        "reason": "   "
                    }
                    """.formatted(wsPlant2Torno.getId(), shiftPlant2.getId(), date1.plusDays(1));

            SessionHolder session = login(plannerPlant2Username);
            postWithAuth("/api/v1/planning/schedules/" + s1.getId() + "/reschedule", payload, session)
                    .andExpect(status().isBadRequest())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        }

        @Test
        @DisplayName("33. Missing CSRF returns 403 Forbidden")
        void rescheduleNoCsrf_returns403() throws Exception {
            Operation op = createReadyOperation(plant2, "RES-33-" + suffix, capTorno);
            LocalDate date1 = LocalDate.now().plusDays(1);
            OperationSchedule s1 = planningService.scheduleOperation(new ScheduleOperationCommand(
                    op.getId(), wsPlant2Torno.getId(), shiftPlant2.getId(), date1, 1, plannerPlant2UserId
            ));

            String payload = """
                    {
                        "targetWorkstationId": "%s",
                        "targetShiftId": "%s",
                        "targetScheduledDate": "%s",
                        "reason": "Valid reason"
                    }
                    """.formatted(wsPlant2Torno.getId(), shiftPlant2.getId(), date1.plusDays(1));

            SessionHolder session = login(plannerPlant2Username);
            postWithoutCsrf("/api/v1/planning/schedules/" + s1.getId() + "/reschedule", payload, session)
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("34. Reschedule audit actor equals authenticated user")
        void rescheduleAuditActor_equalsAuthenticatedUser() throws Exception {
            Operation op = createReadyOperation(plant2, "RES-34-" + suffix, capTorno);
            LocalDate date1 = LocalDate.now().plusDays(1);
            OperationSchedule s1 = planningService.scheduleOperation(new ScheduleOperationCommand(
                    op.getId(), wsPlant2Torno.getId(), shiftPlant2.getId(), date1, 1, plannerPlant2UserId
            ));

            String payload = """
                    {
                        "targetWorkstationId": "%s",
                        "targetShiftId": "%s",
                        "targetScheduledDate": "%s",
                        "reason": "Valid reason"
                    }
                    """.formatted(wsPlant2Torno.getId(), shiftPlant2.getId(), date1.plusDays(1));

            SessionHolder session = login(plannerPlant2Username);
            postWithAuth("/api/v1/planning/schedules/" + s1.getId() + "/reschedule", payload, session)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.scheduledByUserId").value(plannerPlant2UserId.toString()));

            OperationSchedule oldSched = operationScheduleRepository.findById(s1.getId()).orElseThrow();
            assertThat(oldSched.getRescheduledBy().getId()).isEqualTo(plannerPlant2UserId);
        }
    }

    // =========================================================================
    // 6. Tests Cancel (Section 36)
    // =========================================================================
    @Nested
    @DisplayName("6. Cancel Schedule")
    class CancelSchedule {

        @Test
        @DisplayName("35. PROGRAMACION_CANCELAR valid returns 204 No Content and operation reverts to READY")
        void cancelValid_returns204() throws Exception {
            Operation op = createReadyOperation(plant2, "CAN-35-" + suffix, capTorno);
            LocalDate date1 = LocalDate.now().plusDays(1);
            OperationSchedule s1 = planningService.scheduleOperation(new ScheduleOperationCommand(
                    op.getId(), wsPlant2Torno.getId(), shiftPlant2.getId(), date1, 1, plannerPlant2UserId
            ));

            String payload = """
                    {
                        "reason": "Orden suspendida temporalmente"
                    }
                    """;

            SessionHolder session = login(plannerPlant2Username);
            postWithAuth("/api/v1/planning/schedules/" + s1.getId() + "/cancel", payload, session)
                    .andExpect(status().isNoContent())
                    .andExpect(content().string(""));

            Operation revertedOp = operationRepository.findById(op.getId()).orElseThrow();
            assertThat(revertedOp.getStatus()).isEqualTo(OperationStatus.READY);

            OperationSchedule cancelled = operationScheduleRepository.findById(s1.getId()).orElseThrow();
            assertThat(cancelled.getStatus()).isEqualTo(OperationScheduleStatus.CANCELLED);
            assertThat(cancelled.getCancellationReason()).isEqualTo("Orden suspendida temporalmente");
        }

        @Test
        @DisplayName("36. Missing authority returns 403 ACCESS_DENIED")
        void cancelMissingAuthority_returns403() throws Exception {
            Operation op = createReadyOperation(plant2, "CAN-36-" + suffix, capTorno);
            LocalDate date1 = LocalDate.now().plusDays(1);
            OperationSchedule s1 = planningService.scheduleOperation(new ScheduleOperationCommand(
                    op.getId(), wsPlant2Torno.getId(), shiftPlant2.getId(), date1, 1, plannerPlant2UserId
            ));

            String payload = "{\"reason\": \"Test\"}";
            SessionHolder session = login(readOnlyPlant2Username);
            postWithAuth("/api/v1/planning/schedules/" + s1.getId() + "/cancel", payload, session)
                    .andExpect(status().isForbidden())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }

        @Test
        @DisplayName("37. AREA scope returns 403 ACCESS_DENIED")
        void cancelAreaScope_returns403() throws Exception {
            Operation op = createReadyOperation(plant2, "CAN-37-" + suffix, capTorno);
            LocalDate date1 = LocalDate.now().plusDays(1);
            OperationSchedule s1 = planningService.scheduleOperation(new ScheduleOperationCommand(
                    op.getId(), wsPlant2Torno.getId(), shiftPlant2.getId(), date1, 1, plannerPlant2UserId
            ));

            String payload = "{\"reason\": \"Test\"}";
            SessionHolder session = login(plannerArea2Username);
            postWithAuth("/api/v1/planning/schedules/" + s1.getId() + "/cancel", payload, session)
                    .andExpect(status().isForbidden())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }

        @Test
        @DisplayName("38. Schedule outside scope returns 403 ACCESS_DENIED")
        void cancelScheduleOutsideScope_returns403() throws Exception {
            Operation opP4 = createReadyOperation(plant4, "CAN-38-" + suffix, capTorno);
            LocalDate date1 = LocalDate.now().plusDays(1);
            OperationSchedule sP4 = planningService.scheduleOperation(new ScheduleOperationCommand(
                    opP4.getId(), wsPlant4Torno.getId(), shiftPlant2.getId(), date1, 1, plannerPlant2UserId
            ));

            String payload = "{\"reason\": \"Test\"}";
            SessionHolder session = login(plannerPlant2Username);
            postWithAuth("/api/v1/planning/schedules/" + sP4.getId() + "/cancel", payload, session)
                    .andExpect(status().isForbidden())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }

        @Test
        @DisplayName("39. Stale/historical schedule returns 409 INVALID_STATE_TRANSITION")
        void cancelStaleSchedule_returns409() throws Exception {
            Operation op = createReadyOperation(plant2, "CAN-39-" + suffix, capTorno);
            LocalDate date1 = LocalDate.now().plusDays(1);
            OperationSchedule s1 = planningService.scheduleOperation(new ScheduleOperationCommand(
                    op.getId(), wsPlant2Torno.getId(), shiftPlant2.getId(), date1, 1, plannerPlant2UserId
            ));

            // Cancel once
            planningService.cancelSchedule(new com.mecapro.mes.planning.application.dto.CancelScheduleCommand(
                    s1.getId(), "First cancel", plannerPlant2UserId
            ));

            // Attempt second cancel
            String payload = "{\"reason\": \"Second cancel\"}";
            SessionHolder session = login(plannerPlant2Username);
            postWithAuth("/api/v1/planning/schedules/" + s1.getId() + "/cancel", payload, session)
                    .andExpect(status().isConflict())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("INVALID_STATE_TRANSITION"));
        }

        @Test
        @DisplayName("40. Blank reason returns 400 VALIDATION_ERROR")
        void cancelBlankReason_returns400() throws Exception {
            Operation op = createReadyOperation(plant2, "CAN-40-" + suffix, capTorno);
            LocalDate date1 = LocalDate.now().plusDays(1);
            OperationSchedule s1 = planningService.scheduleOperation(new ScheduleOperationCommand(
                    op.getId(), wsPlant2Torno.getId(), shiftPlant2.getId(), date1, 1, plannerPlant2UserId
            ));

            String payload = "{\"reason\": \"   \"}";
            SessionHolder session = login(plannerPlant2Username);
            postWithAuth("/api/v1/planning/schedules/" + s1.getId() + "/cancel", payload, session)
                    .andExpect(status().isBadRequest())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        }

        @Test
        @DisplayName("41. Missing CSRF returns 403 Forbidden")
        void cancelNoCsrf_returns403() throws Exception {
            Operation op = createReadyOperation(plant2, "CAN-41-" + suffix, capTorno);
            LocalDate date1 = LocalDate.now().plusDays(1);
            OperationSchedule s1 = planningService.scheduleOperation(new ScheduleOperationCommand(
                    op.getId(), wsPlant2Torno.getId(), shiftPlant2.getId(), date1, 1, plannerPlant2UserId
            ));

            String payload = "{\"reason\": \"Valid\"}";
            SessionHolder session = login(plannerPlant2Username);
            postWithoutCsrf("/api/v1/planning/schedules/" + s1.getId() + "/cancel", payload, session)
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("42. Cancel audit actor derives from session")
        void cancelAuditActor_derivesFromSession() throws Exception {
            Operation op = createReadyOperation(plant2, "CAN-42-" + suffix, capTorno);
            LocalDate date1 = LocalDate.now().plusDays(1);
            OperationSchedule s1 = planningService.scheduleOperation(new ScheduleOperationCommand(
                    op.getId(), wsPlant2Torno.getId(), shiftPlant2.getId(), date1, 1, plannerPlant2UserId
            ));

            String payload = "{\"reason\": \"Cancelled by user\"}";
            SessionHolder session = login(plannerPlant2Username);
            postWithAuth("/api/v1/planning/schedules/" + s1.getId() + "/cancel", payload, session)
                    .andExpect(status().isNoContent())
                    .andExpect(content().string(""));

            OperationSchedule cancelled = operationScheduleRepository.findById(s1.getId()).orElseThrow();
            assertThat(cancelled.getCancelledBy().getId()).isEqualTo(plannerPlant2UserId);
        }
    }

    // =========================================================================
    // 7. Tests Reorder (Section 37)
    // =========================================================================
    @Nested
    @DisplayName("7. Reorder Queue")
    class ReorderQueue {

        @Test
        @DisplayName("43. COLA_PRIORIZAR valid PLANT returns 200 OK")
        void reorderValidPlant_returns200() throws Exception {
            Operation op1 = createReadyOperation(plant2, "RO-43A-" + suffix, capTorno);
            Operation op2 = createReadyOperation(plant2, "RO-43B-" + suffix, capTorno);
            LocalDate date = LocalDate.now().plusDays(4);

            OperationSchedule s1 = planningService.scheduleOperation(new ScheduleOperationCommand(
                    op1.getId(), wsPlant2Torno.getId(), shiftPlant2.getId(), date, 1, plannerPlant2UserId
            ));
            OperationSchedule s2 = planningService.scheduleOperation(new ScheduleOperationCommand(
                    op2.getId(), wsPlant2Torno.getId(), shiftPlant2.getId(), date, 2, plannerPlant2UserId
            ));

            // Invert order: s2 first, then s1
            String payload = """
                    {
                        "scheduledDate": "%s",
                        "shiftId": "%s",
                        "orderedScheduleIds": ["%s", "%s"]
                    }
                    """.formatted(date, shiftPlant2.getId(), s2.getId(), s1.getId());

            SessionHolder session = login(plannerPlant2Username);
            postWithAuth("/api/v1/planning/workstations/" + wsPlant2Torno.getId() + "/queue/reorder", payload, session)
                    .andExpect(status().isOk());

            OperationSchedule reloadedS2 = operationScheduleRepository.findById(s2.getId()).orElseThrow();
            OperationSchedule reloadedS1 = operationScheduleRepository.findById(s1.getId()).orElseThrow();
            assertThat(reloadedS2.getQueuePosition()).isEqualTo(1);
            assertThat(reloadedS1.getQueuePosition()).isEqualTo(2);
        }

        @Test
        @DisplayName("44. Missing authority returns 403 ACCESS_DENIED")
        void reorderMissingAuthority_returns403() throws Exception {
            LocalDate date = LocalDate.now().plusDays(4);
            String payload = """
                    {
                        "scheduledDate": "%s",
                        "shiftId": "%s",
                        "orderedScheduleIds": []
                    }
                    """.formatted(date, shiftPlant2.getId());

            SessionHolder session = login(readOnlyPlant2Username);
            postWithAuth("/api/v1/planning/workstations/" + wsPlant2Torno.getId() + "/queue/reorder", payload, session)
                    .andExpect(status().isForbidden())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }

        @Test
        @DisplayName("45. AREA scope returns 403 ACCESS_DENIED")
        void reorderAreaScope_returns403() throws Exception {
            LocalDate date = LocalDate.now().plusDays(4);
            String payload = """
                    {
                        "scheduledDate": "%s",
                        "shiftId": "%s",
                        "orderedScheduleIds": []
                    }
                    """.formatted(date, shiftPlant2.getId());

            SessionHolder session = login(plannerArea2Username);
            postWithAuth("/api/v1/planning/workstations/" + wsPlant2Torno.getId() + "/queue/reorder", payload, session)
                    .andExpect(status().isForbidden())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }

        @Test
        @DisplayName("46. Wrong plant Workstation returns 403 ACCESS_DENIED")
        void reorderWrongPlantWorkstation_returns403() throws Exception {
            LocalDate date = LocalDate.now().plusDays(4);
            String payload = """
                    {
                        "scheduledDate": "%s",
                        "shiftId": "%s",
                        "orderedScheduleIds": []
                    }
                    """.formatted(date, shiftPlant2.getId());

            SessionHolder session = login(plannerPlant2Username);
            postWithAuth("/api/v1/planning/workstations/" + wsPlant4Torno.getId() + "/queue/reorder", payload, session)
                    .andExpect(status().isForbidden())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }

        @Test
        @DisplayName("47. Empty queue with empty list [] is valid no-op (200 OK)")
        void reorderEmptyQueueWithEmptyList_returns200() throws Exception {
            LocalDate date = LocalDate.now().plusDays(9);
            String payload = """
                    {
                        "scheduledDate": "%s",
                        "shiftId": "%s",
                        "orderedScheduleIds": []
                    }
                    """.formatted(date, shiftPlant2.getId());

            SessionHolder session = login(plannerPlant2Username);
            postWithAuth("/api/v1/planning/workstations/" + wsPlant2Torno.getId() + "/queue/reorder", payload, session)
                    .andExpect(status().isOk());
        }

        @Test
        @DisplayName("48. Duplicate IDs returns 422 INVALID_QUEUE_ORDER")
        void reorderDuplicateIds_returns422() throws Exception {
            Operation op1 = createReadyOperation(plant2, "RO-48-" + suffix, capTorno);
            LocalDate date = LocalDate.now().plusDays(5);
            OperationSchedule s1 = planningService.scheduleOperation(new ScheduleOperationCommand(
                    op1.getId(), wsPlant2Torno.getId(), shiftPlant2.getId(), date, 1, plannerPlant2UserId
            ));

            String payload = """
                    {
                        "scheduledDate": "%s",
                        "shiftId": "%s",
                        "orderedScheduleIds": ["%s", "%s"]
                    }
                    """.formatted(date, shiftPlant2.getId(), s1.getId(), s1.getId());

            SessionHolder session = login(plannerPlant2Username);
            postWithAuth("/api/v1/planning/workstations/" + wsPlant2Torno.getId() + "/queue/reorder", payload, session)
                    .andExpect(status().isUnprocessableEntity())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("INVALID_QUEUE_ORDER"));
        }

        @Test
        @DisplayName("49. Incomplete IDs returns 422 INVALID_QUEUE_ORDER")
        void reorderIncompleteIds_returns422() throws Exception {
            Operation op1 = createReadyOperation(plant2, "RO-49A-" + suffix, capTorno);
            Operation op2 = createReadyOperation(plant2, "RO-49B-" + suffix, capTorno);
            LocalDate date = LocalDate.now().plusDays(6);

            OperationSchedule s1 = planningService.scheduleOperation(new ScheduleOperationCommand(
                    op1.getId(), wsPlant2Torno.getId(), shiftPlant2.getId(), date, 1, plannerPlant2UserId
            ));
            OperationSchedule s2 = planningService.scheduleOperation(new ScheduleOperationCommand(
                    op2.getId(), wsPlant2Torno.getId(), shiftPlant2.getId(), date, 2, plannerPlant2UserId
            ));

            // Send only s1
            String payload = """
                    {
                        "scheduledDate": "%s",
                        "shiftId": "%s",
                        "orderedScheduleIds": ["%s"]
                    }
                    """.formatted(date, shiftPlant2.getId(), s1.getId());

            SessionHolder session = login(plannerPlant2Username);
            postWithAuth("/api/v1/planning/workstations/" + wsPlant2Torno.getId() + "/queue/reorder", payload, session)
                    .andExpect(status().isUnprocessableEntity())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("INVALID_QUEUE_ORDER"));
        }

        @Test
        @DisplayName("50. Missing CSRF on reorder returns 403 Forbidden")
        void reorderNoCsrf_returns403() throws Exception {
            LocalDate date = LocalDate.now().plusDays(4);
            String payload = """
                    {
                        "scheduledDate": "%s",
                        "shiftId": "%s",
                        "orderedScheduleIds": []
                    }
                    """.formatted(date, shiftPlant2.getId());

            SessionHolder session = login(plannerPlant2Username);
            postWithoutCsrf("/api/v1/planning/workstations/" + wsPlant2Torno.getId() + "/queue/reorder", payload, session)
                    .andExpect(status().isForbidden());
        }
    }

    // =========================================================================
    // 8. Problem Detail Verification (Section 38)
    // =========================================================================
    @Nested
    @DisplayName("8. ProblemDetail Mappings")
    class ProblemDetailMappings {

        @Test
        @DisplayName("400 VALIDATION_ERROR on missing required body fields")
        void validationError_returns400() throws Exception {
            Operation op = createReadyOperation(plant2, "PD-400-" + suffix, capTorno);
            String invalidPayload = "{}"; // Missing workstationId, shiftId, scheduledDate

            SessionHolder session = login(plannerPlant2Username);
            postWithAuth("/api/v1/planning/operations/" + op.getId() + "/schedule", invalidPayload, session)
                    .andExpect(status().isBadRequest())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                    .andExpect(jsonPath("$.fieldErrors").isArray());
        }

        @Test
        @DisplayName("404 RESOURCE_NOT_FOUND when entity does not exist")
        void resourceNotFound_returns404() throws Exception {
            UUID nonExistentOpId = UUID.randomUUID();
            SessionHolder session = login(plannerPlant2Username);
            getWithAuth("/api/v1/planning/operations/" + nonExistentOpId + "/schedules", session)
                    .andExpect(status().isNotFound())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
        }

        @Test
        @DisplayName("422 INVALID_PLANNING_DATE when scheduledDate is in the past")
        void pastDate_returns422() throws Exception {
            Operation op = createReadyOperation(plant2, "PD-DATE-" + suffix, capTorno);
            LocalDate pastDate = LocalDate.now().minusDays(1);
            String payload = """
                    {
                        "workstationId": "%s",
                        "shiftId": "%s",
                        "scheduledDate": "%s",
                        "queuePosition": 1
                    }
                    """.formatted(wsPlant2Torno.getId(), shiftPlant2.getId(), pastDate);

            SessionHolder session = login(plannerPlant2Username);
            postWithAuth("/api/v1/planning/operations/" + op.getId() + "/schedule", payload, session)
                    .andExpect(status().isUnprocessableEntity())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("INVALID_PLANNING_DATE"));
        }

        @Test
        @DisplayName("422 INVALID_QUEUE_POSITION when queuePosition is out of bounds")
        void invalidQueuePosition_returns422() throws Exception {
            Operation op = createReadyOperation(plant2, "PD-POS-" + suffix, capTorno);
            LocalDate date = LocalDate.now().plusDays(7);
            // Empty queue, requesting position 99
            String payload = """
                    {
                        "workstationId": "%s",
                        "shiftId": "%s",
                        "scheduledDate": "%s",
                        "queuePosition": 99
                    }
                    """.formatted(wsPlant2Torno.getId(), shiftPlant2.getId(), date);

            SessionHolder session = login(plannerPlant2Username);
            postWithAuth("/api/v1/planning/operations/" + op.getId() + "/schedule", payload, session)
                    .andExpect(status().isUnprocessableEntity())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("INVALID_QUEUE_POSITION"));
        }

        @Test
        @DisplayName("422 INCOMPATIBLE_WORKSTATION with sanitized technical capability message")
        void incompatibleWorkstation_returns422Sanitized() throws Exception {
            Operation op = createReadyOperation(plant2, "PD-INCOMP-" + suffix, capTorno);
            LocalDate date = LocalDate.now().plusDays(1);
            // wsIncompatible lacks Torno capability
            String payload = """
                    {
                        "workstationId": "%s",
                        "shiftId": "%s",
                        "scheduledDate": "%s",
                        "queuePosition": 1
                    }
                    """.formatted(wsIncompatible.getId(), shiftPlant2.getId(), date);

            SessionHolder session = login(plannerPlant2Username);
            postWithAuth("/api/v1/planning/operations/" + op.getId() + "/schedule", payload, session)
                    .andExpect(status().isUnprocessableEntity())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("INCOMPATIBLE_WORKSTATION"))
                    .andExpect(jsonPath("$.detail").value("Workstation does not possess all required capabilities for this operation"));
        }

        @Test
        @DisplayName("422 INVALID_SHIFT when shift is inactive")
        void invalidShift_returns422() throws Exception {
            Operation op = createReadyOperation(plant2, "PD-SHF-" + suffix, capTorno);
            LocalDate date = LocalDate.now().plusDays(1);
            Shift inactiveShift = shiftRepository.save(new Shift(
                    UUID.randomUUID(), company, "SH-INACT-" + suffix, "Turno Inactivo",
                    LocalTime.of(7, 0), LocalTime.of(15, 0), false, Instant.now()
            ));
            String payload = """
                    {
                        "workstationId": "%s",
                        "shiftId": "%s",
                        "scheduledDate": "%s",
                        "queuePosition": 1
                    }
                    """.formatted(wsPlant2Torno.getId(), inactiveShift.getId(), date);

            SessionHolder session = login(plannerPlant2Username);
            postWithAuth("/api/v1/planning/operations/" + op.getId() + "/schedule", payload, session)
                    .andExpect(status().isUnprocessableEntity())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("INVALID_SHIFT"));
        }

        @Test
        @DisplayName("422 ORGANIZATIONAL_INCONSISTENCY when shift belongs to another company")
        void shiftOtherCompany_returns422() throws Exception {
            Operation op = createReadyOperation(plant2, "PD-SHFCMP-" + suffix, capTorno);
            LocalDate date = LocalDate.now().plusDays(1);
            String payload = """
                    {
                        "workstationId": "%s",
                        "shiftId": "%s",
                        "scheduledDate": "%s",
                        "queuePosition": 1
                    }
                    """.formatted(wsPlant2Torno.getId(), shiftOtherCompany.getId(), date);

            SessionHolder session = login(plannerPlant2Username);
            postWithAuth("/api/v1/planning/operations/" + op.getId() + "/schedule", payload, session)
                    .andExpect(status().isUnprocessableEntity())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("ORGANIZATIONAL_INCONSISTENCY"));
        }

        @Test
        @DisplayName("Shift Catalog endpoint returns active shifts for plant's company")
        void shiftCatalog_returnsActiveShifts() throws Exception {
            SessionHolder session = login(plannerPlant2Username);
            getWithAuth("/api/v1/planning/shifts?plantId=" + plant2.getId(), session)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$").isArray())
                    .andExpect(jsonPath("$[0].code").value("SH-01-" + suffix));
        }

        @Test
        @DisplayName("Explicit HP Priority ordering: CRITICAL -> HIGH -> NORMAL -> LOW")
        void hpPriorityOrdering_criticalHighNormalLow() throws Exception {
            LocalDate sharedReqDate = LocalDate.now().plusDays(20);
            // Create in reverse/mixed order to verify deterministic sorting in DB query
            Operation opLow = createReadyOperationWithPriority(plant2, "LOW-" + suffix, capTorno, HpPriority.LOW, sharedReqDate, "HP-PRIO-D-" + suffix);
            Operation opNormal = createReadyOperationWithPriority(plant2, "NORM-" + suffix, capTorno, HpPriority.NORMAL, sharedReqDate, "HP-PRIO-C-" + suffix);
            Operation opCritical = createReadyOperationWithPriority(plant2, "CRIT-" + suffix, capTorno, HpPriority.CRITICAL, sharedReqDate, "HP-PRIO-A-" + suffix);
            Operation opHigh = createReadyOperationWithPriority(plant2, "HIGH-" + suffix, capTorno, HpPriority.HIGH, sharedReqDate, "HP-PRIO-B-" + suffix);

            SessionHolder session = login(plannerPlant2Username);
            var result = getWithAuth("/api/v1/planning/ready-operations?plantId=" + plant2.getId(), session)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$").isArray())
                    .andReturn();

            String json = result.getResponse().getContentAsString();
            List<String> opIds = com.jayway.jsonpath.JsonPath.read(json, "$[*].operationId");
            int idxCrit = opIds.indexOf(opCritical.getId().toString());
            int idxHigh = opIds.indexOf(opHigh.getId().toString());
            int idxNorm = opIds.indexOf(opNormal.getId().toString());
            int idxLow = opIds.indexOf(opLow.getId().toString());

            assertThat(idxCrit).isGreaterThanOrEqualTo(0);
            assertThat(idxHigh).isGreaterThanOrEqualTo(0);
            assertThat(idxNorm).isGreaterThanOrEqualTo(0);
            assertThat(idxLow).isGreaterThanOrEqualTo(0);

            assertThat(idxCrit).isLessThan(idxHigh);
            assertThat(idxHigh).isLessThan(idxNorm);
            assertThat(idxNorm).isLessThan(idxLow);
        }

        @Test
        @DisplayName("A. Plants belonging to same Company return same active Company shifts")
        void sameCompanyPlants_returnSameShifts() throws Exception {
            SessionHolder sessionP2 = login(plannerPlant2Username);
            SessionHolder sessionP4 = login(plannerPlant4Username);

            var resP2 = getWithAuth("/api/v1/planning/shifts?plantId=" + plant2.getId(), sessionP2)
                    .andExpect(status().isOk())
                    .andReturn();
            var resP4 = getWithAuth("/api/v1/planning/shifts?plantId=" + plant4.getId(), sessionP4)
                    .andExpect(status().isOk())
                    .andReturn();

            String jsonP2 = resP2.getResponse().getContentAsString();
            String jsonP4 = resP4.getResponse().getContentAsString();

            List<String> codesP2 = com.jayway.jsonpath.JsonPath.read(jsonP2, "$[*].code");
            List<String> codesP4 = com.jayway.jsonpath.JsonPath.read(jsonP4, "$[*].code");

            assertThat(codesP2).isNotEmpty();
            assertThat(codesP2).isEqualTo(codesP4);
            assertThat(codesP2).contains("SH-01-" + suffix);
        }

        @Test
        @DisplayName("B. Plant of another Company returns only its own active shifts and does not leak original Company shifts")
        void otherCompanyPlant_doesNotLeakShifts() throws Exception {
            SessionHolder sessionOther = login(plannerOtherCompanyUsername);
            var resOther = getWithAuth("/api/v1/planning/shifts?plantId=" + plantOtherCompany.getId(), sessionOther)
                    .andExpect(status().isOk())
                    .andReturn();

            String jsonOther = resOther.getResponse().getContentAsString();
            List<String> codesOther = com.jayway.jsonpath.JsonPath.read(jsonOther, "$[*].code");

            assertThat(codesOther).contains("SH-OTH-" + suffix);
            assertThat(codesOther).doesNotContain("SH-01-" + suffix);
        }

        @Test
        @DisplayName("C. User with AREA-only scope returns 403 ACCESS_DENIED for planning shifts catalog")
        void areaOnlyScope_shiftsCatalog_returns403() throws Exception {
            SessionHolder sessionArea = login(plannerArea2Username);
            getWithAuth("/api/v1/planning/shifts?plantId=" + plant2.getId(), sessionArea)
                    .andExpect(status().isForbidden())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }

        @Test
        @DisplayName("D. Plant outside user scope returns 403 ACCESS_DENIED before returning shifts")
        void plantOutsideScope_shiftsCatalog_returns403() throws Exception {
            SessionHolder sessionP2 = login(plannerPlant2Username);
            getWithAuth("/api/v1/planning/shifts?plantId=" + plant4.getId(), sessionP2)
                    .andExpect(status().isForbidden())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }
    }
}
