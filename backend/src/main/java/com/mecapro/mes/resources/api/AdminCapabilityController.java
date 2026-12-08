package com.mecapro.mes.resources.api;

import com.mecapro.mes.resources.api.dto.CapabilityDto;
import com.mecapro.mes.resources.application.CapabilityAdminService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/capabilities")
public class AdminCapabilityController {

    private final CapabilityAdminService capabilityAdminService;

    public AdminCapabilityController(CapabilityAdminService capabilityAdminService) {
        this.capabilityAdminService = capabilityAdminService;
    }

    @GetMapping
    @PreAuthorize("hasAnyAuthority('MAQUINA_VER', 'MAQUINA_GESTIONAR', 'ESTACION_GESTIONAR')")
    public ResponseEntity<List<CapabilityDto>> listCapabilities() {
        return ResponseEntity.ok(capabilityAdminService.listCapabilities());
    }
}
