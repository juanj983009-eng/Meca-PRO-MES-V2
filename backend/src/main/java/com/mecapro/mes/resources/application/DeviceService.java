package com.mecapro.mes.resources.application;

import com.mecapro.mes.audit.application.AuditMetadata;
import com.mecapro.mes.audit.application.AuditService;
import com.mecapro.mes.audit.domain.AuditAction;
import com.mecapro.mes.identity.application.AppUserDetails;
import com.mecapro.mes.identity.application.IdentityAuthorizationService;
import com.mecapro.mes.identity.application.PolicyService;
import com.mecapro.mes.organization.domain.Company;
import com.mecapro.mes.organization.domain.Workstation;
import com.mecapro.mes.organization.infrastructure.CompanyRepository;
import com.mecapro.mes.organization.infrastructure.WorkstationRepository;
import com.mecapro.mes.resources.api.dto.AssignWorkstationRequest;
import com.mecapro.mes.resources.api.dto.CreateDeviceRequest;
import com.mecapro.mes.resources.api.dto.DeviceDetailDto;
import com.mecapro.mes.resources.api.dto.DeviceProvisionResponse;
import com.mecapro.mes.resources.api.dto.WorkstationSummaryDto;
import com.mecapro.mes.resources.domain.Device;
import com.mecapro.mes.resources.domain.DeviceAssignment;
import com.mecapro.mes.resources.domain.DeviceAssignmentDomainService;
import com.mecapro.mes.resources.domain.DeviceStatus;
import com.mecapro.mes.resources.domain.ConcurrentResourceMutationException;
import com.mecapro.mes.resources.domain.ResourceDomainException;
import com.mecapro.mes.resources.domain.ResourceInActiveExecutionException;
import com.mecapro.mes.resources.infrastructure.DeviceAssignmentRepository;
import com.mecapro.mes.resources.infrastructure.DeviceRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Service
@Transactional
public class DeviceService {

    private final DeviceRepository deviceRepository;
    private final DeviceAssignmentRepository deviceAssignmentRepository;
    private final WorkstationRepository workstationRepository;
    private final CompanyRepository companyRepository;
    private final DeviceAssignmentDomainService deviceAssignmentDomainService;
    private final DeviceTokenService deviceTokenService;
    private final PolicyService policyService;
    private final ActiveExecutionResourceGuard activeExecutionResourceGuard;
    private final AuditService auditService;
    private final IdentityAuthorizationService identityAuthorizationService;

    public DeviceService(
            DeviceRepository deviceRepository,
            DeviceAssignmentRepository deviceAssignmentRepository,
            WorkstationRepository workstationRepository,
            CompanyRepository companyRepository,
            DeviceAssignmentDomainService deviceAssignmentDomainService,
            DeviceTokenService deviceTokenService,
            PolicyService policyService,
            ActiveExecutionResourceGuard activeExecutionResourceGuard,
            AuditService auditService,
            IdentityAuthorizationService identityAuthorizationService) {
        this.deviceRepository = deviceRepository;
        this.deviceAssignmentRepository = deviceAssignmentRepository;
        this.workstationRepository = workstationRepository;
        this.companyRepository = companyRepository;
        this.deviceAssignmentDomainService = deviceAssignmentDomainService;
        this.deviceTokenService = deviceTokenService;
        this.policyService = policyService;
        this.activeExecutionResourceGuard = activeExecutionResourceGuard;
        this.auditService = auditService;
        this.identityAuthorizationService = identityAuthorizationService;
    }

    @Transactional(readOnly = true)
    public List<DeviceDetailDto> listDevices(Authentication auth) {
        Set<UUID> allowedAreaIds = policyService.getAllowedAreaIds(auth);
        List<Device> allDevices = deviceRepository.findAll();
        List<DeviceDetailDto> result = new ArrayList<>();

        for (Device device : allDevices) {
            Optional<DeviceAssignment> optAssignment = deviceAssignmentRepository
                .findByDeviceIdAndValidToIsNull(device.getId());

            if (optAssignment.isPresent()) {
                UUID areaId = optAssignment.get().getWorkstation().getArea().getId();
                if (allowedAreaIds.contains(areaId)) {
                    result.add(toDetailDto(device, optAssignment.get()));
                }
            } else if (policyService.isStrictCompanyScope(auth, device.getCompany().getId())) {
                result.add(toDetailDto(device, null));
            }
        }
        return result;
    }

    public DeviceDetailDto createDevice(Authentication auth, CreateDeviceRequest request) {
        if (!policyService.isStrictCompanyScope(auth, request.companyId())) {
            throw new AccessDeniedException(
                "Access denied: creating an unassigned device requires COMPANY scope for " + request.companyId()
            );
        }
        Company company = companyRepository.findById(request.companyId())
            .orElseThrow(() -> new NoSuchElementException("Company not found: " + request.companyId()));

        if (deviceRepository.findByCompanyIdAndCode(company.getId(), request.code()).isPresent()) {
            throw new ResourceDomainException("Device code already exists in company: " + request.code());
        }

        Instant now = Instant.now();
        Device device = new Device(
            UUID.randomUUID(),
            company,
            request.code(),
            request.name(),
            request.deviceType(),
            DeviceStatus.ACTIVE,
            null,
            null,
            now,
            now
        );
        return toDetailDto(deviceRepository.save(device));
    }

    public DeviceDetailDto assignWorkstation(Authentication auth, UUID deviceId, AssignWorkstationRequest request) {
        UUID targetWsId = request.workstationId();

        // 1. Resolver estación origen previa al lock
        Optional<DeviceAssignment> optCurrentAssignment = deviceAssignmentRepository
            .findByDeviceIdAndValidToIsNull(deviceId);

        UUID sourceWsId = optCurrentAssignment.map(a -> a.getWorkstation().getId()).orElse(null);

        // 2. Lock de workstations en orden determinista de UUID
        if (sourceWsId != null) {
            if (sourceWsId.equals(targetWsId)) {
                workstationRepository.findByIdForUpdate(sourceWsId);
            } else {
                UUID first = sourceWsId.compareTo(targetWsId) < 0 ? sourceWsId : targetWsId;
                UUID second = sourceWsId.compareTo(targetWsId) < 0 ? targetWsId : sourceWsId;
                workstationRepository.findByIdForUpdate(first);
                workstationRepository.findByIdForUpdate(second);
            }
        } else {
            workstationRepository.findByIdForUpdate(targetWsId);
        }

        // 3. Lock Device pesimista
        Device device = deviceRepository.findByIdForUpdate(deviceId)
            .orElseThrow(() -> new NoSuchElementException("Device not found: " + deviceId));

        // 4. Releer asignación activa post-lock y revalidar empresa, origen/sin-asignar y destino antes de exponer conflicto
        optCurrentAssignment = deviceAssignmentRepository
            .findByDeviceIdAndValidToIsNull(deviceId);

        Workstation workstation = workstationRepository.findById(targetWsId)
            .orElseThrow(() -> new NoSuchElementException("Workstation not found: " + targetWsId));

        UUID deviceCompanyId = device.getCompany().getId();
        UUID targetCompanyId = workstation.getArea().getPlant().getCompany().getId();
        if (!Objects.equals(deviceCompanyId, targetCompanyId)) {
            throw new AccessDeniedException(
                "Access denied: device and target workstation belong to different companies"
            );
        }

        if (optCurrentAssignment.isPresent()) {
            UUID sourceAreaId = optCurrentAssignment.get().getWorkstation().getArea().getId();
            if (!policyService.isAreaInScope(auth, sourceAreaId)) {
                throw new AccessDeniedException("Access denied: origin workstation area is out of user scope");
            }
        } else if (!policyService.isStrictCompanyScope(auth, deviceCompanyId)) {
            throw new AccessDeniedException(
                "Access denied: assigning an unassigned device requires COMPANY scope"
            );
        }

        if (!policyService.isAreaInScope(auth, workstation.getArea().getId())) {
            throw new AccessDeniedException("Access denied: workstation area is out of user scope");
        }

        // 5. Validar precondición de concurrencia sin exponer IDs
        UUID currentSourceWsId = optCurrentAssignment.map(a -> a.getWorkstation().getId()).orElse(null);
        if (!Objects.equals(sourceWsId, currentSourceWsId)) {
            throw new ConcurrentResourceMutationException(
                "Device assignment changed concurrently; please refresh and retry"
            );
        }

        // 6. Verificar guarda de ejecución activa
        if (activeExecutionResourceGuard.isDeviceInActiveExecution(deviceId)) {
            throw new ResourceInActiveExecutionException(
                "Device " + device.getCode() + " is currently in active execution and cannot be reassigned"
            );
        }

        String assignedBy = auth != null ? auth.getName() : "system";
        deviceAssignmentDomainService.reassignDevice(
            device,
            workstation,
            request.reason(),
            assignedBy,
            Instant.now()
        );

        AppUserDetails actor = identityAuthorizationService.requireActor(auth);
        auditService.record(
            device.getCompany().getId(),
            workstation.getArea().getPlant().getId(),
            actor.getId(),
            actor.getUsername(),
            AuditAction.DEVICE_ASSIGNED,
            "DEVICE",
            device.getId(),
            AuditMetadata.forDeviceAssigned(device.getCode(), workstation.getCode())
        );

        return toDetailDto(device);
    }

    public DeviceProvisionResponse provisionDevice(Authentication auth, UUID deviceId) {
        assertDeviceCredentialAuthorized(auth, deviceId);
        DeviceProvisionResponse response = deviceTokenService.provisionToken(deviceId);
        Device device = assertDeviceCredentialAuthorized(auth, deviceId);
        recordDeviceCredentialAudit(auth, device, AuditAction.DEVICE_PROVISIONED);
        return response;
    }

    public DeviceProvisionResponse rotateToken(Authentication auth, UUID deviceId) {
        assertDeviceCredentialAuthorized(auth, deviceId);
        DeviceProvisionResponse response = deviceTokenService.rotateToken(deviceId);
        Device device = assertDeviceCredentialAuthorized(auth, deviceId);
        recordDeviceCredentialAudit(auth, device, AuditAction.DEVICE_TOKEN_ROTATED);
        return response;
    }

    public void revokeToken(Authentication auth, UUID deviceId) {
        assertDeviceCredentialAuthorized(auth, deviceId);
        deviceTokenService.revokeToken(deviceId);
        Device device = assertDeviceCredentialAuthorized(auth, deviceId);
        recordDeviceCredentialAudit(auth, device, AuditAction.DEVICE_TOKEN_REVOKED);
    }

    private Device assertDeviceCredentialAuthorized(Authentication auth, UUID deviceId) {
        Device device = deviceRepository.findById(deviceId)
            .orElseThrow(() -> new NoSuchElementException("Device not found: " + deviceId));
        Optional<DeviceAssignment> optAssignment = deviceAssignmentRepository
            .findByDeviceIdAndValidToIsNull(deviceId);

        if (optAssignment.isPresent()) {
            UUID areaId = optAssignment.get().getWorkstation().getArea().getId();
            if (!policyService.isAreaInScope(auth, areaId)) {
                throw new AccessDeniedException("Access denied: device " + deviceId + " is out of user scope");
            }
        } else if (!policyService.isStrictCompanyScope(auth, device.getCompany().getId())) {
            throw new AccessDeniedException(
                "Access denied: managing an unassigned device requires COMPANY scope"
            );
        }
        return device;
    }

    private void recordDeviceCredentialAudit(Authentication auth, Device device, AuditAction action) {
        AppUserDetails actor = identityAuthorizationService.requireActor(auth);
        UUID plantId = deviceAssignmentRepository.findByDeviceIdAndValidToIsNull(device.getId())
            .map(a -> a.getWorkstation().getArea().getPlant().getId())
            .orElse(null);
        auditService.record(
            device.getCompany().getId(),
            plantId,
            actor.getId(),
            actor.getUsername(),
            action,
            "DEVICE",
            device.getId(),
            AuditMetadata.forDeviceCredential(device.getCode())
        );
    }

    private DeviceDetailDto toDetailDto(Device device) {
        Optional<DeviceAssignment> optAssignment = deviceAssignmentRepository
            .findByDeviceIdAndValidToIsNull(device.getId());
        return toDetailDto(device, optAssignment.orElse(null));
    }

    private DeviceDetailDto toDetailDto(Device device, DeviceAssignment assignment) {
        WorkstationSummaryDto workstationSummary = assignment != null
            ? new WorkstationSummaryDto(
                assignment.getWorkstation().getId(),
                assignment.getWorkstation().getCode(),
                assignment.getWorkstation().getName()
            )
            : null;

        return new DeviceDetailDto(
            device.getId(),
            device.getCompany().getId(),
            device.getCode(),
            device.getName(),
            device.getDeviceType(),
            device.getStatus(),
            device.getTokenHash() != null,
            workstationSummary
        );
    }
}
