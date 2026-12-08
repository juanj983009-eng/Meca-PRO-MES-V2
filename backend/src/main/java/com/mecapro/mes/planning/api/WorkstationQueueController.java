package com.mecapro.mes.planning.api;

import com.mecapro.mes.planning.api.dto.FloorQueueItemDto;
import com.mecapro.mes.planning.application.PlanningAuthorizationService;
import com.mecapro.mes.planning.application.PlanningQueryService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
public class WorkstationQueueController {

    private final PlanningAuthorizationService authorizationService;
    private final PlanningQueryService queryService;

    public WorkstationQueueController(
            PlanningAuthorizationService authorizationService,
            PlanningQueryService queryService) {
        this.authorizationService = authorizationService;
        this.queryService = queryService;
    }

    @GetMapping("/api/v1/workstations/{workstationId}/queue")
    public ResponseEntity<List<FloorQueueItemDto>> getFloorQueue(
            @PathVariable("workstationId") UUID workstationId,
            @RequestParam("scheduledDate") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate scheduledDate,
            @RequestParam("shiftId") UUID shiftId,
            Authentication auth) {
        authorizationService.authorizeFloorQueueRead(auth, workstationId);
        List<FloorQueueItemDto> queue = queryService.getFloorQueue(workstationId, scheduledDate, shiftId);
        return ResponseEntity.ok(queue);
    }
}
