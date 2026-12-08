package com.mecapro.mes.sig.api;

import com.mecapro.mes.sig.api.dto.ActivateRiskAssessmentRequest;
import com.mecapro.mes.sig.api.dto.AddRiskAssessmentItemRequest;
import com.mecapro.mes.sig.api.dto.CreateRiskAssessmentRequest;
import com.mecapro.mes.sig.api.dto.SigRiskAssessmentItemResponse;
import com.mecapro.mes.sig.api.dto.SigRiskAssessmentResponse;
import com.mecapro.mes.sig.application.SigAuthorizationService;
import com.mecapro.mes.sig.application.SigRiskAssessmentApplicationService;
import com.mecapro.mes.sig.application.command.AddRiskAssessmentItemCommand;
import com.mecapro.mes.sig.application.command.CreateRiskAssessmentCommand;
import com.mecapro.mes.sig.application.dto.SigRiskAssessmentDto;
import com.mecapro.mes.sig.application.dto.SigRiskAssessmentItemDto;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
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
@RequestMapping("/api/v1/sig/risk-assessments")
public class SigRiskAssessmentController {

    private final SigRiskAssessmentApplicationService assessmentService;
    private final SigAuthorizationService authorizationService;

    public SigRiskAssessmentController(
            SigRiskAssessmentApplicationService assessmentService,
            SigAuthorizationService authorizationService
    ) {
        this.assessmentService = Objects.requireNonNull(assessmentService, "assessmentService must not be null");
        this.authorizationService = Objects.requireNonNull(authorizationService, "authorizationService must not be null");
    }

    @PostMapping
    @PreAuthorize("hasAuthority('SIG_IPERC_GESTIONAR')")
    public ResponseEntity<SigRiskAssessmentResponse> createRiskAssessment(
            @Valid @RequestBody CreateRiskAssessmentRequest request,
            Authentication auth
    ) {
        authorizationService.authorizeScope(auth, request.companyId(), request.plantId(), request.areaId(), "SIG_IPERC_GESTIONAR");
        UUID actorUserId = authorizationService.getAuthenticatedUserId(auth);

        CreateRiskAssessmentCommand cmd = new CreateRiskAssessmentCommand(
                request.companyId(),
                request.plantId(),
                request.areaId(),
                request.code(),
                request.name(),
                actorUserId
        );

        SigRiskAssessmentDto created = assessmentService.createRiskAssessment(cmd);
        URI location = URI.create("/api/v1/sig/risk-assessments/" + created.id());
        return ResponseEntity.created(location).body(SigRiskAssessmentResponse.fromDto(created));
    }

    @GetMapping
    @PreAuthorize("hasAuthority('SIG_VER')")
    public ResponseEntity<List<SigRiskAssessmentResponse>> listRiskAssessments(
            @RequestParam(name = "companyId", required = false) UUID companyId,
            @RequestParam(name = "plantId", required = false) UUID plantId,
            @RequestParam(name = "areaId", required = false) UUID areaId,
            Authentication auth
    ) {
        authorizationService.checkPermission(auth, "SIG_VER");

        List<SigRiskAssessmentDto> list = new ArrayList<>();
        if (areaId != null) {
            authorizationService.authorizeScope(auth, companyId, plantId, areaId, "SIG_VER");
            list.addAll(assessmentService.listAssessmentsByArea(areaId));
        } else if (plantId != null) {
            authorizationService.authorizeScope(auth, companyId, plantId, null, "SIG_VER");
            list.addAll(assessmentService.listAssessmentsByPlant(companyId, plantId));
        } else if (companyId != null) {
            authorizationService.authorizeCompanyCatalogRead(auth, companyId, "SIG_VER");
            list.addAll(assessmentService.listAssessmentsByCompany(companyId));
        } else {
            Set<UUID> allowedAreaIds = authorizationService.getAllowedAreaIds(auth);
            Set<UUID> allowedPlantIds = authorizationService.getAllowedPlantIds(auth);

            if (!allowedAreaIds.isEmpty() && allowedPlantIds.isEmpty()) {
                // Strict Area user
                for (UUID aid : allowedAreaIds) {
                    list.addAll(assessmentService.listAssessmentsByArea(aid));
                }
            } else if (!allowedPlantIds.isEmpty()) {
                for (UUID pid : allowedPlantIds) {
                    list.addAll(assessmentService.listAssessmentsByPlant(null, pid));
                }
            } else {
                throw new AccessDeniedException("Access denied: user has no authorized plant, area or company scope for risk assessments");
            }
        }

        return ResponseEntity.ok(list.stream().map(SigRiskAssessmentResponse::fromDto).toList());
    }

    @GetMapping("/active")
    @PreAuthorize("hasAuthority('SIG_VER')")
    public ResponseEntity<SigRiskAssessmentResponse> getActiveRiskAssessment(
            @RequestParam(name = "companyId") UUID companyId,
            @RequestParam(name = "plantId") UUID plantId,
            @RequestParam(name = "areaId", required = false) UUID areaId,
            @RequestParam(name = "code") String code,
            Authentication auth
    ) {
        authorizationService.authorizeScope(auth, companyId, plantId, areaId, "SIG_VER");
        return assessmentService.getActiveAssessment(companyId, plantId, areaId, code)
                .map(SigRiskAssessmentResponse::fromDto)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('SIG_VER')")
    public ResponseEntity<SigRiskAssessmentResponse> getRiskAssessmentById(
            @PathVariable("id") UUID id,
            Authentication auth
    ) {
        authorizationService.authorizeRiskAssessment(auth, id, "SIG_VER");
        return ResponseEntity.ok(SigRiskAssessmentResponse.fromDto(assessmentService.getAssessment(id)));
    }

    @PostMapping("/{id}/items")
    @PreAuthorize("hasAuthority('SIG_IPERC_GESTIONAR')")
    public ResponseEntity<SigRiskAssessmentItemResponse> addRiskAssessmentItem(
            @PathVariable("id") UUID id,
            @Valid @RequestBody AddRiskAssessmentItemRequest request,
            Authentication auth
    ) {
        authorizationService.authorizeRiskAssessment(auth, id, "SIG_IPERC_GESTIONAR");

        AddRiskAssessmentItemCommand cmd = new AddRiskAssessmentItemCommand(
                id,
                request.processName(),
                request.activity(),
                request.routine(),
                request.hazard(),
                request.risk(),
                request.existingControls(),
                request.proposedControls(),
                request.probability(),
                request.severity(),
                request.responsibleUserId()
        );

        SigRiskAssessmentItemDto created = assessmentService.addRiskAssessmentItem(cmd);
        URI location = URI.create("/api/v1/sig/risk-assessments/" + id + "/items/" + created.id());
        return ResponseEntity.created(location).body(SigRiskAssessmentItemResponse.fromDto(created));
    }

    @GetMapping("/{id}/items")
    @PreAuthorize("hasAuthority('SIG_VER')")
    public ResponseEntity<List<SigRiskAssessmentItemResponse>> listItems(
            @PathVariable("id") UUID id,
            Authentication auth
    ) {
        authorizationService.authorizeRiskAssessment(auth, id, "SIG_VER");
        List<SigRiskAssessmentItemResponse> items = assessmentService.listItems(id).stream()
                .map(SigRiskAssessmentItemResponse::fromDto)
                .toList();
        return ResponseEntity.ok(items);
    }

    @PostMapping({"/{id}/revision", "/{id}/revisions"})
    @PreAuthorize("hasAuthority('SIG_IPERC_GESTIONAR')")
    public ResponseEntity<SigRiskAssessmentResponse> createRevision(
            @PathVariable("id") UUID id,
            Authentication auth
    ) {
        authorizationService.authorizeRiskAssessment(auth, id, "SIG_IPERC_GESTIONAR");
        UUID actorUserId = authorizationService.getAuthenticatedUserId(auth);
        SigRiskAssessmentDto revision = assessmentService.createRevision(id, actorUserId);
        URI location = URI.create("/api/v1/sig/risk-assessments/" + revision.id());
        return ResponseEntity.created(location).body(SigRiskAssessmentResponse.fromDto(revision));
    }

    @PostMapping("/{id}/activate")
    @PreAuthorize("hasAuthority('SIG_CERRAR')")
    public ResponseEntity<SigRiskAssessmentResponse> activateRiskAssessment(
            @PathVariable("id") UUID id,
            @Valid @RequestBody ActivateRiskAssessmentRequest request,
            Authentication auth
    ) {
        authorizationService.authorizeRiskAssessment(auth, id, "SIG_CERRAR");
        UUID actorUserId = authorizationService.getAuthenticatedUserId(auth);
        return ResponseEntity.ok(SigRiskAssessmentResponse.fromDto(assessmentService.activateRiskAssessment(id, actorUserId, request.effectiveFrom())));
    }

    @PostMapping("/{id}/archive")
    @PreAuthorize("hasAuthority('SIG_IPERC_GESTIONAR')")
    public ResponseEntity<SigRiskAssessmentResponse> archiveRiskAssessment(
            @PathVariable("id") UUID id,
            Authentication auth
    ) {
        authorizationService.authorizeRiskAssessment(auth, id, "SIG_IPERC_GESTIONAR");
        return ResponseEntity.ok(SigRiskAssessmentResponse.fromDto(assessmentService.archiveRiskAssessment(id)));
    }
}
