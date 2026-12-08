package com.mecapro.mes.organization.api;

import com.mecapro.mes.organization.api.dto.AreaDto;
import com.mecapro.mes.organization.api.dto.CreateAreaRequest;
import com.mecapro.mes.organization.api.dto.CreatePlantRequest;
import com.mecapro.mes.organization.api.dto.PlantDto;
import com.mecapro.mes.organization.application.PlantService;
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
@RequestMapping("/api/v1/plants")
public class PlantController {

    private final PlantService plantService;

    public PlantController(PlantService plantService) {
        this.plantService = plantService;
    }

    @GetMapping
    public ResponseEntity<List<PlantDto>> listPlants(Authentication auth) {
        List<PlantDto> plants = plantService.getPlantsForUser(auth);
        return ResponseEntity.ok(plants);
    }

    @GetMapping("/{id}")
    public ResponseEntity<PlantDto> getPlant(@PathVariable("id") UUID id, Authentication auth) {
        PlantDto plant = plantService.getPlantById(auth, id);
        return ResponseEntity.ok(plant);
    }

    @PostMapping
    @PreAuthorize("hasAuthority('PLANTA_GESTIONAR')")
    public ResponseEntity<PlantDto> createPlant(@Valid @RequestBody CreatePlantRequest request, Authentication auth) {
        PlantDto created = plantService.createPlant(auth, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/{id}/areas")
    public ResponseEntity<List<AreaDto>> getPlantAreas(@PathVariable("id") UUID id, Authentication auth) {
        List<AreaDto> areas = plantService.getAreasByPlantId(auth, id);
        return ResponseEntity.ok(areas);
    }

    @PostMapping("/{id}/areas")
    @PreAuthorize("hasAuthority('PLANTA_GESTIONAR')")
    public ResponseEntity<AreaDto> createPlantArea(
            @PathVariable("id") UUID id,
            @Valid @RequestBody CreateAreaRequest request,
            Authentication auth) {
        return ResponseEntity.status(HttpStatus.CREATED).body(plantService.createArea(auth, id, request));
    }
}
