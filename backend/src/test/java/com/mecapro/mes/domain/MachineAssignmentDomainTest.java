package com.mecapro.mes.domain;

import com.mecapro.mes.identity.domain.ScopeType;
import com.mecapro.mes.identity.domain.User;
import com.mecapro.mes.identity.domain.UserScope;
import com.mecapro.mes.identity.domain.UserStatus;
import com.mecapro.mes.organization.domain.Area;
import com.mecapro.mes.organization.domain.AreaStatus;
import com.mecapro.mes.organization.domain.AreaType;
import com.mecapro.mes.organization.domain.Company;
import com.mecapro.mes.organization.domain.Plant;
import com.mecapro.mes.organization.domain.PlantStatus;
import com.mecapro.mes.organization.domain.Workstation;
import com.mecapro.mes.organization.domain.WorkstationStatus;
import com.mecapro.mes.organization.domain.WorkstationType;
import com.mecapro.mes.resources.domain.Device;
import com.mecapro.mes.resources.domain.DeviceAssignment;
import com.mecapro.mes.resources.domain.DeviceStatus;
import com.mecapro.mes.resources.domain.DeviceType;
import com.mecapro.mes.resources.domain.Machine;
import com.mecapro.mes.resources.domain.MachineAssignment;
import com.mecapro.mes.resources.domain.OperationalStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Task 3 - Domain Unit Tests")
class MachineAssignmentDomainTest {

    private final Instant now = Instant.now();

    private Company createCompany() {
        return new Company(UUID.randomUUID(), "CMP-01", "Meca-PRO S.A.", "TAX-123", true, now, now);
    }

    private Plant createPlant(Company company) {
        return new Plant(UUID.randomUUID(), company, "PL-01", "Planta Principal", "Desc", "Dir 1", PlantStatus.ACTIVA, now, now);
    }

    private Area createArea(Plant plant) {
        return new Area(UUID.randomUUID(), plant, "AR-01", "Area Mecanizado", AreaType.MECANIZADO, AreaStatus.ACTIVA, now, now);
    }

    private Workstation createWorkstation(Area area) {
        return new Workstation(UUID.randomUUID(), area, "WS-01", "Puesto Torno CNC",
                WorkstationType.MAQUINA_CNC, WorkstationStatus.ACTIVA, now, now);
    }

    private Machine createMachine(Company company) {
        return new Machine(UUID.randomUUID(), company, "MC-01", "Haas ST-20", "CNC",
                "Haas", "ST-20", "SN-999", OperationalStatus.OPERATIVA, true, now, now);
    }

    private Device createDevice(Company company) {
        return new Device(UUID.randomUUID(), company, "DEV-01", "Tablet Operario 1",
                DeviceType.TABLET, DeviceStatus.ACTIVE, "hash123", null, now, now);
    }

    private User createUser(Company company) {
        return new User(UUID.randomUUID(), company, null, "operario1", "hashpass",
                UserStatus.ACTIVE, now, now);
    }

    @Nested
    @DisplayName("MachineAssignment Invariants")
    class MachineAssignmentInvariants {

        @Test
        @DisplayName("create creates active assignment with validTo null")
        void createActiveAssignment() {
            Company company = createCompany();
            Workstation workstation = createWorkstation(createArea(createPlant(company)));
            Machine machine = createMachine(company);

            MachineAssignment assignment = MachineAssignment.create(machine, workstation, "Setup", "admin", now);

            assertThat(assignment.getId()).isNotNull();
            assertThat(assignment.getMachine()).isEqualTo(machine);
            assertThat(assignment.getWorkstation()).isEqualTo(workstation);
            assertThat(assignment.getValidFrom()).isEqualTo(now);
            assertThat(assignment.getValidTo()).isNull();
            assertThat(assignment.isActive()).isTrue();
            assertThat(assignment.getReason()).isEqualTo("Setup");
            assertThat(assignment.getAssignedBy()).isEqualTo("admin");
        }

        @Test
        @DisplayName("close sets validTo correctly")
        void closeActiveAssignment() {
            Company company = createCompany();
            Workstation workstation = createWorkstation(createArea(createPlant(company)));
            Machine machine = createMachine(company);

            MachineAssignment assignment = MachineAssignment.create(machine, workstation, "Setup", "admin", now);
            Instant closeTime = now.plusSeconds(3600);
            assignment.close(closeTime);

            assertThat(assignment.getValidTo()).isEqualTo(closeTime);
            assertThat(assignment.isActive()).isFalse();
        }

        @Test
        @DisplayName("close throws when closedAt is null")
        void closeWithNullThrows() {
            Company company = createCompany();
            Workstation workstation = createWorkstation(createArea(createPlant(company)));
            Machine machine = createMachine(company);

            MachineAssignment assignment = MachineAssignment.create(machine, workstation, "Setup", "admin", now);

            assertThatThrownBy(() -> assignment.close(null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("closedAt must not be null");
        }

        @Test
        @DisplayName("close throws when closedAt is before validFrom")
        void closeBeforeValidFromThrows() {
            Company company = createCompany();
            Workstation workstation = createWorkstation(createArea(createPlant(company)));
            Machine machine = createMachine(company);

            MachineAssignment assignment = MachineAssignment.create(machine, workstation, "Setup", "admin", now);
            Instant invalidClose = now.minusSeconds(10);

            assertThatThrownBy(() -> assignment.close(invalidClose))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("validTo cannot be before validFrom");
        }

        @Test
        @DisplayName("constructor rejects validTo before validFrom")
        void constructorRejectsInvalidDates() {
            Company company = createCompany();
            Workstation workstation = createWorkstation(createArea(createPlant(company)));
            Machine machine = createMachine(company);

            assertThatThrownBy(() -> new MachineAssignment(
                    UUID.randomUUID(), machine, workstation, now, now.minusSeconds(1), "reason", "admin", now
            )).isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("validTo cannot be before validFrom");
        }
    }

    @Nested
    @DisplayName("DeviceAssignment Invariants")
    class DeviceAssignmentInvariants {

        @Test
        @DisplayName("create creates active assignment with validTo null")
        void createActiveDeviceAssignment() {
            Company company = createCompany();
            Workstation workstation = createWorkstation(createArea(createPlant(company)));
            Device device = createDevice(company);

            DeviceAssignment assignment = DeviceAssignment.create(device, workstation, "Setup device", "admin", now);

            assertThat(assignment.getId()).isNotNull();
            assertThat(assignment.getDevice()).isEqualTo(device);
            assertThat(assignment.getWorkstation()).isEqualTo(workstation);
            assertThat(assignment.getValidFrom()).isEqualTo(now);
            assertThat(assignment.getValidTo()).isNull();
            assertThat(assignment.isActive()).isTrue();
        }

        @Test
        @DisplayName("close sets validTo and marks inactive")
        void closeActiveDeviceAssignment() {
            Company company = createCompany();
            Workstation workstation = createWorkstation(createArea(createPlant(company)));
            Device device = createDevice(company);

            DeviceAssignment assignment = DeviceAssignment.create(device, workstation, "Setup device", "admin", now);
            Instant closeTime = now.plusSeconds(1800);
            assignment.close(closeTime);

            assertThat(assignment.getValidTo()).isEqualTo(closeTime);
            assertThat(assignment.isActive()).isFalse();
        }

        @Test
        @DisplayName("constructor rejects validTo before validFrom")
        void constructorRejectsInvalidDates() {
            Company company = createCompany();
            Workstation workstation = createWorkstation(createArea(createPlant(company)));
            Device device = createDevice(company);

            assertThatThrownBy(() -> new DeviceAssignment(
                    UUID.randomUUID(), device, workstation, now, now.minusSeconds(5), "reason", "admin", now
            )).isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("validTo cannot be before validFrom");
        }
    }

    @Nested
    @DisplayName("Device Lifecycle")
    class DeviceLifecycle {

        @Test
        @DisplayName("revoke clears tokenHash and updates status to REVOKED")
        void revokeDevice() {
            Company company = createCompany();
            Device device = createDevice(company);

            Instant revokeTime = now.plusSeconds(60);
            device.revoke(revokeTime);

            assertThat(device.getTokenHash()).isNull();
            assertThat(device.getStatus()).isEqualTo(DeviceStatus.REVOKED);
            assertThat(device.getUpdatedAt()).isEqualTo(revokeTime);
        }

        @Test
        @DisplayName("provisionToken sets tokenHash and updates status to ACTIVE")
        void provisionToken() {
            Company company = createCompany();
            Device device = createDevice(company);
            device.revoke(now);

            Instant provTime = now.plusSeconds(120);
            device.provisionToken("newTokenHash321", provTime);

            assertThat(device.getTokenHash()).isEqualTo("newTokenHash321");
            assertThat(device.getStatus()).isEqualTo(DeviceStatus.ACTIVE);
            assertThat(device.getUpdatedAt()).isEqualTo(provTime);
        }
    }

    @Nested
    @DisplayName("UserScope Exclusivity Invariants")
    class UserScopeInvariants {

        @Test
        @DisplayName("ofCompany accepts valid company scope")
        void validCompanyScope() {
            Company company = createCompany();
            User user = createUser(company);

            UserScope scope = UserScope.ofCompany(user, company, now);

            assertThat(scope.getScopeType()).isEqualTo(ScopeType.COMPANY);
            assertThat(scope.getCompany()).isEqualTo(company);
            assertThat(scope.getPlant()).isNull();
            assertThat(scope.getArea()).isNull();
        }

        @Test
        @DisplayName("ofPlant accepts valid plant scope")
        void validPlantScope() {
            Company company = createCompany();
            Plant plant = createPlant(company);
            User user = createUser(company);

            UserScope scope = UserScope.ofPlant(user, plant, now);

            assertThat(scope.getScopeType()).isEqualTo(ScopeType.PLANT);
            assertThat(scope.getCompany()).isNull();
            assertThat(scope.getPlant()).isEqualTo(plant);
            assertThat(scope.getArea()).isNull();
        }

        @Test
        @DisplayName("ofArea accepts valid area scope")
        void validAreaScope() {
            Company company = createCompany();
            Plant plant = createPlant(company);
            Area area = createArea(plant);
            User user = createUser(company);

            UserScope scope = UserScope.ofArea(user, area, now);

            assertThat(scope.getScopeType()).isEqualTo(ScopeType.AREA);
            assertThat(scope.getCompany()).isNull();
            assertThat(scope.getPlant()).isNull();
            assertThat(scope.getArea()).isEqualTo(area);
        }

        @Test
        @DisplayName("UserScope constructor rejects invalid combination")
        void invalidScopeCombinationsThrow() {
            Company company = createCompany();
            Plant plant = createPlant(company);
            User user = createUser(company);

            // COMPANY scope with plant
            assertThatThrownBy(() -> new UserScope(
                    UUID.randomUUID(), user, ScopeType.COMPANY, company, plant, null, now
            )).isInstanceOf(IllegalArgumentException.class);

            // PLANT scope without plant
            assertThatThrownBy(() -> new UserScope(
                    UUID.randomUUID(), user, ScopeType.PLANT, null, null, null, now
            )).isInstanceOf(IllegalArgumentException.class);

            // AREA scope with company
            assertThatThrownBy(() -> new UserScope(
                    UUID.randomUUID(), user, ScopeType.AREA, company, null, null, now
            )).isInstanceOf(IllegalArgumentException.class);
        }
    }
}
