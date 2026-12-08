package com.mecapro.mes.sig.api;

import com.mecapro.mes.sig.api.dto.CancelSigCorrectiveActionRequest;
import com.mecapro.mes.sig.api.dto.CreateSigCorrectiveActionRequest;
import com.mecapro.mes.sig.api.dto.CreateSigEventRequest;
import com.mecapro.mes.sig.api.dto.DismissSigEventRequest;
import com.mecapro.mes.sig.api.dto.SigCorrectiveActionResponse;
import com.mecapro.mes.sig.api.dto.SigEventResponse;
import com.mecapro.mes.sig.api.dto.VerifySigCorrectiveActionRequest;
import com.mecapro.mes.sig.application.SigAuthorizationService;
import com.mecapro.mes.sig.application.SigCorrectiveActionApplicationService;
import com.mecapro.mes.sig.application.SigEventApplicationService;
import com.mecapro.mes.sig.application.command.CreateCorrectiveActionCommand;
import com.mecapro.mes.sig.application.command.CreateEventCommand;
import com.mecapro.mes.sig.application.dto.SigCorrectiveActionDto;
import com.mecapro.mes.sig.application.dto.SigEventDto;
import com.mecapro.mes.sig.domain.SigEventStatus;
import com.mecapro.mes.sig.domain.SigEventType;
import com.mecapro.mes.sig.domain.SigSeverity;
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
@RequestMapping("/api/v1/sig")
public class SigEventController {

    private final SigEventApplicationService eventService;
    private final SigCorrectiveActionApplicationService correctiveActionService;
    private final SigAuthorizationService authorizationService;

    public SigEventController(
            SigEventApplicationService eventService,
            SigCorrectiveActionApplicationService correctiveActionService,
            SigAuthorizationService authorizationService
    ) {
        this.eventService = Objects.requireNonNull(eventService, "eventService must not be null");
        this.correctiveActionService = Objects.requireNonNull(correctiveActionService, "correctiveActionService must not be null");
        this.authorizationService = Objects.requireNonNull(authorizationService, "authorizationService must not be null");
    }

    @PostMapping("/events")
    @PreAuthorize("hasAuthority('SIG_EVENTO_REGISTRAR')")
    public ResponseEntity<SigEventResponse> createEvent(
            @Valid @RequestBody CreateSigEventRequest request,
            Authentication auth
    ) {
        authorizationService.authorizeScope(auth, request.companyId(), request.plantId(), request.areaId(), "SIG_EVENTO_REGISTRAR");
        UUID actorUserId = authorizationService.getAuthenticatedUserId(auth);

        CreateEventCommand cmd = new CreateEventCommand(
                request.companyId(),
                request.plantId(),
                request.areaId(),
                request.workstationId(),
                request.machineId(),
                request.affectedWorkerId(),
                actorUserId,
                request.type(),
                request.severity(),
                request.occurredAt(),
                request.title(),
                request.description(),
                request.immediateAction()
        );

        SigEventDto created = eventService.createEvent(cmd);
        URI location = URI.create("/api/v1/sig/events/" + created.id());
        return ResponseEntity.created(location).body(SigEventResponse.fromDto(created));
    }

    @GetMapping("/events")
    @PreAuthorize("hasAuthority('SIG_VER')")
    public ResponseEntity<List<SigEventResponse>> listEvents(
            @RequestParam(name = "companyId", required = false) UUID companyId,
            @RequestParam(name = "plantId", required = false) UUID plantId,
            @RequestParam(name = "areaId", required = false) UUID areaId,
            @RequestParam(name = "type", required = false) SigEventType type,
            @RequestParam(name = "severity", required = false) SigSeverity severity,
            @RequestParam(name = "status", required = false) SigEventStatus status,
            Authentication auth
    ) {
        authorizationService.checkPermission(auth, "SIG_VER");

        List<SigEventDto> rawEvents = new ArrayList<>();
        if (areaId != null) {
            authorizationService.authorizeScope(auth, companyId, plantId, areaId, "SIG_VER");
            rawEvents.addAll(eventService.listEventsByArea(areaId));
        } else if (plantId != null) {
            authorizationService.authorizeScope(auth, companyId, plantId, null, "SIG_VER");
            rawEvents.addAll(eventService.listEventsByPlant(plantId));
        } else if (companyId != null) {
            authorizationService.authorizeCompanyCatalogRead(auth, companyId, "SIG_VER");
            rawEvents.addAll(eventService.listEventsByCompany(companyId));
        } else {
            Set<UUID> allowedAreaIds = authorizationService.getAllowedAreaIds(auth);
            Set<UUID> allowedPlantIds = authorizationService.getAllowedPlantIds(auth);

            if (!allowedAreaIds.isEmpty() && allowedPlantIds.isEmpty()) {
                // Strict Area User: only see events with area matching authorized areas
                for (UUID aid : allowedAreaIds) {
                    rawEvents.addAll(eventService.listEventsByArea(aid));
                }
            } else if (!allowedPlantIds.isEmpty()) {
                for (UUID pid : allowedPlantIds) {
                    rawEvents.addAll(eventService.listEventsByPlant(pid));
                }
            } else {
                throw new AccessDeniedException("Access denied: user has no authorized plant, area or company scope for events");
            }
        }

        List<SigEventResponse> filtered = rawEvents.stream()
                .filter(e -> type == null || e.type() == type)
                .filter(e -> severity == null || e.severity() == severity)
                .filter(e -> status == null || e.status() == status)
                .map(SigEventResponse::fromDto)
                .toList();

        return ResponseEntity.ok(filtered);
    }

    @GetMapping("/events/{id}")
    @PreAuthorize("hasAuthority('SIG_VER')")
    public ResponseEntity<SigEventResponse> getEventById(
            @PathVariable("id") UUID id,
            Authentication auth
    ) {
        authorizationService.authorizeEvent(auth, id, "SIG_VER");
        return ResponseEntity.ok(SigEventResponse.fromDto(eventService.getEvent(id)));
    }

    @PostMapping({"/events/{id}/investigation", "/events/{id}/investigation/start"})
    @PreAuthorize("hasAuthority('SIG_EVENTO_GESTIONAR')")
    public ResponseEntity<SigEventResponse> startInvestigation(
            @PathVariable("id") UUID id,
            Authentication auth
    ) {
        authorizationService.authorizeEvent(auth, id, "SIG_EVENTO_GESTIONAR");
        UUID actorUserId = authorizationService.getAuthenticatedUserId(auth);
        return ResponseEntity.ok(SigEventResponse.fromDto(eventService.startInvestigation(id, actorUserId)));
    }

    @PostMapping({"/events/{id}/require-actions", "/events/{id}/actions-required"})
    @PreAuthorize("hasAuthority('SIG_EVENTO_GESTIONAR')")
    public ResponseEntity<SigEventResponse> requireActions(
            @PathVariable("id") UUID id,
            Authentication auth
    ) {
        authorizationService.authorizeEvent(auth, id, "SIG_EVENTO_GESTIONAR");
        return ResponseEntity.ok(SigEventResponse.fromDto(eventService.requireActions(id)));
    }

    @PostMapping("/events/{id}/dismiss")
    @PreAuthorize("hasAuthority('SIG_CERRAR')")
    public ResponseEntity<SigEventResponse> dismissEvent(
            @PathVariable("id") UUID id,
            @Valid @RequestBody DismissSigEventRequest request,
            Authentication auth
    ) {
        authorizationService.authorizeEvent(auth, id, "SIG_CERRAR");
        UUID actorUserId = authorizationService.getAuthenticatedUserId(auth);
        return ResponseEntity.ok(SigEventResponse.fromDto(eventService.dismissEvent(id, actorUserId, request.reason())));
    }

    @PostMapping("/events/{id}/close")
    @PreAuthorize("hasAuthority('SIG_CERRAR')")
    public ResponseEntity<SigEventResponse> closeEvent(
            @PathVariable("id") UUID id,
            Authentication auth
    ) {
        authorizationService.authorizeEvent(auth, id, "SIG_CERRAR");
        UUID actorUserId = authorizationService.getAuthenticatedUserId(auth);
        return ResponseEntity.ok(SigEventResponse.fromDto(eventService.closeEvent(id, actorUserId)));
    }

    // Corrective Actions

    @PostMapping("/events/{eventId}/actions")
    @PreAuthorize("hasAuthority('SIG_EVENTO_GESTIONAR')")
    public ResponseEntity<SigCorrectiveActionResponse> createCorrectiveAction(
            @PathVariable("eventId") UUID eventId,
            @Valid @RequestBody CreateSigCorrectiveActionRequest request,
            Authentication auth
    ) {
        authorizationService.authorizeEvent(auth, eventId, "SIG_EVENTO_GESTIONAR");
        UUID actorUserId = authorizationService.getAuthenticatedUserId(auth);

        CreateCorrectiveActionCommand cmd = new CreateCorrectiveActionCommand(
                eventId,
                request.description(),
                request.responsibleWorkerId(),
                actorUserId,
                request.dueDate()
        );

        SigCorrectiveActionDto created = correctiveActionService.createAction(cmd);
        URI location = URI.create("/api/v1/sig/actions/" + created.id());
        return ResponseEntity.created(location).body(SigCorrectiveActionResponse.fromDto(created));
    }

    @GetMapping("/events/{eventId}/actions")
    @PreAuthorize("hasAuthority('SIG_VER')")
    public ResponseEntity<List<SigCorrectiveActionResponse>> listActionsByEvent(
            @PathVariable("eventId") UUID eventId,
            Authentication auth
    ) {
        authorizationService.authorizeEvent(auth, eventId, "SIG_VER");
        List<SigCorrectiveActionResponse> actions = correctiveActionService.listActionsByEvent(eventId).stream()
                .map(SigCorrectiveActionResponse::fromDto)
                .toList();
        return ResponseEntity.ok(actions);
    }

    @GetMapping({"/actions/{id}", "/events/actions/{id}"})
    @PreAuthorize("hasAuthority('SIG_VER')")
    public ResponseEntity<SigCorrectiveActionResponse> getActionById(
            @PathVariable("id") UUID id,
            Authentication auth
    ) {
        authorizationService.authorizeAction(auth, id, "SIG_VER");
        return ResponseEntity.ok(SigCorrectiveActionResponse.fromDto(correctiveActionService.getAction(id)));
    }

    @PostMapping("/actions/{id}/start")
    @PreAuthorize("hasAuthority('SIG_EVENTO_GESTIONAR')")
    public ResponseEntity<SigCorrectiveActionResponse> startAction(
            @PathVariable("id") UUID id,
            Authentication auth
    ) {
        authorizationService.authorizeAction(auth, id, "SIG_EVENTO_GESTIONAR");
        return ResponseEntity.ok(SigCorrectiveActionResponse.fromDto(correctiveActionService.startAction(id)));
    }

    @PostMapping("/actions/{id}/complete")
    @PreAuthorize("hasAuthority('SIG_EVENTO_GESTIONAR')")
    public ResponseEntity<SigCorrectiveActionResponse> completeAction(
            @PathVariable("id") UUID id,
            Authentication auth
    ) {
        authorizationService.authorizeAction(auth, id, "SIG_EVENTO_GESTIONAR");
        return ResponseEntity.ok(SigCorrectiveActionResponse.fromDto(correctiveActionService.completeAction(id)));
    }

    @PostMapping("/actions/{id}/verify")
    @PreAuthorize("hasAuthority('SIG_CERRAR')")
    public ResponseEntity<SigCorrectiveActionResponse> verifyAction(
            @PathVariable("id") UUID id,
            @Valid @RequestBody VerifySigCorrectiveActionRequest request,
            Authentication auth
    ) {
        authorizationService.authorizeAction(auth, id, "SIG_CERRAR");
        UUID actorUserId = authorizationService.getAuthenticatedUserId(auth);
        return ResponseEntity.ok(SigCorrectiveActionResponse.fromDto(correctiveActionService.verifyAction(id, actorUserId, request.verificationNotes())));
    }

    @PostMapping("/actions/{id}/cancel")
    @PreAuthorize("hasAuthority('SIG_CERRAR')")
    public ResponseEntity<SigCorrectiveActionResponse> cancelAction(
            @PathVariable("id") UUID id,
            @Valid @RequestBody CancelSigCorrectiveActionRequest request,
            Authentication auth
    ) {
        authorizationService.authorizeAction(auth, id, "SIG_CERRAR");
        UUID actorUserId = authorizationService.getAuthenticatedUserId(auth);
        return ResponseEntity.ok(SigCorrectiveActionResponse.fromDto(correctiveActionService.cancelAction(id, actorUserId, request.reason())));
    }
}
