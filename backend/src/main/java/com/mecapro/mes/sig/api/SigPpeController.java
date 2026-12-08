package com.mecapro.mes.sig.api;

import com.mecapro.mes.identity.domain.Worker;
import com.mecapro.mes.identity.infrastructure.WorkerRepository;
import com.mecapro.mes.sig.api.dto.CreatePpeDefinitionRequest;
import com.mecapro.mes.sig.api.dto.DeliverPpeRequest;
import com.mecapro.mes.sig.api.dto.ReplacePpeRequest;
import com.mecapro.mes.sig.api.dto.SigPpeAssignmentResponse;
import com.mecapro.mes.sig.api.dto.SigPpeDefinitionResponse;
import com.mecapro.mes.sig.api.dto.UpdatePpeDefinitionRequest;
import com.mecapro.mes.sig.application.SigAuthorizationService;
import com.mecapro.mes.sig.application.SigPpeApplicationService;
import com.mecapro.mes.sig.application.command.CreatePpeDefinitionCommand;
import com.mecapro.mes.sig.application.command.DeliverPpeCommand;
import com.mecapro.mes.sig.application.command.UpdatePpeDefinitionCommand;
import com.mecapro.mes.sig.application.dto.SigPpeAssignmentDto;
import com.mecapro.mes.sig.application.dto.SigPpeDefinitionDto;
import com.mecapro.mes.sig.application.exception.SigResourceNotFoundException;
import com.mecapro.mes.sig.infrastructure.persistence.SigPpeAssignmentJpaEntity;
import com.mecapro.mes.warehouse.domain.StorageLocation;
import com.mecapro.mes.warehouse.domain.Warehouse;
import com.mecapro.mes.warehouse.infrastructure.StorageLocationRepository;
import com.mecapro.mes.warehouse.infrastructure.WarehouseRepository;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.net.URI;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/sig")
public class SigPpeController {

    private final SigPpeApplicationService ppeService;
    private final SigAuthorizationService authorizationService;
    private final StorageLocationRepository storageLocationRepository;
    private final WarehouseRepository warehouseRepository;
    private final WorkerRepository workerRepository;

    public SigPpeController(
            SigPpeApplicationService ppeService,
            SigAuthorizationService authorizationService,
            StorageLocationRepository storageLocationRepository,
            WarehouseRepository warehouseRepository,
            WorkerRepository workerRepository
    ) {
        this.ppeService = Objects.requireNonNull(ppeService, "ppeService must not be null");
        this.authorizationService = Objects.requireNonNull(authorizationService, "authorizationService must not be null");
        this.storageLocationRepository = Objects.requireNonNull(storageLocationRepository, "storageLocationRepository must not be null");
        this.warehouseRepository = Objects.requireNonNull(warehouseRepository, "warehouseRepository must not be null");
        this.workerRepository = Objects.requireNonNull(workerRepository, "workerRepository must not be null");
    }

    // PPE Definitions (Company-Level Catalog)

    @PostMapping("/ppe-definitions")
    @PreAuthorize("hasAuthority('SIG_EPP_GESTIONAR')")
    public ResponseEntity<SigPpeDefinitionResponse> createPpeDefinition(
            @Valid @RequestBody CreatePpeDefinitionRequest request,
            Authentication auth
    ) {
        authorizationService.authorizeCompanyCatalogMutation(auth, request.companyId(), "SIG_EPP_GESTIONAR");

        CreatePpeDefinitionCommand cmd = new CreatePpeDefinitionCommand(
                request.companyId(),
                request.itemId(),
                request.replacementDays(),
                request.requiresReturn(),
                request.active(),
                request.purpose(),
                request.characteristics(),
                request.usageRecommendations()
        );

        SigPpeDefinitionDto created = ppeService.createPpeDefinition(cmd);
        URI location = URI.create("/api/v1/sig/ppe-definitions/" + created.id());
        return ResponseEntity.created(location).body(SigPpeDefinitionResponse.fromDto(created));
    }

    @GetMapping("/ppe-definitions")
    @PreAuthorize("hasAuthority('SIG_VER')")
    public ResponseEntity<List<SigPpeDefinitionResponse>> listPpeDefinitions(
            @RequestParam(name = "companyId") UUID companyId,
            Authentication auth
    ) {
        authorizationService.authorizeCompanyCatalogRead(auth, companyId, "SIG_VER");
        List<SigPpeDefinitionResponse> defs = ppeService.listPpeDefinitions(companyId).stream()
                .map(SigPpeDefinitionResponse::fromDto)
                .toList();
        return ResponseEntity.ok(defs);
    }

    @GetMapping("/ppe-definitions/{id}")
    @PreAuthorize("hasAuthority('SIG_VER')")
    public ResponseEntity<SigPpeDefinitionResponse> getPpeDefinitionById(
            @PathVariable("id") UUID id,
            Authentication auth
    ) {
        authorizationService.authorizePpeDefinition(auth, id, "SIG_VER", false);
        return ResponseEntity.ok(SigPpeDefinitionResponse.fromDto(ppeService.getPpeDefinition(id)));
    }

    @PutMapping("/ppe-definitions/{id}")
    @PreAuthorize("hasAuthority('SIG_EPP_GESTIONAR')")
    public ResponseEntity<SigPpeDefinitionResponse> updatePpeDefinition(
            @PathVariable("id") UUID id,
            @Valid @RequestBody UpdatePpeDefinitionRequest request,
            Authentication auth
    ) {
        authorizationService.authorizePpeDefinition(auth, id, "SIG_EPP_GESTIONAR", true);
        UpdatePpeDefinitionCommand cmd = new UpdatePpeDefinitionCommand(
                id,
                request.replacementDays(),
                request.requiresReturn(),
                request.active(),
                request.purpose(),
                request.characteristics(),
                request.usageRecommendations()
        );
        return ResponseEntity.ok(SigPpeDefinitionResponse.fromDto(ppeService.updatePpeDefinition(cmd)));
    }

    @GetMapping("/ppe-definitions/{id}/image")
    @PreAuthorize("hasAuthority('SIG_VER')")
    public ResponseEntity<byte[]> getPpeDefinitionImage(
            @PathVariable("id") UUID id,
            Authentication auth
    ) {
        authorizationService.authorizePpeDefinition(auth, id, "SIG_VER", false);
        SigPpeApplicationService.PpeImagePayload payload = ppeService.getPpeDefinitionImage(id);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(payload.contentType()))
                .cacheControl(CacheControl.noStore())
                .body(payload.data());
    }

    @PostMapping(value = "/ppe-definitions/{id}/image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAuthority('SIG_EPP_GESTIONAR')")
    public ResponseEntity<SigPpeDefinitionResponse> uploadPpeDefinitionImage(
            @PathVariable("id") UUID id,
            @RequestParam("file") MultipartFile file,
            Authentication auth
    ) throws IOException {
        authorizationService.authorizePpeDefinition(auth, id, "SIG_EPP_GESTIONAR", true);
        SigPpeDefinitionDto updated = ppeService.uploadPpeDefinitionImage(
                id,
                file.getBytes(),
                file.getContentType(),
                file.getOriginalFilename()
        );
        return ResponseEntity.ok(SigPpeDefinitionResponse.fromDto(updated));
    }

    @DeleteMapping("/ppe-definitions/{id}/image")
    @PreAuthorize("hasAuthority('SIG_EPP_GESTIONAR')")
    public ResponseEntity<SigPpeDefinitionResponse> deletePpeDefinitionImage(
            @PathVariable("id") UUID id,
            Authentication auth
    ) {
        authorizationService.authorizePpeDefinition(auth, id, "SIG_EPP_GESTIONAR", true);
        return ResponseEntity.ok(SigPpeDefinitionResponse.fromDto(ppeService.deletePpeDefinitionImage(id)));
    }

    // PPE Assignments

    @PostMapping("/ppe-assignments/deliver")
    @PreAuthorize("hasAuthority('SIG_EPP_GESTIONAR')")
    public ResponseEntity<SigPpeAssignmentResponse> deliverPpe(
            @Valid @RequestBody DeliverPpeRequest request,
            Authentication auth
    ) {
        // Resolve physical plant from storage location
        StorageLocation location = storageLocationRepository.findById(request.sourceLocationId())
                .orElseThrow(() -> new SigResourceNotFoundException("Storage location not found: " + request.sourceLocationId()));
        Warehouse warehouse = warehouseRepository.findById(location.getWarehouseId())
                .orElseThrow(() -> new SigResourceNotFoundException("Warehouse not found: " + location.getWarehouseId()));
        UUID plantId = warehouse.getPlantId();

        authorizationService.authorizeScope(auth, request.companyId(), plantId, null, "SIG_EPP_GESTIONAR");
        UUID actorUserId = authorizationService.getAuthenticatedUserId(auth);

        DeliverPpeCommand cmd = new DeliverPpeCommand(
                request.companyId(),
                plantId,
                request.workerId(),
                request.ppeDefinitionId(),
                request.sourceLocationId(),
                request.lotId(),
                request.quantity(),
                actorUserId,
                request.expiresAt(),
                request.notes()
        );

        SigPpeAssignmentDto delivered = ppeService.deliverPpe(cmd);
        URI restLocation = URI.create("/api/v1/sig/ppe-assignments/" + delivered.id());
        return ResponseEntity.created(restLocation).body(SigPpeAssignmentResponse.fromDto(delivered));
    }

    @GetMapping("/ppe-assignments")
    @PreAuthorize("hasAuthority('SIG_VER')")
    public ResponseEntity<List<SigPpeAssignmentResponse>> listPpeAssignments(
            @RequestParam(name = "companyId") UUID companyId,
            @RequestParam(name = "workerId", required = false) UUID workerId,
            Authentication auth
    ) {
        authorizationService.authorizeCompanyCatalogRead(auth, companyId, "SIG_VER");
        List<SigPpeAssignmentDto> assignments;
        if (workerId != null) {
            assignments = ppeService.listWorkerAssignments(companyId, workerId);
        } else {
            assignments = ppeService.listAssignmentsByCompany(companyId);
        }
        return ResponseEntity.ok(assignments.stream().map(SigPpeAssignmentResponse::fromDto).toList());
    }

    @GetMapping("/ppe-assignments/{id}")
    @PreAuthorize("hasAuthority('SIG_VER')")
    public ResponseEntity<SigPpeAssignmentResponse> getPpeAssignmentById(
            @PathVariable("id") UUID id,
            Authentication auth
    ) {
        authorizationService.authorizePpeAssignment(auth, id, "SIG_VER");
        return ResponseEntity.ok(SigPpeAssignmentResponse.fromDto(ppeService.getAssignment(id)));
    }

    @GetMapping("/workers/{workerId}/ppe-assignments")
    @PreAuthorize("hasAuthority('SIG_VER')")
    public ResponseEntity<List<SigPpeAssignmentResponse>> listWorkerAssignments(
            @PathVariable("workerId") UUID workerId,
            Authentication auth
    ) {
        Worker worker = workerRepository.findById(workerId)
                .orElseThrow(() -> new SigResourceNotFoundException("Worker not found: " + workerId));
        authorizationService.authorizeCompanyCatalogRead(auth, worker.getCompany().getId(), "SIG_VER");
        return ResponseEntity.ok(ppeService.listAssignmentsByWorker(workerId).stream().map(SigPpeAssignmentResponse::fromDto).toList());
    }

    @PostMapping("/ppe-assignments/{id}/return")
    @PreAuthorize("hasAuthority('SIG_EPP_GESTIONAR')")
    public ResponseEntity<SigPpeAssignmentResponse> returnPpe(
            @PathVariable("id") UUID id,
            Authentication auth
    ) {
        authorizationService.authorizePpeAssignment(auth, id, "SIG_EPP_GESTIONAR");
        return ResponseEntity.ok(SigPpeAssignmentResponse.fromDto(ppeService.markReturned(id)));
    }

    @PostMapping("/ppe-assignments/{id}/replace")
    @PreAuthorize("hasAuthority('SIG_EPP_GESTIONAR')")
    public ResponseEntity<SigPpeAssignmentResponse> replacePpe(
            @PathVariable("id") UUID id,
            @Valid @RequestBody ReplacePpeRequest request,
            Authentication auth
    ) {
        SigPpeAssignmentJpaEntity oldEntity = authorizationService.authorizePpeAssignment(auth, id, "SIG_EPP_GESTIONAR");

        StorageLocation location = storageLocationRepository.findById(request.sourceLocationId())
                .orElseThrow(() -> new SigResourceNotFoundException("Storage location not found: " + request.sourceLocationId()));
        Warehouse warehouse = warehouseRepository.findById(location.getWarehouseId())
                .orElseThrow(() -> new SigResourceNotFoundException("Warehouse not found: " + location.getWarehouseId()));
        UUID plantId = warehouse.getPlantId();

        authorizationService.authorizeScope(auth, oldEntity.getCompanyId(), plantId, null, "SIG_EPP_GESTIONAR");
        UUID actorUserId = authorizationService.getAuthenticatedUserId(auth);

        DeliverPpeCommand newCmd = new DeliverPpeCommand(
                oldEntity.getCompanyId(),
                plantId,
                oldEntity.getWorkerId(),
                oldEntity.getPpeDefinitionId(),
                request.sourceLocationId(),
                request.lotId(),
                request.quantity(),
                actorUserId,
                request.expiresAt(),
                request.notes()
        );

        return ResponseEntity.ok(SigPpeAssignmentResponse.fromDto(ppeService.replacePpe(id, newCmd)));
    }
}
