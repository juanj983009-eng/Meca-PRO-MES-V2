package com.mecapro.mes.resources.api;

import com.mecapro.mes.resources.api.dto.AssignWorkstationRequest;
import com.mecapro.mes.resources.api.dto.CreateDeviceRequest;
import com.mecapro.mes.resources.api.dto.DeviceDetailDto;
import com.mecapro.mes.resources.api.dto.DeviceProvisionResponse;
import com.mecapro.mes.resources.application.DeviceService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/devices")
public class DeviceController {

    private final DeviceService deviceService;

    public DeviceController(DeviceService deviceService) {
        this.deviceService = deviceService;
    }

    @GetMapping
    public ResponseEntity<List<DeviceDetailDto>> listDevices(Authentication auth) {
        List<DeviceDetailDto> devices = deviceService.listDevices(auth);
        return ResponseEntity.ok(devices);
    }

    @PostMapping
    @PreAuthorize("hasAuthority('DISPOSITIVO_GESTIONAR')")
    public ResponseEntity<DeviceDetailDto> createDevice(
            @Valid @RequestBody CreateDeviceRequest request,
            Authentication auth) {
        DeviceDetailDto created = deviceService.createDevice(auth, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PostMapping("/{id}/assign-workstation")
    @PreAuthorize("hasAuthority('DISPOSITIVO_ASIGNAR_ESTACION')")
    public ResponseEntity<DeviceDetailDto> assignWorkstation(
            @PathVariable("id") UUID id,
            @Valid @RequestBody AssignWorkstationRequest request,
            Authentication auth) {
        DeviceDetailDto updated = deviceService.assignWorkstation(auth, id, request);
        return ResponseEntity.ok(updated);
    }

    @PostMapping("/{id}/provision")
    @PreAuthorize("hasAuthority('DISPOSITIVO_GESTIONAR')")
    public ResponseEntity<DeviceProvisionResponse> provisionDevice(
            @PathVariable("id") UUID id,
            Authentication auth) {
        DeviceProvisionResponse response = deviceService.provisionDevice(auth, id);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/{id}/rotate-token")
    @PreAuthorize("hasAuthority('DISPOSITIVO_GESTIONAR')")
    public ResponseEntity<DeviceProvisionResponse> rotateToken(
            @PathVariable("id") UUID id,
            Authentication auth) {
        DeviceProvisionResponse response = deviceService.rotateToken(auth, id);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/{id}/revoke-token")
    @PreAuthorize("hasAuthority('DISPOSITIVO_GESTIONAR')")
    public ResponseEntity<Void> revokeToken(
            @PathVariable("id") UUID id,
            Authentication auth) {
        deviceService.revokeToken(auth, id);
        return ResponseEntity.noContent().build();
    }
}
