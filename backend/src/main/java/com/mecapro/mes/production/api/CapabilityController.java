package com.mecapro.mes.production.api;

import com.mecapro.mes.production.api.dto.CapabilitySummaryDto;
import com.mecapro.mes.production.application.CapabilityQueryService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/capabilities")
public class CapabilityController {

    private final CapabilityQueryService capabilityQueryService;

    public CapabilityController(CapabilityQueryService capabilityQueryService) {
        this.capabilityQueryService = capabilityQueryService;
    }

    @GetMapping
    @PreAuthorize("hasAnyAuthority('OPERACION_CREAR', 'OPERACION_EDITAR')")
    public ResponseEntity<List<CapabilitySummaryDto>> listCapabilities() {
        List<CapabilitySummaryDto> capabilities = capabilityQueryService.listCapabilities();
        return ResponseEntity.ok(capabilities);
    }
}
