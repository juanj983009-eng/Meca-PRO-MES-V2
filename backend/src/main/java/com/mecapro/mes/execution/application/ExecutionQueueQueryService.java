package com.mecapro.mes.execution.application;

import com.mecapro.mes.execution.api.dto.ExecutionQueueItemResponse;
import com.mecapro.mes.execution.domain.exception.DeviceNotConfiguredException;
import com.mecapro.mes.organization.domain.Workstation;
import com.mecapro.mes.planning.domain.OperationSchedule;
import com.mecapro.mes.planning.infrastructure.OperationScheduleRepository;
import com.mecapro.mes.resources.application.DeviceTokenService;
import com.mecapro.mes.resources.domain.Device;
import com.mecapro.mes.resources.domain.DeviceAssignment;
import com.mecapro.mes.resources.security.DeviceContextResolver;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Service
@Transactional(readOnly = true)
public class ExecutionQueueQueryService {

    public static final String DEVICE_TOKEN_HEADER = "X-Device-Token";

    private final DeviceTokenService deviceTokenService;
    private final DeviceContextResolver deviceContextResolver;
    private final ExecutionAuthorizationService authorizationService;
    private final OperationScheduleRepository operationScheduleRepository;
    private final Clock clock;

    public ExecutionQueueQueryService(
            DeviceTokenService deviceTokenService,
            DeviceContextResolver deviceContextResolver,
            ExecutionAuthorizationService authorizationService,
            OperationScheduleRepository operationScheduleRepository,
            Clock clock) {
        this.deviceTokenService = deviceTokenService;
        this.deviceContextResolver = deviceContextResolver;
        this.authorizationService = authorizationService;
        this.operationScheduleRepository = operationScheduleRepository;
        this.clock = clock;
    }

    public List<ExecutionQueueItemResponse> getExecutionQueue(String rawDeviceToken, Authentication auth) {
        if (rawDeviceToken == null || rawDeviceToken.isBlank()) {
            throw new BadCredentialsException("Device token header " + DEVICE_TOKEN_HEADER + " is required");
        }

        Device device = deviceTokenService.resolveDevice(rawDeviceToken)
                .orElseThrow(() -> new BadCredentialsException("Device token is invalid or revoked"));

        Optional<DeviceAssignment> assignmentOpt = deviceContextResolver.findActiveDeviceAssignment(device.getId());
        if (assignmentOpt.isEmpty()) {
            throw new DeviceNotConfiguredException("Device " + device.getCode() + " is not assigned to any workstation");
        }

        Workstation workstation = assignmentOpt.get().getWorkstation();
        if (!authorizationService.isAreaInScope(auth, workstation.getArea().getId())) {
            throw new AccessDeniedException("Access denied: workstation area is out of user scope");
        }

        LocalDate maxDate = LocalDate.now(clock);
        List<OperationSchedule> schedules = operationScheduleRepository.findExecutableQueueWithDetails(
                workstation.getId(), maxDate
        );

        return schedules.stream()
                .map(ExecutionQueueItemResponse::from)
                .toList();
    }
}
