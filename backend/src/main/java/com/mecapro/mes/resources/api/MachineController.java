package com.mecapro.mes.resources.api;

import com.mecapro.mes.resources.api.dto.AssignCapabilitiesRequest;
import com.mecapro.mes.resources.api.dto.CreateMachineRequest;
import com.mecapro.mes.resources.api.dto.MachineDetailDto;
import com.mecapro.mes.resources.api.dto.MachineWithHistoryDto;
import com.mecapro.mes.resources.api.dto.ResourceCapabilitiesDto;
import com.mecapro.mes.resources.api.dto.TransferImpactResponse;
import com.mecapro.mes.resources.api.dto.TransferMachineRequest;
import com.mecapro.mes.resources.application.CapabilityAdminService;
import com.mecapro.mes.resources.application.MachineService;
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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/machines")
public class MachineController {

    private final MachineService machineService;
    private final CapabilityAdminService capabilityAdminService;

    public MachineController(MachineService machineService, CapabilityAdminService capabilityAdminService) {
        this.machineService = machineService;
        this.capabilityAdminService = capabilityAdminService;
    }

    @GetMapping
    public ResponseEntity<List<MachineDetailDto>> listMachines(Authentication auth) {
        List<MachineDetailDto> machines = machineService.listMachines(auth);
        return ResponseEntity.ok(machines);
    }

    @GetMapping("/{id}")
    public ResponseEntity<MachineWithHistoryDto> getMachine(
            @PathVariable("id") UUID id,
            Authentication auth) {
        MachineWithHistoryDto machine = machineService.getMachineById(auth, id);
        return ResponseEntity.ok(machine);
    }

    @PostMapping
    @PreAuthorize("hasAuthority('MAQUINA_GESTIONAR')")
    public ResponseEntity<MachineDetailDto> createMachine(
            @Valid @RequestBody CreateMachineRequest request,
            Authentication auth) {
        MachineDetailDto created = machineService.createMachine(auth, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{id}/capabilities")
    @PreAuthorize("hasAuthority('MAQUINA_GESTIONAR')")
    public ResponseEntity<ResourceCapabilitiesDto> assignCapabilities(
            @PathVariable("id") UUID id,
            @Valid @RequestBody AssignCapabilitiesRequest request,
            Authentication auth) {
        return ResponseEntity.ok(capabilityAdminService.assignMachineCapabilities(auth, id, request));
    }

    @GetMapping("/{id}/transfer-impact")
    @PreAuthorize("hasAuthority('MAQUINA_TRASLADAR')")
    public ResponseEntity<TransferImpactResponse> getTransferImpact(
            @PathVariable("id") UUID id,
            @RequestParam("targetWorkstationId") UUID targetWorkstationId,
            Authentication auth) {
        return ResponseEntity.ok(machineService.getTransferImpact(auth, id, targetWorkstationId));
    }

    @PostMapping("/{id}/transfer")
    @PreAuthorize("hasAuthority('MAQUINA_TRASLADAR')")
    public ResponseEntity<MachineDetailDto> transferMachine(
            @PathVariable("id") UUID id,
            @Valid @RequestBody TransferMachineRequest request,
            Authentication auth) {
        MachineDetailDto updated = machineService.transferMachine(auth, id, request);
        return ResponseEntity.ok(updated);
    }
}
