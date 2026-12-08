package com.mecapro.mes.organization.application;

import com.mecapro.mes.audit.application.AuditMetadata;
import com.mecapro.mes.audit.application.AuditService;
import com.mecapro.mes.audit.domain.AuditAction;
import com.mecapro.mes.identity.application.AppUserDetails;
import com.mecapro.mes.identity.application.IdentityAuthorizationService;
import com.mecapro.mes.identity.application.PolicyService;
import com.mecapro.mes.organization.api.dto.CreateShiftRequest;
import com.mecapro.mes.organization.api.dto.ShiftDto;
import com.mecapro.mes.organization.api.dto.UpdateShiftStatusRequest;
import com.mecapro.mes.organization.domain.Company;
import com.mecapro.mes.organization.domain.Shift;
import com.mecapro.mes.organization.infrastructure.CompanyRepository;
import com.mecapro.mes.organization.infrastructure.ShiftRepository;
import com.mecapro.mes.resources.domain.ResourceDomainException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.UUID;

@Service
@Transactional
public class ShiftService {

    private final ShiftRepository shiftRepository;
    private final CompanyRepository companyRepository;
    private final PolicyService policyService;
    private final IdentityAuthorizationService identityAuthorizationService;
    private final AuditService auditService;

    public ShiftService(
            ShiftRepository shiftRepository,
            CompanyRepository companyRepository,
            PolicyService policyService,
            IdentityAuthorizationService identityAuthorizationService,
            AuditService auditService) {
        this.shiftRepository = shiftRepository;
        this.companyRepository = companyRepository;
        this.policyService = policyService;
        this.identityAuthorizationService = identityAuthorizationService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<ShiftDto> listShifts(Authentication auth, UUID companyId) {
        if (companyId != null) {
            if (!policyService.isCompanyInScope(auth, companyId)) {
                throw new AccessDeniedException("Access denied: company " + companyId + " is out of user scope");
            }
            return shiftRepository.findByCompanyId(companyId).stream()
                    .sorted(Comparator.comparing(Shift::getCode))
                    .map(this::toDto)
                    .toList();
        }
        Set<UUID> allowedCompanies = identityAuthorizationService.getAllowedCompanyIds(auth);
        if (allowedCompanies.isEmpty()) {
            return List.of();
        }
        return shiftRepository.findAll().stream()
                .filter(s -> allowedCompanies.contains(s.getCompany().getId()))
                .sorted(Comparator.comparing(Shift::getCode))
                .map(this::toDto)
                .toList();
    }

    public ShiftDto createShift(Authentication auth, CreateShiftRequest request) {
        if (!policyService.isStrictCompanyScope(auth, request.companyId())) {
            throw new AccessDeniedException("Access denied: company " + request.companyId() + " is out of user scope");
        }
        Company company = companyRepository.findById(request.companyId())
                .orElseThrow(() -> new NoSuchElementException("Company not found: " + request.companyId()));

        String normalizedCode = request.code().trim();
        if (shiftRepository.findByCompanyIdAndCode(company.getId(), normalizedCode).isPresent()) {
            throw new ResourceDomainException("Shift code already exists in company: " + normalizedCode);
        }

        Shift shift = new Shift(
                UUID.randomUUID(),
                company,
                normalizedCode,
                request.name().trim(),
                request.startTime(),
                request.endTime(),
                true,
                Instant.now()
        );
        Shift saved = shiftRepository.save(shift);
        AppUserDetails actor = identityAuthorizationService.requireActor(auth);
        auditService.record(
                company.getId(),
                null,
                actor.getId(),
                actor.getUsername(),
                AuditAction.SHIFT_CREATED,
                "SHIFT",
                saved.getId(),
                AuditMetadata.forResourceCode(saved.getCode())
        );
        return toDto(saved);
    }

    public ShiftDto updateStatus(Authentication auth, UUID shiftId, UpdateShiftStatusRequest request) {
        Shift shift = shiftRepository.findById(shiftId)
                .orElseThrow(() -> new NoSuchElementException("Shift not found: " + shiftId));

        if (!policyService.isStrictCompanyScope(auth, shift.getCompany().getId())) {
            throw new AccessDeniedException("Access denied: shift " + shiftId + " is out of user scope");
        }

        shift.setActive(request.active());
        Shift saved = shiftRepository.save(shift);
        AppUserDetails actor = identityAuthorizationService.requireActor(auth);
        auditService.record(
                saved.getCompany().getId(),
                null,
                actor.getId(),
                actor.getUsername(),
                AuditAction.SHIFT_STATUS_UPDATED,
                "SHIFT",
                saved.getId(),
                AuditMetadata.forShiftStatus(saved.getCode(), saved.isActive())
        );
        return toDto(saved);
    }

    private ShiftDto toDto(Shift s) {
        return new ShiftDto(
                s.getId(),
                s.getCompany().getId(),
                s.getCode(),
                s.getName(),
                s.getStartTime(),
                s.getEndTime(),
                s.isActive()
        );
    }
}
