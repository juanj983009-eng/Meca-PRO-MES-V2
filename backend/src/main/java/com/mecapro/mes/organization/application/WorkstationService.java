package com.mecapro.mes.organization.application;

import com.mecapro.mes.audit.application.AuditMetadata;
import com.mecapro.mes.audit.application.AuditService;
import com.mecapro.mes.audit.domain.AuditAction;
import com.mecapro.mes.identity.application.AppUserDetails;
import com.mecapro.mes.identity.application.IdentityAuthorizationService;
import com.mecapro.mes.identity.application.PolicyService;
import com.mecapro.mes.organization.api.dto.CreateWorkstationRequest;
import com.mecapro.mes.organization.api.dto.WorkstationDto;
import com.mecapro.mes.organization.domain.Area;
import com.mecapro.mes.organization.domain.Workstation;
import com.mecapro.mes.organization.domain.WorkstationStatus;
import com.mecapro.mes.organization.infrastructure.AreaRepository;
import com.mecapro.mes.organization.infrastructure.WorkstationRepository;
import com.mecapro.mes.resources.domain.ResourceDomainException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;

@Service
@Transactional
public class WorkstationService {

    private final WorkstationRepository workstationRepository;
    private final AreaRepository areaRepository;
    private final PolicyService policyService;
    private final AuditService auditService;
    private final IdentityAuthorizationService identityAuthorizationService;

    public WorkstationService(
            WorkstationRepository workstationRepository,
            AreaRepository areaRepository,
            PolicyService policyService,
            AuditService auditService,
            IdentityAuthorizationService identityAuthorizationService) {
        this.workstationRepository = workstationRepository;
        this.areaRepository = areaRepository;
        this.policyService = policyService;
        this.auditService = auditService;
        this.identityAuthorizationService = identityAuthorizationService;
    }

    @Transactional(readOnly = true)
    public List<WorkstationDto> getWorkstationsByAreaId(Authentication auth, UUID areaId) {
        if (!areaRepository.existsById(areaId)) {
            throw new NoSuchElementException("Area not found: " + areaId);
        }

        if (!policyService.isAreaInScope(auth, areaId)) {
            throw new AccessDeniedException("Access denied: area " + areaId + " is out of user scope");
        }

        return workstationRepository.findByAreaId(areaId).stream()
            .map(this::toDto)
            .toList();
    }

    public WorkstationDto createWorkstation(Authentication auth, CreateWorkstationRequest request) {
        Area area = areaRepository.findById(request.areaId())
            .orElseThrow(() -> new NoSuchElementException("Area not found: " + request.areaId()));

        if (!policyService.isAreaInScope(auth, area.getId())) {
            throw new AccessDeniedException("Access denied: area " + area.getId() + " is out of user scope");
        }

        if (workstationRepository.findByAreaIdAndCode(area.getId(), request.code()).isPresent()) {
            throw new ResourceDomainException("Workstation code already exists in area: " + request.code());
        }

        Instant now = Instant.now();
        Workstation ws = new Workstation(
            UUID.randomUUID(),
            area,
            request.code(),
            request.name(),
            request.workstationType(),
            request.status() != null ? request.status() : WorkstationStatus.ACTIVA,
            now,
            now
        );
        Workstation saved = workstationRepository.save(ws);
        AppUserDetails actor = identityAuthorizationService.requireActor(auth);
        auditService.record(
            area.getPlant().getCompany().getId(),
            area.getPlant().getId(),
            actor.getId(),
            actor.getUsername(),
            AuditAction.WORKSTATION_CREATED,
            "WORKSTATION",
            saved.getId(),
            AuditMetadata.forResourceCode(saved.getCode())
        );
        return toDto(saved);
    }

    private WorkstationDto toDto(Workstation w) {
        return new WorkstationDto(
            w.getId(),
            w.getArea().getId(),
            w.getCode(),
            w.getName(),
            w.getWorkstationType(),
            w.getStatus()
        );
    }
}
