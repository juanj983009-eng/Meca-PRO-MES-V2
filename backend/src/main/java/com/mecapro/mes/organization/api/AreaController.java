package com.mecapro.mes.organization.api;

import com.mecapro.mes.organization.api.dto.AreaDto;
import com.mecapro.mes.organization.application.PlantService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/areas")
public class AreaController {

    private final PlantService plantService;

    public AreaController(PlantService plantService) {
        this.plantService = plantService;
    }

    @GetMapping
    public ResponseEntity<List<AreaDto>> listAreas(Authentication auth) {
        return ResponseEntity.ok(plantService.getAreasForUser(auth));
    }
}
