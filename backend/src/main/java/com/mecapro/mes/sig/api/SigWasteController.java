package com.mecapro.mes.sig.api;

import com.mecapro.mes.sig.api.dto.CancelWasteRecordRequest;
import com.mecapro.mes.sig.api.dto.CreateWasteTypeRequest;
import com.mecapro.mes.sig.api.dto.RecordWasteRequest;
import com.mecapro.mes.sig.api.dto.SigWasteRecordResponse;
import com.mecapro.mes.sig.api.dto.SigWasteTypeResponse;
import com.mecapro.mes.sig.api.dto.UpdateWasteTypeRequest;
import com.mecapro.mes.sig.application.SigAuthorizationService;
import com.mecapro.mes.sig.application.SigWasteApplicationService;
import com.mecapro.mes.sig.application.command.CreateWasteTypeCommand;
import com.mecapro.mes.sig.application.command.RecordWasteCommand;
import com.mecapro.mes.sig.application.command.UpdateWasteTypeCommand;
import com.mecapro.mes.sig.application.dto.SigWasteRecordDto;
import com.mecapro.mes.sig.application.dto.SigWasteTypeDto;
import com.mecapro.mes.sig.domain.SigWasteStatus;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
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

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/sig")
public class SigWasteController {

    private final SigWasteApplicationService wasteService;
    private final SigAuthorizationService authorizationService;

    public SigWasteController(
            SigWasteApplicationService wasteService,
            SigAuthorizationService authorizationService
    ) {
        this.wasteService = Objects.requireNonNull(wasteService, "wasteService must not be null");
        this.authorizationService = Objects.requireNonNull(authorizationService, "authorizationService must not be null");
    }

    // Waste Types (Company-Level Catalog)

    @PostMapping("/waste-types")
    @PreAuthorize("hasAuthority('SIG_RESIDUO_GESTIONAR')")
    public ResponseEntity<SigWasteTypeResponse> createWasteType(
            @Valid @RequestBody CreateWasteTypeRequest request,
            Authentication auth
    ) {
        authorizationService.authorizeCompanyCatalogMutation(auth, request.companyId(), "SIG_RESIDUO_GESTIONAR");

        CreateWasteTypeCommand cmd = new CreateWasteTypeCommand(
                request.companyId(),
                request.code(),
                request.name(),
                request.hazardous(),
                request.unitOfMeasure(),
                request.active()
        );

        SigWasteTypeDto created = wasteService.createWasteType(cmd);
        URI location = URI.create("/api/v1/sig/waste-types/" + created.id());
        return ResponseEntity.created(location).body(SigWasteTypeResponse.fromDto(created));
    }

    @GetMapping("/waste-types")
    @PreAuthorize("hasAuthority('SIG_VER')")
    public ResponseEntity<List<SigWasteTypeResponse>> listWasteTypes(
            @RequestParam(name = "companyId") UUID companyId,
            Authentication auth
    ) {
        authorizationService.authorizeCompanyCatalogRead(auth, companyId, "SIG_VER");
        List<SigWasteTypeResponse> types = wasteService.listWasteTypes(companyId).stream()
                .map(SigWasteTypeResponse::fromDto)
                .toList();
        return ResponseEntity.ok(types);
    }

    @GetMapping("/waste-types/{id}")
    @PreAuthorize("hasAuthority('SIG_VER')")
    public ResponseEntity<SigWasteTypeResponse> getWasteTypeById(
            @PathVariable("id") UUID id,
            Authentication auth
    ) {
        authorizationService.authorizeWasteType(auth, id, "SIG_VER", false);
        return ResponseEntity.ok(SigWasteTypeResponse.fromDto(wasteService.getWasteType(id)));
    }

    @PutMapping("/waste-types/{id}")
    @PreAuthorize("hasAuthority('SIG_RESIDUO_GESTIONAR')")
    public ResponseEntity<SigWasteTypeResponse> updateWasteType(
            @PathVariable("id") UUID id,
            @Valid @RequestBody UpdateWasteTypeRequest request,
            Authentication auth
    ) {
        authorizationService.authorizeWasteType(auth, id, "SIG_RESIDUO_GESTIONAR", true);
        UpdateWasteTypeCommand cmd = new UpdateWasteTypeCommand(
                id,
                request.name(),
                request.hazardous(),
                request.active()
        );
        return ResponseEntity.ok(SigWasteTypeResponse.fromDto(wasteService.updateWasteType(cmd)));
    }

    // Waste Records

    @PostMapping("/waste-records")
    @PreAuthorize("hasAuthority('SIG_RESIDUO_GESTIONAR')")
    public ResponseEntity<SigWasteRecordResponse> recordWaste(
            @Valid @RequestBody RecordWasteRequest request,
            Authentication auth
    ) {
        authorizationService.authorizeScope(auth, request.companyId(), request.plantId(), request.areaId(), "SIG_RESIDUO_GESTIONAR");
        UUID actorUserId = authorizationService.getAuthenticatedUserId(auth);

        RecordWasteCommand cmd = new RecordWasteCommand(
                request.companyId(),
                request.plantId(),
                request.areaId(),
                request.wasteTypeId(),
                request.quantity(),
                actorUserId,
                request.notes()
        );

        SigWasteRecordDto recorded = wasteService.recordWaste(cmd);
        URI location = URI.create("/api/v1/sig/waste-records/" + recorded.id());
        return ResponseEntity.created(location).body(SigWasteRecordResponse.fromDto(recorded));
    }

    @GetMapping("/waste-records")
    @PreAuthorize("hasAuthority('SIG_VER')")
    public ResponseEntity<List<SigWasteRecordResponse>> listWasteRecords(
            @RequestParam(name = "companyId", required = false) UUID companyId,
            @RequestParam(name = "plantId", required = false) UUID plantId,
            @RequestParam(name = "areaId", required = false) UUID areaId,
            @RequestParam(name = "status", required = false) SigWasteStatus status,
            Authentication auth
    ) {
        authorizationService.checkPermission(auth, "SIG_VER");

        List<SigWasteRecordDto> list = new ArrayList<>();
        if (areaId != null) {
            authorizationService.authorizeScope(auth, companyId, plantId, areaId, "SIG_VER");
            list.addAll(wasteService.listWasteRecordsByArea(areaId));
        } else if (plantId != null) {
            authorizationService.authorizeScope(auth, companyId, plantId, null, "SIG_VER");
            list.addAll(wasteService.listWasteRecordsByPlant(plantId));
        } else if (companyId != null) {
            authorizationService.authorizeCompanyCatalogRead(auth, companyId, "SIG_VER");
            list.addAll(wasteService.listWasteRecordsByCompany(companyId));
        } else {
            Set<UUID> allowedAreaIds = authorizationService.getAllowedAreaIds(auth);
            Set<UUID> allowedPlantIds = authorizationService.getAllowedPlantIds(auth);

            if (!allowedAreaIds.isEmpty() && allowedPlantIds.isEmpty()) {
                // Strict Area user
                for (UUID aid : allowedAreaIds) {
                    list.addAll(wasteService.listWasteRecordsByArea(aid));
                }
            } else if (!allowedPlantIds.isEmpty()) {
                for (UUID pid : allowedPlantIds) {
                    list.addAll(wasteService.listWasteRecordsByPlant(pid));
                }
            } else {
                throw new AccessDeniedException("Access denied: user has no authorized plant, area or company scope for waste records");
            }
        }

        List<SigWasteRecordResponse> filtered = list.stream()
                .filter(r -> status == null || r.status() == status)
                .map(SigWasteRecordResponse::fromDto)
                .toList();

        return ResponseEntity.ok(filtered);
    }

    @GetMapping("/waste-records/{id}")
    @PreAuthorize("hasAuthority('SIG_VER')")
    public ResponseEntity<SigWasteRecordResponse> getWasteRecordById(
            @PathVariable("id") UUID id,
            Authentication auth
    ) {
        authorizationService.authorizeWasteRecord(auth, id, "SIG_VER");
        return ResponseEntity.ok(SigWasteRecordResponse.fromDto(wasteService.getWasteRecord(id)));
    }

    @PostMapping({"/waste-records/{id}/dispose", "/waste-records/{id}/disposition"})
    @PreAuthorize("hasAuthority('SIG_RESIDUO_GESTIONAR')")
    public ResponseEntity<SigWasteRecordResponse> disposeWaste(
            @PathVariable("id") UUID id,
            Authentication auth
    ) {
        authorizationService.authorizeWasteRecord(auth, id, "SIG_RESIDUO_GESTIONAR");
        UUID actorUserId = authorizationService.getAuthenticatedUserId(auth);
        return ResponseEntity.ok(SigWasteRecordResponse.fromDto(wasteService.disposeWaste(id, actorUserId)));
    }

    @PostMapping("/waste-records/{id}/cancel")
    @PreAuthorize("hasAuthority('SIG_RESIDUO_GESTIONAR')")
    public ResponseEntity<SigWasteRecordResponse> cancelWaste(
            @PathVariable("id") UUID id,
            @Valid @RequestBody CancelWasteRecordRequest request,
            Authentication auth
    ) {
        authorizationService.authorizeWasteRecord(auth, id, "SIG_RESIDUO_GESTIONAR");
        UUID actorUserId = authorizationService.getAuthenticatedUserId(auth);
        return ResponseEntity.ok(SigWasteRecordResponse.fromDto(wasteService.cancelWaste(id, actorUserId, request.reason())));
    }
}
