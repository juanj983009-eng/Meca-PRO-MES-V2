package com.mecapro.mes.resources.application;

import com.mecapro.mes.audit.application.AuditMetadata;
import com.mecapro.mes.audit.application.AuditService;
import com.mecapro.mes.audit.domain.AuditAction;
import com.mecapro.mes.identity.application.AppUserDetails;
import com.mecapro.mes.identity.application.IdentityAuthorizationService;
import com.mecapro.mes.identity.application.PolicyService;
import com.mecapro.mes.organization.domain.Workstation;
import com.mecapro.mes.organization.infrastructure.WorkstationRepository;
import com.mecapro.mes.resources.api.dto.AssignCapabilitiesRequest;
import com.mecapro.mes.resources.api.dto.CapabilityDto;
import com.mecapro.mes.resources.api.dto.ResourceCapabilitiesDto;
import com.mecapro.mes.resources.domain.Capability;
import com.mecapro.mes.resources.domain.Machine;
import com.mecapro.mes.resources.domain.MachineAssignment;
import com.mecapro.mes.resources.domain.ResourceDomainException;
import com.mecapro.mes.resources.infrastructure.CapabilityRepository;
import com.mecapro.mes.resources.infrastructure.MachineAssignmentRepository;
import com.mecapro.mes.resources.infrastructure.MachineRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Service
public class CapabilityAdminService {

    private static final int MAX_LOCK_RETRY_ATTEMPTS = 3;

    private final CapabilityRepository capabilityRepository;
    private final MachineRepository machineRepository;
    private final MachineAssignmentRepository machineAssignmentRepository;
    private final WorkstationRepository workstationRepository;
    private final PolicyService policyService;
    private final IdentityAuthorizationService identityAuthorizationService;
    private final AuditService auditService;
    private final TransactionTemplate transactionTemplate;

    public CapabilityAdminService(
            CapabilityRepository capabilityRepository,
            MachineRepository machineRepository,
            MachineAssignmentRepository machineAssignmentRepository,
            WorkstationRepository workstationRepository,
            PolicyService policyService,
            IdentityAuthorizationService identityAuthorizationService,
            AuditService auditService,
            PlatformTransactionManager transactionManager) {
        this.capabilityRepository = capabilityRepository;
        this.machineRepository = machineRepository;
        this.machineAssignmentRepository = machineAssignmentRepository;
        this.workstationRepository = workstationRepository;
        this.policyService = policyService;
        this.identityAuthorizationService = identityAuthorizationService;
        this.auditService = auditService;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
        this.transactionTemplate.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRED);
    }

    @Transactional(readOnly = true)
    public List<CapabilityDto> listCapabilities() {
        return capabilityRepository.findAllByOrderByCodeAsc().stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional(propagation = Propagation.NEVER)
    public ResourceCapabilitiesDto assignMachineCapabilities(
            Authentication auth, UUID machineId, AssignCapabilitiesRequest request) {
        for (int attempt = 1; attempt <= MAX_LOCK_RETRY_ATTEMPTS; attempt++) {
            try {
                return transactionTemplate.execute(
                        status -> assignMachineCapabilitiesAttempt(auth, machineId, request));
            } catch (AssignmentChangedDuringLockException ex) {
                if (attempt == MAX_LOCK_RETRY_ATTEMPTS) {
                    throw new ResourceDomainException(
                            "Machine assignment changed concurrently during capability update; please retry");
                }
            }
        }
        throw new ResourceDomainException("Machine assignment changed concurrently; please retry");
    }

    private ResourceCapabilitiesDto assignMachineCapabilitiesAttempt(
            Authentication auth, UUID machineId, AssignCapabilitiesRequest request) {
        Optional<MachineAssignment> preLockAssignment = machineAssignmentRepository
                .findByMachineIdAndValidToIsNull(machineId);
        UUID preWsId = preLockAssignment.map(a -> a.getWorkstation().getId()).orElse(null);
        if (preWsId != null) {
            workstationRepository.findByIdForUpdate(preWsId);
        }

        Machine machine = machineRepository.findByIdForUpdate(machineId)
                .orElseThrow(() -> new NoSuchElementException("Machine not found: " + machineId));

        Optional<MachineAssignment> postLockAssignment = machineAssignmentRepository
                .findByMachineIdAndValidToIsNull(machineId);
        UUID postWsId = postLockAssignment.map(a -> a.getWorkstation().getId()).orElse(null);

        // If a concurrent transfer changed the machine's station before we acquired Machine lock,
        // roll back and retry so Workstation -> Machine lock ordering is preserved on the current station.
        if (!Objects.equals(preWsId, postWsId)) {
            throw new AssignmentChangedDuringLockException();
        }

        UUID plantId = null;
        if (postLockAssignment.isPresent()) {
            Workstation ws = postLockAssignment.get().getWorkstation();
            if (!policyService.isAreaInScope(auth, ws.getArea().getId())) {
                throw new AccessDeniedException("Access denied: machine location is out of user scope");
            }
            plantId = ws.getArea().getPlant().getId();
        } else if (!policyService.isStrictCompanyScope(auth, machine.getCompany().getId())) {
            throw new AccessDeniedException("Access denied: machine is out of user scope");
        }

        Set<Capability> resolved = resolveCapabilities(request.capabilityCodes());
        machine.getCapabilities().clear();
        machine.getCapabilities().addAll(resolved);
        machineRepository.save(machine);

        List<String> sortedCodes = resolved.stream().map(Capability::getCode).sorted().toList();
        AppUserDetails actor = identityAuthorizationService.requireActor(auth);
        auditService.record(
                machine.getCompany().getId(),
                plantId,
                actor.getId(),
                actor.getUsername(),
                AuditAction.MACHINE_CAPABILITIES_UPDATED,
                "MACHINE",
                machine.getId(),
                AuditMetadata.forCapabilityAssigned("MACHINE", machine.getCode(), sortedCodes)
        );
        return new ResourceCapabilitiesDto(machine.getId(), machine.getCode(), sortedCodes);
    }

    @Transactional(readOnly = true)
    public ResourceCapabilitiesDto getWorkstationCapabilities(Authentication auth, UUID workstationId) {
        Workstation workstation = workstationRepository.findById(workstationId)
                .orElseThrow(() -> new NoSuchElementException("Workstation not found: " + workstationId));

        if (!policyService.isAreaInScope(auth, workstation.getArea().getId())) {
            throw new AccessDeniedException("Access denied: workstation is out of user scope");
        }

        List<String> sortedCodes = workstation.getCapabilities().stream()
                .map(Capability::getCode)
                .sorted()
                .toList();
        return new ResourceCapabilitiesDto(workstation.getId(), workstation.getCode(), sortedCodes);
    }

    @Transactional
    public ResourceCapabilitiesDto assignWorkstationCapabilities(
            Authentication auth, UUID workstationId, AssignCapabilitiesRequest request) {
        Workstation workstation = workstationRepository.findByIdForUpdate(workstationId)
                .orElseThrow(() -> new NoSuchElementException("Workstation not found: " + workstationId));

        if (!policyService.isAreaInScope(auth, workstation.getArea().getId())) {
            throw new AccessDeniedException("Access denied: workstation is out of user scope");
        }

        Set<Capability> resolved = resolveCapabilities(request.capabilityCodes());
        workstation.getCapabilities().clear();
        workstation.getCapabilities().addAll(resolved);
        workstationRepository.save(workstation);

        List<String> sortedCodes = resolved.stream().map(Capability::getCode).sorted().toList();
        AppUserDetails actor = identityAuthorizationService.requireActor(auth);
        auditService.record(
                workstation.getArea().getPlant().getCompany().getId(),
                workstation.getArea().getPlant().getId(),
                actor.getId(),
                actor.getUsername(),
                AuditAction.WORKSTATION_CAPABILITIES_UPDATED,
                "WORKSTATION",
                workstation.getId(),
                AuditMetadata.forCapabilityAssigned("WORKSTATION", workstation.getCode(), sortedCodes)
        );
        return new ResourceCapabilitiesDto(workstation.getId(), workstation.getCode(), sortedCodes);
    }

    private Set<Capability> resolveCapabilities(List<String> codes) {
        Set<Capability> result = new LinkedHashSet<>();
        List<String> missing = new ArrayList<>();
        for (String rawCode : codes) {
            if (rawCode == null || rawCode.isBlank()) {
                continue;
            }
            String trimmed = rawCode.trim();
            capabilityRepository.findByCode(trimmed)
                    .ifPresentOrElse(result::add, () -> missing.add(trimmed));
        }
        if (!missing.isEmpty()) {
            throw new ResourceDomainException("Unknown capability codes: " + String.join(", ", missing));
        }
        return result;
    }

    private CapabilityDto toDto(Capability c) {
        return new CapabilityDto(c.getId(), c.getCode(), c.getName(), c.getDescription());
    }

    private static final class AssignmentChangedDuringLockException extends RuntimeException {
    }
}
