package com.mecapro.mes.execution.api;

import com.mecapro.mes.execution.api.dto.CompleteExecutionRequest;
import com.mecapro.mes.execution.api.dto.OperationExecutionResponse;
import com.mecapro.mes.execution.application.ExecutionAuthorizationService;
import com.mecapro.mes.execution.application.ExecutionQueryService;
import com.mecapro.mes.execution.application.ExecutionService;
import com.mecapro.mes.execution.application.dto.CompleteExecutionCommand;
import com.mecapro.mes.execution.application.dto.StartExecutionCommand;
import com.mecapro.mes.execution.domain.OperationExecution;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.UUID;

@RestController
public class ExecutionController {

    public static final String DEVICE_TOKEN_HEADER = "X-Device-Token";

    private final ExecutionService executionService;
    private final ExecutionAuthorizationService authorizationService;
    private final ExecutionQueryService queryService;

    public ExecutionController(
            ExecutionService executionService,
            ExecutionAuthorizationService authorizationService,
            ExecutionQueryService queryService) {
        this.executionService = executionService;
        this.authorizationService = authorizationService;
        this.queryService = queryService;
    }

    @PostMapping("/api/v1/schedules/{scheduleId}/executions/start")
    @PreAuthorize("hasAuthority('EJECUCION_INICIAR')")
    public ResponseEntity<OperationExecutionResponse> startExecution(
            @PathVariable("scheduleId") UUID scheduleId,
            @RequestHeader(value = DEVICE_TOKEN_HEADER, required = false) String rawDeviceToken,
            Authentication auth) {
        authorizationService.authorizeExecutionStart(auth, scheduleId);
        validateDeviceToken(rawDeviceToken);

        StartExecutionCommand cmd = new StartExecutionCommand(scheduleId, rawDeviceToken, auth);
        OperationExecution execution = executionService.startExecution(cmd);
        OperationExecutionResponse response = OperationExecutionResponse.from(execution);
        URI location = URI.create("/api/v1/executions/" + execution.getId());
        return ResponseEntity.created(location).body(response);
    }

    @PostMapping("/api/v1/executions/{executionId}/complete")
    @PreAuthorize("hasAuthority('EJECUCION_FINALIZAR')")
    public ResponseEntity<OperationExecutionResponse> completeExecution(
            @PathVariable("executionId") UUID executionId,
            @RequestHeader(value = DEVICE_TOKEN_HEADER, required = false) String rawDeviceToken,
            @Valid @RequestBody CompleteExecutionRequest request,
            Authentication auth) {
        authorizationService.authorizeExecutionComplete(auth, executionId);
        validateDeviceToken(rawDeviceToken);

        CompleteExecutionCommand cmd = new CompleteExecutionCommand(
                executionId, request.processedQty(), rawDeviceToken, auth
        );
        OperationExecution execution = executionService.completeExecution(cmd);
        return ResponseEntity.ok(OperationExecutionResponse.from(execution));
    }

    @GetMapping("/api/v1/executions/active")
    @PreAuthorize("hasAuthority('EJECUCION_VER')")
    public ResponseEntity<OperationExecutionResponse> getActiveExecution(
            @RequestHeader(value = DEVICE_TOKEN_HEADER, required = false) String rawDeviceToken,
            Authentication auth) {
        return queryService.getActiveExecution(rawDeviceToken, auth)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @GetMapping("/api/v1/executions/{executionId}")
    @PreAuthorize("hasAuthority('EJECUCION_VER')")
    public ResponseEntity<OperationExecutionResponse> getExecutionById(
            @PathVariable("executionId") UUID executionId,
            Authentication auth) {
        OperationExecutionResponse response = queryService.getExecutionById(executionId, auth);
        return ResponseEntity.ok(response);
    }

    private void validateDeviceToken(String rawDeviceToken) {
        if (rawDeviceToken == null || rawDeviceToken.isBlank()) {
            throw new BadCredentialsException("Device token header " + DEVICE_TOKEN_HEADER + " is required");
        }
    }
}
