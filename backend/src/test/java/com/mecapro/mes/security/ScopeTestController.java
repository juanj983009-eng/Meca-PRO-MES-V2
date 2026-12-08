package com.mecapro.mes.security;

import com.mecapro.mes.identity.application.PolicyService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/test/scope")
public class ScopeTestController {

    private final PolicyService policyService;

    public ScopeTestController(PolicyService policyService) {
        this.policyService = policyService;
    }

    @GetMapping("/plants/{id}")
    @PreAuthorize("@policyService.hasPermission(authentication, 'PLANTA_VER') and @policyService.isPlantInScope(authentication, #id)")
    public ResponseEntity<Map<String, Object>> getPlant(@PathVariable UUID id) {
        return ResponseEntity.ok(Map.of("plantId", id, "status", "OK"));
    }

    @GetMapping("/areas/{id}")
    @PreAuthorize("@policyService.hasPermission(authentication, 'AREA_VER') and @policyService.isAreaInScope(authentication, #id)")
    public ResponseEntity<Map<String, Object>> getArea(@PathVariable UUID id) {
        return ResponseEntity.ok(Map.of("areaId", id, "status", "OK"));
    }

    @PostMapping("/mutation")
    public ResponseEntity<Map<String, String>> testMutation() {
        return ResponseEntity.ok(Map.of("result", "mutated"));
    }
}
