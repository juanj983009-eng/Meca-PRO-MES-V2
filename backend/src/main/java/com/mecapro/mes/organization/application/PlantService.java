package com.mecapro.mes.organization.application;

import com.mecapro.mes.audit.application.AuditMetadata;
import com.mecapro.mes.audit.application.AuditService;
import com.mecapro.mes.audit.domain.AuditAction;
import com.mecapro.mes.identity.application.AppUserDetails;
import com.mecapro.mes.identity.application.IdentityAuthorizationService;
import com.mecapro.mes.identity.application.PolicyService;
import com.mecapro.mes.organization.api.dto.AreaDto;
import com.mecapro.mes.organization.api.dto.CreateAreaRequest;
import com.mecapro.mes.organization.api.dto.CreatePlantRequest;
import com.mecapro.mes.organization.api.dto.PlantDto;
import com.mecapro.mes.organization.domain.Area;
import com.mecapro.mes.organization.domain.AreaStatus;
import com.mecapro.mes.organization.domain.Company;
import com.mecapro.mes.organization.domain.Plant;
import com.mecapro.mes.organization.domain.PlantStatus;
import com.mecapro.mes.organization.infrastructure.AreaRepository;
import com.mecapro.mes.organization.infrastructure.CompanyRepository;
import com.mecapro.mes.organization.infrastructure.PlantRepository;
import com.mecapro.mes.resources.domain.ResourceDomainException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.UUID;

@Service
@Transactional
public class PlantService {

    private final PlantRepository plantRepository;
    private final AreaRepository areaRepository;
    private final CompanyRepository companyRepository;
    private final PolicyService policyService;
    private final AuditService auditService;
    private final IdentityAuthorizationService identityAuthorizationService;

    public PlantService(
            PlantRepository plantRepository,
            AreaRepository areaRepository,
            CompanyRepository companyRepository,
            PolicyService policyService,
            AuditService auditService,
            IdentityAuthorizationService identityAuthorizationService) {
        this.plantRepository = plantRepository;
        this.areaRepository = areaRepository;
        this.companyRepository = companyRepository;
        this.policyService = policyService;
        this.auditService = auditService;
        this.identityAuthorizationService = identityAuthorizationService;
    }

    @Transactional(readOnly = true)
    public List<PlantDto> getPlantsForUser(Authentication auth) {
        Set<UUID> allowedPlantIds = policyService.getAllowedPlantIds(auth);
        if (allowedPlantIds.isEmpty()) {
            return List.of();
        }
        return plantRepository.findByIdIn(allowedPlantIds).stream()
            .map(this::toDto)
            .toList();
    }

    @Transactional(readOnly = true)
    public PlantDto getPlantById(Authentication auth, UUID plantId) {
        Plant plant = plantRepository.findById(plantId)
            .orElseThrow(() -> new NoSuchElementException("Plant not found: " + plantId));

        if (!policyService.isPlantInScope(auth, plantId)) {
            throw new AccessDeniedException("Access denied: plant " + plantId + " is out of user scope");
        }
        return toDto(plant);
    }

    public PlantDto createPlant(Authentication auth, CreatePlantRequest request) {
        if (!policyService.isStrictCompanyScope(auth, request.companyId())) {
            throw new AccessDeniedException("Access denied: company " + request.companyId() + " is out of user scope");
        }
        Company company = companyRepository.findById(request.companyId())
            .orElseThrow(() -> new NoSuchElementException("Company not found: " + request.companyId()));

        if (plantRepository.findByCompanyIdAndCode(company.getId(), request.code()).isPresent()) {
            throw new ResourceDomainException("Plant code already exists in company: " + request.code());
        }

        Instant now = Instant.now();
        Plant plant = new Plant(
            UUID.randomUUID(),
            company,
            request.code(),
            request.name(),
            request.description(),
            request.location(),
            request.status() != null ? request.status() : PlantStatus.ACTIVA,
            now,
            now
        );
        Plant saved = plantRepository.save(plant);
        AppUserDetails actor = identityAuthorizationService.requireActor(auth);
        auditService.record(
            company.getId(),
            saved.getId(),
            actor.getId(),
            actor.getUsername(),
            AuditAction.PLANT_CREATED,
            "PLANT",
            saved.getId(),
            AuditMetadata.forResourceCode(saved.getCode())
        );
        return toDto(saved);
    }

    @Transactional(readOnly = true)
    public List<AreaDto> getAreasByPlantId(Authentication auth, UUID plantId) {
        if (!plantRepository.existsById(plantId)) {
            throw new NoSuchElementException("Plant not found: " + plantId);
        }

        if (!policyService.isPlantInScope(auth, plantId)) {
            throw new AccessDeniedException("Access denied: plant " + plantId + " is out of user scope");
        }

        Set<UUID> allowedAreaIds = policyService.getAllowedAreaIds(auth);
        return areaRepository.findByPlantId(plantId).stream()
            .filter(a -> allowedAreaIds.isEmpty() || allowedAreaIds.contains(a.getId()))
            .map(this::toAreaDto)
            .toList();
    }

    @Transactional(readOnly = true)
    public List<AreaDto> getAreasForUser(Authentication auth) {
        Set<UUID> allowedAreaIds = policyService.getAllowedAreaIds(auth);
        if (allowedAreaIds.isEmpty()) {
            return List.of();
        }
        return areaRepository.findAllById(allowedAreaIds).stream()
            .map(this::toAreaDto)
            .toList();
    }

    private AreaDto toAreaDto(Area a) {
        return new AreaDto(
            a.getId(),
            a.getPlant().getId(),
            a.getCode(),
            a.getName(),
            a.getAreaType(),
            a.getStatus()
        );
    }

    public AreaDto createArea(Authentication auth, UUID plantId, CreateAreaRequest request) {
        Plant plant = plantRepository.findById(plantId)
            .orElseThrow(() -> new NoSuchElementException("Plant not found: " + plantId));

        if (!policyService.isPlantInScope(auth, plantId)) {
            throw new AccessDeniedException("Access denied: plant " + plantId + " is out of user scope");
        }

        String normalizedCode = request.code().trim();
        if (areaRepository.findByPlantIdAndCode(plantId, normalizedCode).isPresent()) {
            throw new ResourceDomainException("Area code already exists in plant: " + normalizedCode);
        }

        Instant now = Instant.now();
        Area saved = areaRepository.save(new Area(
            UUID.randomUUID(),
            plant,
            normalizedCode,
            request.name().trim(),
            request.areaType(),
            request.status() != null ? request.status() : AreaStatus.ACTIVA,
            now,
            now
        ));

        AppUserDetails actor = identityAuthorizationService.requireActor(auth);
        auditService.record(
            plant.getCompany().getId(),
            plant.getId(),
            actor.getId(),
            actor.getUsername(),
            AuditAction.AREA_CREATED,
            "AREA",
            saved.getId(),
            AuditMetadata.forResourceCode(saved.getCode())
        );

        return new AreaDto(
            saved.getId(),
            saved.getPlant().getId(),
            saved.getCode(),
            saved.getName(),
            saved.getAreaType(),
            saved.getStatus()
        );
    }

    private PlantDto toDto(Plant p) {
        return new PlantDto(
            p.getId(),
            p.getCompany().getId(),
            p.getCode(),
            p.getName(),
            p.getDescription(),
            p.getLocation(),
            p.getStatus()
        );
    }
}
