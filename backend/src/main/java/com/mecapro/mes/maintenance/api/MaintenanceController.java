package com.mecapro.mes.maintenance.api;

import com.mecapro.mes.maintenance.api.dto.AssignTechnicianRequest;
import com.mecapro.mes.maintenance.api.dto.CancelFailureReportRequest;
import com.mecapro.mes.maintenance.api.dto.FailureReportDetailResponse;
import com.mecapro.mes.maintenance.api.dto.FailureReportResponse;
import com.mecapro.mes.maintenance.api.dto.FinishInterventionRequest;
import com.mecapro.mes.maintenance.api.dto.MachineMaintenanceHistoryResponse;
import com.mecapro.mes.maintenance.api.dto.MachineReleaseResponse;
import com.mecapro.mes.maintenance.api.dto.MaintenanceInterventionResponse;
import com.mecapro.mes.maintenance.api.dto.MaintenanceTechnicianDto;
import com.mecapro.mes.maintenance.api.dto.ReleaseMachineRequest;
import com.mecapro.mes.maintenance.api.dto.ReportFailureRequest;
import com.mecapro.mes.maintenance.api.dto.StartInterventionRequest;
import com.mecapro.mes.maintenance.application.FailureReportDetailView;
import com.mecapro.mes.maintenance.application.MachineMaintenanceHistoryView;
import com.mecapro.mes.maintenance.application.MaintenanceAuthorizationService;
import com.mecapro.mes.maintenance.application.MaintenanceCommands.AcknowledgeFailureCommand;
import com.mecapro.mes.maintenance.application.MaintenanceCommands.AssignTechnicianCommand;
import com.mecapro.mes.maintenance.application.MaintenanceCommands.CancelFailureReportCommand;
import com.mecapro.mes.maintenance.application.MaintenanceCommands.CloseFailureReportCommand;
import com.mecapro.mes.maintenance.application.MaintenanceCommands.FinishInterventionCommand;
import com.mecapro.mes.maintenance.application.MaintenanceCommands.ReleaseMachineCommand;
import com.mecapro.mes.maintenance.application.MaintenanceCommands.ReportFailureCommand;
import com.mecapro.mes.maintenance.application.MaintenanceCommands.StartInterventionCommand;
import com.mecapro.mes.maintenance.application.MaintenanceQueryService;
import com.mecapro.mes.maintenance.application.MaintenanceService;
import com.mecapro.mes.maintenance.domain.FailureReport;
import com.mecapro.mes.maintenance.domain.FailureReportStatus;
import com.mecapro.mes.maintenance.domain.FailureSeverity;
import com.mecapro.mes.maintenance.domain.MachineRelease;
import com.mecapro.mes.maintenance.domain.MaintenanceIntervention;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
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
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/maintenance")
public class MaintenanceController {

    private final MaintenanceService maintenanceService;
    private final MaintenanceQueryService queryService;
    private final MaintenanceAuthorizationService authorizationService;

    public MaintenanceController(
            MaintenanceService maintenanceService,
            MaintenanceQueryService queryService,
            MaintenanceAuthorizationService authorizationService
    ) {
        this.maintenanceService = Objects.requireNonNull(maintenanceService, "maintenanceService must not be null");
        this.queryService = Objects.requireNonNull(queryService, "queryService must not be null");
        this.authorizationService = Objects.requireNonNull(authorizationService, "authorizationService must not be null");
    }

    @PostMapping("/failure-reports")
    @PreAuthorize("hasAuthority('MANTENIMIENTO_REPORTAR')")
    public ResponseEntity<FailureReportResponse> reportFailure(
            @Valid @RequestBody ReportFailureRequest request,
            Authentication auth
    ) {
        authorizationService.authorizeMachineForReport(auth, request.machineId(), request.plantId(), "MANTENIMIENTO_REPORTAR");
        UUID actorUserId = authorizationService.getAuthenticatedUserId(auth);
        UUID actorWorkerId = authorizationService.getAuthenticatedWorkerId(auth);
        boolean requiresBlocking = request.requiresMachineBlocking() == null || request.requiresMachineBlocking();

        FailureReport created = maintenanceService.reportFailure(new ReportFailureCommand(
                request.machineId(),
                request.plantId(),
                request.operationExecutionId(),
                request.downtimeEventId(),
                request.symptomDescription(),
                request.category(),
                request.severity(),
                requiresBlocking,
                actorUserId,
                actorWorkerId
        ));
        return ResponseEntity.created(URI.create("/api/v1/maintenance/failure-reports/" + created.getId()))
                .body(FailureReportResponse.fromDomain(created, queryService.resolveWorkerDisplaysForReport(created)));
    }

    @GetMapping("/technicians")
    @PreAuthorize("hasAnyAuthority('MANTENIMIENTO_VER', 'MANTENIMIENTO_ASIGNAR', 'MANTENIMIENTO_INTERVENIR')")
    public ResponseEntity<List<MaintenanceTechnicianDto>> listEligibleTechnicians(
            @RequestParam(name = "companyId", required = false) UUID companyId,
            @RequestParam(name = "plantId", required = false) UUID plantId,
            @RequestParam(name = "areaId", required = false) UUID areaId,
            Authentication auth
    ) {
        UUID resolvedCompanyId = authorizationService.resolveCompanyId(auth, companyId);
        if (plantId != null || areaId != null) {
            authorizationService.authorizeScope(auth, resolvedCompanyId, plantId, areaId,
                    resolveAnyMaintenancePermission(auth));
        }
        return ResponseEntity.ok(queryService.listEligibleTechnicians(auth, resolvedCompanyId, plantId, areaId));
    }

    private String resolveAnyMaintenancePermission(Authentication auth) {
        if (auth != null) {
            for (var authority : auth.getAuthorities()) {
                String code = authority.getAuthority();
                if ("MANTENIMIENTO_ASIGNAR".equals(code)
                        || "MANTENIMIENTO_INTERVENIR".equals(code)
                        || "MANTENIMIENTO_VER".equals(code)) {
                    return code;
                }
            }
        }
        return "MANTENIMIENTO_VER";
    }

    @GetMapping("/failure-reports")
    @PreAuthorize("hasAuthority('MANTENIMIENTO_VER')")
    public ResponseEntity<List<FailureReportResponse>> listFailureReports(
            @RequestParam(name = "companyId", required = false) UUID companyId,
            @RequestParam(name = "plantId", required = false) UUID plantId,
            @RequestParam(name = "areaId", required = false) UUID areaId,
            @RequestParam(name = "machineId", required = false) UUID machineId,
            @RequestParam(name = "status", required = false) FailureReportStatus status,
            @RequestParam(name = "severity", required = false) FailureSeverity severity,
            Authentication auth
    ) {
        UUID resolvedCompanyId = authorizationService.resolveCompanyId(auth, companyId);
        if (plantId != null) {
            authorizationService.authorizeScope(auth, resolvedCompanyId, plantId, areaId, "MANTENIMIENTO_VER");
        }
        List<FailureReport> scoped = queryService
                .listFailureReports(resolvedCompanyId, status, plantId, areaId, machineId, severity)
                .stream()
                .filter(report -> authorizationService.isReportInScope(auth, report))
                .toList();
        var displays = queryService.resolveWorkerDisplaysForReports(scoped);
        List<FailureReportResponse> responses = scoped.stream()
                .map(r -> FailureReportResponse.fromDomain(r, displays))
                .toList();
        return ResponseEntity.ok(responses);
    }

    @GetMapping("/failure-reports/{id}")
    @PreAuthorize("hasAuthority('MANTENIMIENTO_VER')")
    public ResponseEntity<FailureReportDetailResponse> getFailureReportDetail(
            @PathVariable("id") UUID id,
            Authentication auth
    ) {
        authorizationService.authorizeFailureReport(auth, id, "MANTENIMIENTO_VER");
        FailureReportDetailView detail = queryService.getFailureReportDetail(id);
        var displays = queryService.resolveWorkerDisplaysForDetail(detail);
        return ResponseEntity.ok(FailureReportDetailResponse.fromView(detail, displays));
    }

    @PostMapping("/failure-reports/{id}/acknowledge")
    @PreAuthorize("hasAuthority('MANTENIMIENTO_VER')")
    public ResponseEntity<FailureReportResponse> acknowledge(
            @PathVariable("id") UUID id,
            Authentication auth
    ) {
        authorizationService.authorizeFailureReport(auth, id, "MANTENIMIENTO_VER");
        UUID actorUserId = authorizationService.getAuthenticatedUserId(auth);
        FailureReport updated = maintenanceService.acknowledge(new AcknowledgeFailureCommand(id, actorUserId));
        return ResponseEntity.ok(FailureReportResponse.fromDomain(updated, queryService.resolveWorkerDisplaysForReport(updated)));
    }

    @PostMapping("/failure-reports/{id}/assign")
    @PreAuthorize("hasAuthority('MANTENIMIENTO_ASIGNAR')")
    public ResponseEntity<FailureReportResponse> assignTechnician(
            @PathVariable("id") UUID id,
            @Valid @RequestBody AssignTechnicianRequest request,
            Authentication auth
    ) {
        authorizationService.authorizeFailureReport(auth, id, "MANTENIMIENTO_ASIGNAR");
        UUID actorUserId = authorizationService.getAuthenticatedUserId(auth);
        FailureReport updated = maintenanceService.assignTechnician(
                new AssignTechnicianCommand(id, request.technicianWorkerId(), actorUserId)
        );
        return ResponseEntity.ok(FailureReportResponse.fromDomain(updated, queryService.resolveWorkerDisplaysForReport(updated)));
    }

    @PostMapping("/failure-reports/{id}/interventions")
    @PreAuthorize("hasAuthority('MANTENIMIENTO_INTERVENIR')")
    public ResponseEntity<MaintenanceInterventionResponse> startIntervention(
            @PathVariable("id") UUID id,
            @Valid @RequestBody StartInterventionRequest request,
            Authentication auth
    ) {
        authorizationService.authorizeFailureReport(auth, id, "MANTENIMIENTO_INTERVENIR");
        UUID actorUserId = authorizationService.getAuthenticatedUserId(auth);
        MaintenanceIntervention created = maintenanceService.startIntervention(
                new StartInterventionCommand(id, request.technicianWorkerId(), actorUserId, request.observations())
        );
        var displays = queryService.resolveWorkerDisplays(List.of(created.getTechnicianWorkerId()));
        return ResponseEntity.created(URI.create("/api/v1/maintenance/interventions/" + created.getId()))
                .body(MaintenanceInterventionResponse.fromDomain(created, displays));
    }

    @PostMapping("/interventions/{id}/finish")
    @PreAuthorize("hasAuthority('MANTENIMIENTO_INTERVENIR')")
    public ResponseEntity<MaintenanceInterventionResponse> finishIntervention(
            @PathVariable("id") UUID id,
            @Valid @RequestBody FinishInterventionRequest request,
            Authentication auth
    ) {
        authorizationService.authorizeIntervention(auth, id, "MANTENIMIENTO_INTERVENIR");
        UUID actorUserId = authorizationService.getAuthenticatedUserId(auth);
        MaintenanceIntervention updated = maintenanceService.finishIntervention(new FinishInterventionCommand(
                id,
                request.result(),
                request.diagnosis(),
                request.actionsPerformed(),
                request.observations(),
                actorUserId
        ));
        var displays = queryService.resolveWorkerDisplays(List.of(updated.getTechnicianWorkerId()));
        return ResponseEntity.ok(MaintenanceInterventionResponse.fromDomain(updated, displays));
    }

    @PostMapping("/failure-reports/{id}/release")
    @PreAuthorize("hasAuthority('MANTENIMIENTO_LIBERAR')")
    public ResponseEntity<MachineReleaseResponse> releaseMachine(
            @PathVariable("id") UUID id,
            @Valid @RequestBody ReleaseMachineRequest request,
            Authentication auth
    ) {
        authorizationService.authorizeFailureReport(auth, id, "MANTENIMIENTO_LIBERAR");
        UUID actorUserId = authorizationService.getAuthenticatedUserId(auth);
        MachineRelease created = maintenanceService.releaseMachine(new ReleaseMachineCommand(
                id,
                actorUserId,
                request.verificationNotes(),
                request.observations()
        ));
        return ResponseEntity.created(URI.create("/api/v1/maintenance/failure-reports/" + id + "/release"))
                .body(MachineReleaseResponse.fromDomain(created));
    }

    @PostMapping("/failure-reports/{id}/close")
    @PreAuthorize("hasAuthority('MANTENIMIENTO_CERRAR')")
    public ResponseEntity<FailureReportResponse> closeReport(
            @PathVariable("id") UUID id,
            Authentication auth
    ) {
        authorizationService.authorizeFailureReport(auth, id, "MANTENIMIENTO_CERRAR");
        UUID actorUserId = authorizationService.getAuthenticatedUserId(auth);
        FailureReport closed = maintenanceService.closeReport(new CloseFailureReportCommand(id, actorUserId));
        return ResponseEntity.ok(FailureReportResponse.fromDomain(closed, queryService.resolveWorkerDisplaysForReport(closed)));
    }

    @PostMapping("/failure-reports/{id}/cancel")
    @PreAuthorize("hasAuthority('MANTENIMIENTO_CERRAR')")
    public ResponseEntity<FailureReportResponse> cancelReport(
            @PathVariable("id") UUID id,
            @Valid @RequestBody CancelFailureReportRequest request,
            Authentication auth
    ) {
        authorizationService.authorizeFailureReport(auth, id, "MANTENIMIENTO_CERRAR");
        UUID actorUserId = authorizationService.getAuthenticatedUserId(auth);
        FailureReport cancelled = maintenanceService.cancelReport(
                new CancelFailureReportCommand(id, request.cancellationReason(), actorUserId)
        );
        return ResponseEntity.ok(FailureReportResponse.fromDomain(cancelled, queryService.resolveWorkerDisplaysForReport(cancelled)));
    }

    @GetMapping("/machines/{machineId}/history")
    @PreAuthorize("hasAuthority('MANTENIMIENTO_VER')")
    public ResponseEntity<MachineMaintenanceHistoryResponse> getMachineHistory(
            @PathVariable("machineId") UUID machineId,
            Authentication auth
    ) {
        authorizationService.authorizeMachineRead(auth, machineId, "MANTENIMIENTO_VER");
        MachineMaintenanceHistoryView history = queryService.getMachineHistory(machineId);
        List<FailureReportDetailView> scopedViews = history.reports().stream()
                .filter(detail -> authorizationService.isReportInScope(auth, detail.report()))
                .toList();
        var displays = queryService.resolveWorkerDisplaysForDetails(scopedViews);
        List<FailureReportDetailResponse> scopedReports = scopedViews.stream()
                .map(detail -> FailureReportDetailResponse.fromView(detail, displays))
                .toList();
        return ResponseEntity.ok(new MachineMaintenanceHistoryResponse(machineId, scopedReports));
    }
}
