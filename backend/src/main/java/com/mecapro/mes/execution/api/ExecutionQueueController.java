package com.mecapro.mes.execution.api;

import com.mecapro.mes.execution.api.dto.ExecutionQueueItemResponse;
import com.mecapro.mes.execution.application.ExecutionQueueQueryService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class ExecutionQueueController {

    private final ExecutionQueueQueryService queryService;

    public ExecutionQueueController(ExecutionQueueQueryService queryService) {
        this.queryService = queryService;
    }

    @GetMapping("/api/v1/execution-queue")
    @PreAuthorize("hasAuthority('EJECUCION_VER')")
    public ResponseEntity<List<ExecutionQueueItemResponse>> getExecutionQueue(
            @RequestHeader(value = ExecutionController.DEVICE_TOKEN_HEADER, required = false) String rawDeviceToken,
            Authentication auth) {
        List<ExecutionQueueItemResponse> queue = queryService.getExecutionQueue(rawDeviceToken, auth);
        return ResponseEntity.ok(queue);
    }
}
