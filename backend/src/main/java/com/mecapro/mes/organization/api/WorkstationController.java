package com.mecapro.mes.organization.api;

import com.mecapro.mes.organization.api.dto.CreateWorkstationRequest;
import com.mecapro.mes.organization.api.dto.WorkstationDto;
import com.mecapro.mes.organization.application.WorkstationService;
import com.mecapro.mes.resources.api.dto.AssignCapabilitiesRequest;
import com.mecapro.mes.resources.api.dto.ResourceCapabilitiesDto;
import com.mecapro.mes.resources.application.CapabilityAdminService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
public class WorkstationController {

    private final WorkstationService workstationService;
    private final CapabilityAdminService capabilityAdminService;

    public WorkstationController(
            WorkstationService workstationService,
            CapabilityAdminService capabilityAdminService) {
        this.workstationService = workstationService;
        this.capabilityAdminService = capabilityAdminService;
    }

    @GetMapping("/api/v1/areas/{id}/workstations")
    public ResponseEntity<List<WorkstationDto>> getAreaWorkstations(
            @PathVariable("id") UUID areaId,
            Authentication auth) {
        List<WorkstationDto> workstations = workstationService.getWorkstationsByAreaId(auth, areaId);
        return ResponseEntity.ok(workstations);
    }

    @PostMapping("/api/v1/workstations")
    @PreAuthorize("hasAuthority('ESTACION_GESTIONAR')")
    public ResponseEntity<WorkstationDto> createWorkstation(
            @Valid @RequestBody CreateWorkstationRequest request,
            Authentication auth) {
        WorkstationDto created = workstationService.createWorkstation(auth, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/api/v1/workstations/{id}/capabilities")
    @PreAuthorize("hasAnyAuthority('ESTACION_VER', 'ESTACION_GESTIONAR', 'MAQUINA_VER', 'MAQUINA_GESTIONAR')")
    public ResponseEntity<ResourceCapabilitiesDto> getCapabilities(
            @PathVariable("id") UUID id,
            Authentication auth) {
        return ResponseEntity.ok(capabilityAdminService.getWorkstationCapabilities(auth, id));
    }

    @PutMapping("/api/v1/workstations/{id}/capabilities")
    @PreAuthorize("hasAuthority('ESTACION_GESTIONAR')")
    public ResponseEntity<ResourceCapabilitiesDto> assignCapabilities(
            @PathVariable("id") UUID id,
            @Valid @RequestBody AssignCapabilitiesRequest request,
            Authentication auth) {
        return ResponseEntity.ok(capabilityAdminService.assignWorkstationCapabilities(auth, id, request));
    }
}
