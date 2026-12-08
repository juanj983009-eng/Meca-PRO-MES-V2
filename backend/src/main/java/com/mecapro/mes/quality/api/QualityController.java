package com.mecapro.mes.quality.api;

import com.mecapro.mes.quality.api.dto.CompleteInspectionRequest;
import com.mecapro.mes.quality.api.dto.CreateNonConformityRequest;
import com.mecapro.mes.quality.api.dto.DispositionRequest;
import com.mecapro.mes.quality.api.dto.ReleaseInspectionRequest;
import com.mecapro.mes.quality.api.dto.StartInspectionRequest;
import com.mecapro.mes.quality.application.QualityAuthorizationService;
import com.mecapro.mes.quality.application.QualityQueryService;
import com.mecapro.mes.quality.application.QualityService;
import com.mecapro.mes.quality.application.dto.CompleteInspectionCommand;
import com.mecapro.mes.quality.application.dto.CreateNonConformityCommand;
import com.mecapro.mes.quality.application.dto.DisposeReworkCommand;
import com.mecapro.mes.quality.application.dto.DisposeScrapCommand;
import com.mecapro.mes.quality.application.dto.HpQualitySummary;
import com.mecapro.mes.quality.application.dto.MeasurementItemInput;
import com.mecapro.mes.quality.application.dto.NonConformityDetail;
import com.mecapro.mes.quality.application.dto.QualityInspectionDetail;
import com.mecapro.mes.quality.application.dto.QualityInspectionHistoryItem;
import com.mecapro.mes.quality.application.dto.QualityQueueItem;
import com.mecapro.mes.quality.application.dto.QualityReleaseDetail;
import com.mecapro.mes.quality.application.dto.ReleaseInspectionCommand;
import com.mecapro.mes.quality.application.dto.StartInspectionCommand;
import com.mecapro.mes.quality.application.exception.QualityResourceNotFoundException;
import com.mecapro.mes.quality.domain.NonConformity;
import com.mecapro.mes.quality.domain.QualityInspection;
import com.mecapro.mes.quality.domain.QualityRelease;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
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
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/quality")
public class QualityController {

    private final QualityService qualityService;
    private final QualityQueryService qualityQueryService;
    private final QualityAuthorizationService authorizationService;

    public QualityController(
            QualityService qualityService,
            QualityQueryService qualityQueryService,
            QualityAuthorizationService authorizationService
    ) {
        this.qualityService = Objects.requireNonNull(qualityService, "qualityService must not be null");
        this.qualityQueryService = Objects.requireNonNull(qualityQueryService, "qualityQueryService must not be null");
        this.authorizationService = Objects.requireNonNull(authorizationService, "authorizationService must not be null");
    }

    @GetMapping("/queue")
    @PreAuthorize("hasAuthority('CALIDAD_VER')")
    public ResponseEntity<List<QualityQueueItem>> getQualityQueue(
            @RequestParam(name = "plantId", required = false) UUID plantId,
            Authentication auth
    ) {
        authorizationService.checkPermission(auth, "CALIDAD_VER");

        if (plantId != null) {
            authorizationService.authorizePlant(auth, plantId, "CALIDAD_VER");
            return ResponseEntity.ok(qualityQueryService.getQualityQueue(plantId));
        }

        Set<UUID> allowedPlantIds = authorizationService.getAllowedPlantIds(auth);
        if (allowedPlantIds.isEmpty()) {
            throw new AccessDeniedException("Access denied: user has no authorized plant or company scope for quality queue");
        }

        List<QualityQueueItem> queue = new ArrayList<>();
        for (UUID pid : allowedPlantIds) {
            queue.addAll(qualityQueryService.getQualityQueue(pid));
        }
        queue.sort(Comparator.comparing(QualityQueueItem::productionCompletedAt, Comparator.nullsLast(Comparator.reverseOrder())));
        return ResponseEntity.ok(queue);
    }

    @GetMapping("/inspections/{id}")
    @PreAuthorize("hasAuthority('CALIDAD_VER')")
    public ResponseEntity<QualityInspectionDetail> getInspectionById(
            @PathVariable("id") UUID id,
            Authentication auth
    ) {
        authorizationService.authorizeInspection(auth, id, "CALIDAD_VER");
        return ResponseEntity.ok(qualityQueryService.getInspectionDetail(id));
    }

    @GetMapping("/hps/{hpId}/summary")
    @PreAuthorize("hasAuthority('CALIDAD_VER')")
    public ResponseEntity<HpQualitySummary> getHpQualitySummary(
            @PathVariable("hpId") UUID hpId,
            Authentication auth
    ) {
        authorizationService.authorizeHp(auth, hpId, "CALIDAD_VER");
        return ResponseEntity.ok(qualityQueryService.getHpQualitySummary(hpId));
    }

    @GetMapping("/hps/{hpId}/active-inspection")
    @PreAuthorize("hasAuthority('CALIDAD_VER')")
    public ResponseEntity<QualityInspectionDetail> getActiveInspection(
            @PathVariable("hpId") UUID hpId,
            Authentication auth
    ) {
        authorizationService.authorizeHp(auth, hpId, "CALIDAD_VER");
        return qualityQueryService.getActiveInspection(hpId)
                .map(ResponseEntity::ok)
                .orElseThrow(() -> new QualityResourceNotFoundException("No active inspection found for HP: " + hpId));
    }

    @GetMapping("/hps/{hpId}/inspections")
    @PreAuthorize("hasAuthority('CALIDAD_VER')")
    public ResponseEntity<List<QualityInspectionHistoryItem>> getInspectionHistory(
            @PathVariable("hpId") UUID hpId,
            Authentication auth
    ) {
        authorizationService.authorizeHp(auth, hpId, "CALIDAD_VER");
        return ResponseEntity.ok(qualityQueryService.getInspectionHistory(hpId));
    }

    @GetMapping("/inspections/{id}/non-conformities")
    @PreAuthorize("hasAuthority('CALIDAD_VER')")
    public ResponseEntity<List<NonConformityDetail>> getNonConformities(
            @PathVariable("id") UUID id,
            Authentication auth
    ) {
        authorizationService.authorizeInspection(auth, id, "CALIDAD_VER");
        return ResponseEntity.ok(qualityQueryService.getNonConformities(id));
    }

    @GetMapping("/non-conformities/{id}")
    @PreAuthorize("hasAuthority('CALIDAD_VER')")
    public ResponseEntity<NonConformityDetail> getNonConformityById(
            @PathVariable("id") UUID id,
            Authentication auth
    ) {
        authorizationService.authorizeNonConformity(auth, id, "CALIDAD_VER");
        return ResponseEntity.ok(qualityQueryService.getNonConformityDetail(id));
    }

    @PostMapping("/inspections")
    @PreAuthorize("hasAuthority('CALIDAD_INSPECCIONAR')")
    public ResponseEntity<QualityInspectionDetail> startInspection(
            @Valid @RequestBody StartInspectionRequest request,
            Authentication auth
    ) {
        authorizationService.authorizeHp(auth, request.hpId(), "CALIDAD_INSPECCIONAR");
        UUID actorUserId = authorizationService.getAuthenticatedUserId(auth);

        StartInspectionCommand cmd = new StartInspectionCommand(
                request.hpId(),
                actorUserId,
                null,
                null
        );
        QualityInspection inspection = qualityService.startInspection(cmd);
        QualityInspectionDetail detail = qualityQueryService.getInspectionDetail(inspection.getId());
        URI location = URI.create("/api/v1/quality/inspections/" + inspection.getId());
        return ResponseEntity.created(location).body(detail);
    }

    @PostMapping("/inspections/{id}/complete")
    @PreAuthorize("hasAuthority('CALIDAD_INSPECCIONAR')")
    public ResponseEntity<QualityInspectionDetail> completeInspection(
            @PathVariable("id") UUID id,
            @Valid @RequestBody CompleteInspectionRequest request,
            Authentication auth
    ) {
        authorizationService.authorizeInspection(auth, id, "CALIDAD_INSPECCIONAR");

        List<MeasurementItemInput> measurementInputs = request.measurements() != null
                ? request.measurements().stream().map(m -> new MeasurementItemInput(
                        m.measurementType(),
                        m.characteristic(),
                        m.nominalValue(),
                        m.toleranceMin(),
                        m.toleranceMax(),
                        m.measuredValue(),
                        m.observedValue(),
                        Boolean.TRUE.equals(m.conforming()),
                        m.notes()
                )).toList()
                : List.of();

        CompleteInspectionCommand cmd = new CompleteInspectionCommand(
                id,
                request.inspectedQty(),
                request.conformingQty(),
                request.nonconformingQty(),
                request.observations(),
                measurementInputs,
                null
        );
        qualityService.completeInspection(cmd);
        return ResponseEntity.ok(qualityQueryService.getInspectionDetail(id));
    }

    @PostMapping("/inspections/{id}/release")
    @PreAuthorize("hasAuthority('CALIDAD_LIBERAR')")
    public ResponseEntity<QualityReleaseDetail> releaseInspection(
            @PathVariable("id") UUID id,
            @RequestBody(required = false) ReleaseInspectionRequest request,
            Authentication auth
    ) {
        authorizationService.authorizeInspection(auth, id, "CALIDAD_LIBERAR");
        UUID actorUserId = authorizationService.getAuthenticatedUserId(auth);
        String notes = request != null ? request.notes() : null;

        ReleaseInspectionCommand cmd = new ReleaseInspectionCommand(id, actorUserId, notes, null);
        QualityRelease release = qualityService.releaseInspection(cmd);
        return ResponseEntity.status(HttpStatus.CREATED).body(QualityReleaseDetail.from(release));
    }

    @PostMapping("/inspections/{id}/non-conformities")
    @PreAuthorize("hasAuthority('NC_CREAR')")
    public ResponseEntity<NonConformityDetail> createNonConformity(
            @PathVariable("id") UUID id,
            @Valid @RequestBody CreateNonConformityRequest request,
            Authentication auth
    ) {
        authorizationService.authorizeInspection(auth, id, "NC_CREAR");
        UUID actorUserId = authorizationService.getAuthenticatedUserId(auth);

        CreateNonConformityCommand cmd = new CreateNonConformityCommand(
                id,
                request.affectedQty(),
                request.defectCode(),
                request.description(),
                actorUserId,
                null
        );
        NonConformity nc = qualityService.createNonConformity(cmd);
        NonConformityDetail detail = qualityQueryService.getNonConformityDetail(nc.getId());
        URI location = URI.create("/api/v1/quality/non-conformities/" + nc.getId());
        return ResponseEntity.created(location).body(detail);
    }

    @PostMapping("/non-conformities/{id}/disposition")
    @PreAuthorize("hasAuthority('NC_DISPONER')")
    public ResponseEntity<NonConformityDetail> disposeNonConformity(
            @PathVariable("id") UUID id,
            @Valid @RequestBody DispositionRequest request,
            Authentication auth
    ) {
        authorizationService.authorizeNonConformity(auth, id, "NC_DISPONER");
        UUID actorUserId = authorizationService.getAuthenticatedUserId(auth);

        String disposition = request.disposition() != null ? request.disposition().trim().toUpperCase() : "";
        if ("REWORK".equals(disposition)) {
            if (request.reworkDescription() == null || request.reworkDescription().isBlank()) {
                throw new IllegalArgumentException("reworkDescription must not be blank for REWORK disposition");
            }
            DisposeReworkCommand cmd = new DisposeReworkCommand(
                    id,
                    request.reworkDescription().trim(),
                    request.estimatedMinutes(),
                    actorUserId,
                    null
            );
            qualityService.disposeNonConformityAsRework(cmd);
        } else if ("SCRAP".equals(disposition)) {
            if (request.scrapReasonCode() == null || request.scrapReasonCode().isBlank()) {
                throw new IllegalArgumentException("scrapReasonCode must not be blank for SCRAP disposition");
            }
            DisposeScrapCommand cmd = new DisposeScrapCommand(
                    id,
                    request.scrapReasonCode().trim(),
                    request.notes(),
                    actorUserId,
                    null
            );
            qualityService.disposeNonConformityAsScrap(cmd);
        } else {
            throw new IllegalArgumentException("Invalid disposition: " + request.disposition() + ". Must be REWORK or SCRAP");
        }

        return ResponseEntity.ok(qualityQueryService.getNonConformityDetail(id));
    }
}
