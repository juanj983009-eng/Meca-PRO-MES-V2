package com.mecapro.mes.downtime.api;

import com.mecapro.mes.downtime.api.dto.DowntimeEventResponse;
import com.mecapro.mes.downtime.api.dto.DowntimeReasonResponse;
import com.mecapro.mes.downtime.api.dto.StartDowntimeRequest;
import com.mecapro.mes.downtime.application.DowntimeQueryService;
import com.mecapro.mes.downtime.application.DowntimeService;
import com.mecapro.mes.downtime.application.dto.EndDowntimeCommand;
import com.mecapro.mes.downtime.application.dto.StartDowntimeCommand;
import com.mecapro.mes.downtime.domain.DowntimeEvent;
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
import java.util.List;
import java.util.UUID;

@RestController
public class DowntimeController {

    public static final String DEVICE_TOKEN_HEADER = "X-Device-Token";

    private final DowntimeService downtimeService;
    private final DowntimeQueryService downtimeQueryService;

    public DowntimeController(
            DowntimeService downtimeService,
            DowntimeQueryService downtimeQueryService
    ) {
        this.downtimeService = downtimeService;
        this.downtimeQueryService = downtimeQueryService;
    }

    @GetMapping("/api/v1/downtime-reasons")
    @PreAuthorize("hasAuthority('PARADA_VER')")
    public ResponseEntity<List<DowntimeReasonResponse>> getActiveReasons() {
        return ResponseEntity.ok(downtimeQueryService.listActiveReasons());
    }

    @PostMapping("/api/v1/executions/{executionId}/downtimes/start")
    @PreAuthorize("hasAuthority('PARADA_INICIAR')")
    public ResponseEntity<DowntimeEventResponse> startDowntime(
            @PathVariable("executionId") UUID executionId,
            @RequestHeader(value = DEVICE_TOKEN_HEADER, required = false) String rawDeviceToken,
            @Valid @RequestBody StartDowntimeRequest request,
            Authentication auth
    ) {
        validateDeviceToken(rawDeviceToken);
        StartDowntimeCommand cmd = new StartDowntimeCommand(
                executionId,
                request.reasonId(),
                request.note(),
                rawDeviceToken,
                auth
        );
        DowntimeEvent event = downtimeService.startDowntime(cmd);
        DowntimeEventResponse response = DowntimeEventResponse.from(event);
        URI location = URI.create("/api/v1/downtimes/" + event.getId());
        return ResponseEntity.created(location).body(response);
    }

    @PostMapping("/api/v1/downtimes/{downtimeId}/end")
    @PreAuthorize("hasAuthority('PARADA_FINALIZAR')")
    public ResponseEntity<DowntimeEventResponse> endDowntime(
            @PathVariable("downtimeId") UUID downtimeId,
            @RequestHeader(value = DEVICE_TOKEN_HEADER, required = false) String rawDeviceToken,
            Authentication auth
    ) {
        validateDeviceToken(rawDeviceToken);
        EndDowntimeCommand cmd = new EndDowntimeCommand(
                downtimeId,
                rawDeviceToken,
                auth
        );
        DowntimeEvent event = downtimeService.endDowntime(cmd);
        return ResponseEntity.ok(DowntimeEventResponse.from(event));
    }

    @GetMapping("/api/v1/executions/{executionId}/downtimes")
    @PreAuthorize("hasAuthority('PARADA_VER')")
    public ResponseEntity<List<DowntimeEventResponse>> getDowntimeHistory(
            @PathVariable("executionId") UUID executionId,
            Authentication auth
    ) {
        return ResponseEntity.ok(downtimeQueryService.getDowntimeHistory(executionId, auth));
    }

    @GetMapping("/api/v1/executions/{executionId}/downtimes/active")
    @PreAuthorize("hasAuthority('PARADA_VER')")
    public ResponseEntity<DowntimeEventResponse> getActiveDowntime(
            @PathVariable("executionId") UUID executionId,
            Authentication auth
    ) {
        return downtimeQueryService.getActiveDowntime(executionId, auth)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    private void validateDeviceToken(String rawDeviceToken) {
        if (rawDeviceToken == null || rawDeviceToken.isBlank()) {
            throw new BadCredentialsException("Device token header " + DEVICE_TOKEN_HEADER + " is required");
        }
    }
}
