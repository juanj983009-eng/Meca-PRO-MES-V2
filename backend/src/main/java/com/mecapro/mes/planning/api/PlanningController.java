package com.mecapro.mes.planning.api;

import com.mecapro.mes.planning.api.dto.CancelScheduleRequest;
import com.mecapro.mes.planning.api.dto.OperationScheduleHistoryDto;
import com.mecapro.mes.planning.api.dto.OperationScheduleResponse;
import com.mecapro.mes.planning.api.dto.PlanningQueueItemDto;
import com.mecapro.mes.planning.api.dto.ReadyOperationDto;
import com.mecapro.mes.planning.api.dto.ReorderQueueRequest;
import com.mecapro.mes.planning.api.dto.RescheduleOperationRequest;
import com.mecapro.mes.planning.api.dto.ScheduleOperationRequest;
import com.mecapro.mes.planning.api.dto.ShiftDto;
import com.mecapro.mes.planning.application.PlanningAuthorizationService;
import com.mecapro.mes.planning.application.PlanningQueryService;
import com.mecapro.mes.planning.application.PlanningService;
import com.mecapro.mes.planning.application.dto.CancelScheduleCommand;
import com.mecapro.mes.planning.application.dto.ReorderQueueCommand;
import com.mecapro.mes.planning.application.dto.RescheduleOperationCommand;
import com.mecapro.mes.planning.application.dto.ScheduleOperationCommand;
import com.mecapro.mes.planning.domain.OperationSchedule;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
public class PlanningController {

    private final PlanningService planningService;
    private final PlanningAuthorizationService authorizationService;
    private final PlanningQueryService queryService;

    public PlanningController(
            PlanningService planningService,
            PlanningAuthorizationService authorizationService,
            PlanningQueryService queryService) {
        this.planningService = planningService;
        this.authorizationService = authorizationService;
        this.queryService = queryService;
    }

    @GetMapping("/api/v1/planning/ready-operations")
    public ResponseEntity<List<ReadyOperationDto>> getReadyOperations(
            @RequestParam("plantId") UUID plantId,
            Authentication auth) {
        authorizationService.authorizePlantPlanningRead(auth, plantId);
        List<ReadyOperationDto> readyOps = queryService.getReadyOperations(plantId);
        return ResponseEntity.ok(readyOps);
    }

    @GetMapping("/api/v1/planning/operations/{operationId}/schedules")
    public ResponseEntity<List<OperationScheduleHistoryDto>> getOperationScheduleHistory(
            @PathVariable("operationId") UUID operationId,
            Authentication auth) {
        authorizationService.authorizeOperationHistoryRead(auth, operationId);
        List<OperationScheduleHistoryDto> history = queryService.getOperationScheduleHistory(operationId);
        return ResponseEntity.ok(history);
    }

    @GetMapping("/api/v1/planning/workstations/{workstationId}/queue")
    public ResponseEntity<List<PlanningQueueItemDto>> getAdministrativeQueue(
            @PathVariable("workstationId") UUID workstationId,
            @RequestParam("scheduledDate") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate scheduledDate,
            @RequestParam("shiftId") UUID shiftId,
            Authentication auth) {
        authorizationService.authorizeAdministrativeQueueRead(auth, workstationId);
        List<PlanningQueueItemDto> queue = queryService.getAdministrativeQueue(workstationId, scheduledDate, shiftId);
        return ResponseEntity.ok(queue);
    }

    @PostMapping("/api/v1/planning/operations/{operationId}/schedule")
    public ResponseEntity<OperationScheduleResponse> scheduleOperation(
            @PathVariable("operationId") UUID operationId,
            @Valid @RequestBody ScheduleOperationRequest request,
            Authentication auth) {
        authorizationService.authorizeScheduleCreation(auth, operationId, request.workstationId());
        UUID actorId = authorizationService.getAuthenticatedUserId(auth);

        ScheduleOperationCommand cmd = new ScheduleOperationCommand(
                operationId,
                request.workstationId(),
                request.shiftId(),
                request.scheduledDate(),
                request.queuePosition(),
                actorId
        );

        OperationSchedule created = planningService.scheduleOperation(cmd);
        return ResponseEntity.status(HttpStatus.CREATED).body(OperationScheduleResponse.from(created));
    }

    @PostMapping("/api/v1/planning/schedules/{scheduleId}/reschedule")
    public ResponseEntity<OperationScheduleResponse> rescheduleOperation(
            @PathVariable("scheduleId") UUID scheduleId,
            @Valid @RequestBody RescheduleOperationRequest request,
            Authentication auth) {
        authorizationService.authorizeReschedule(auth, scheduleId, request.targetWorkstationId());
        UUID actorId = authorizationService.getAuthenticatedUserId(auth);

        RescheduleOperationCommand cmd = new RescheduleOperationCommand(
                scheduleId,
                request.targetWorkstationId(),
                request.targetShiftId(),
                request.targetScheduledDate(),
                request.targetQueuePosition(),
                request.reason(),
                actorId
        );

        OperationSchedule rescheduled = planningService.rescheduleOperation(cmd);
        return ResponseEntity.ok(OperationScheduleResponse.from(rescheduled));
    }

    @PostMapping("/api/v1/planning/schedules/{scheduleId}/cancel")
    public ResponseEntity<Void> cancelSchedule(
            @PathVariable("scheduleId") UUID scheduleId,
            @Valid @RequestBody CancelScheduleRequest request,
            Authentication auth) {
        authorizationService.authorizeCancel(auth, scheduleId);
        UUID actorId = authorizationService.getAuthenticatedUserId(auth);

        CancelScheduleCommand cmd = new CancelScheduleCommand(
                scheduleId,
                request.reason(),
                actorId
        );

        planningService.cancelSchedule(cmd);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/api/v1/planning/workstations/{workstationId}/queue/reorder")
    public ResponseEntity<Void> reorderQueue(
            @PathVariable("workstationId") UUID workstationId,
            @Valid @RequestBody ReorderQueueRequest request,
            Authentication auth) {
        authorizationService.authorizeQueueReorder(auth, workstationId);
        UUID actorId = authorizationService.getAuthenticatedUserId(auth);

        ReorderQueueCommand cmd = new ReorderQueueCommand(
                workstationId,
                request.scheduledDate(),
                request.shiftId(),
                request.orderedScheduleIds(),
                actorId
        );

        planningService.reorderQueue(cmd);
        return ResponseEntity.ok().build();
    }

    @GetMapping("/api/v1/planning/shifts")
    public ResponseEntity<List<ShiftDto>> getActiveShiftsByPlant(
            @RequestParam("plantId") UUID plantId,
            Authentication auth) {
        authorizationService.authorizePlantPlanningRead(auth, plantId);
        List<ShiftDto> shifts = queryService.getActiveShiftsByPlant(plantId);
        return ResponseEntity.ok(shifts);
    }
}
