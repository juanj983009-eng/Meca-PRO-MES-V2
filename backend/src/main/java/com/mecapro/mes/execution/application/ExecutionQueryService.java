package com.mecapro.mes.execution.application;

import com.mecapro.mes.execution.api.dto.OperationExecutionResponse;
import com.mecapro.mes.execution.domain.OperationExecution;
import com.mecapro.mes.execution.domain.exception.DeviceNotConfiguredException;
import com.mecapro.mes.execution.infrastructure.OperationExecutionRepository;
import com.mecapro.mes.resources.application.DeviceTokenService;
import com.mecapro.mes.resources.domain.Device;
import com.mecapro.mes.resources.domain.DeviceAssignment;
import com.mecapro.mes.resources.security.DeviceContextResolver;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class ExecutionQueryService {

    public static final String DEVICE_TOKEN_HEADER = "X-Device-Token";

    private final DeviceTokenService deviceTokenService;
    private final DeviceContextResolver deviceContextResolver;
    private final OperationExecutionRepository operationExecutionRepository;
    private final ExecutionAuthorizationService authorizationService;

    public ExecutionQueryService(
            DeviceTokenService deviceTokenService,
            DeviceContextResolver deviceContextResolver,
            OperationExecutionRepository operationExecutionRepository,
            ExecutionAuthorizationService authorizationService) {
        this.deviceTokenService = deviceTokenService;
        this.deviceContextResolver = deviceContextResolver;
        this.operationExecutionRepository = operationExecutionRepository;
        this.authorizationService = authorizationService;
    }

    public Optional<OperationExecutionResponse> getActiveExecution(String rawDeviceToken, Authentication auth) {
        if (rawDeviceToken == null || rawDeviceToken.isBlank()) {
            throw new BadCredentialsException("Device token header " + DEVICE_TOKEN_HEADER + " is required");
        }
        Device device = deviceTokenService.resolveDevice(rawDeviceToken)
                .orElseThrow(() -> new BadCredentialsException("Device token is invalid or revoked"));

        Optional<DeviceAssignment> assignmentOpt = deviceContextResolver.findActiveDeviceAssignment(device.getId());
        if (assignmentOpt.isEmpty()) {
            throw new DeviceNotConfiguredException("Device " + device.getCode() + " is not assigned to any workstation");
        }

        Optional<OperationExecution> optExecution = operationExecutionRepository.findActiveByDeviceId(device.getId());
        if (optExecution.isEmpty()) {
            return Optional.empty();
        }

        OperationExecution execution = optExecution.get();
        UUID areaId = execution.getWorkstation().getArea().getId();
        if (!authorizationService.isAreaInScope(auth, areaId)) {
            throw new AccessDeniedException("Access denied: workstation area is out of user scope");
        }

        // If not the owner, return empty (204 No Content) to avoid revealing other operator's execution
        if (!authorizationService.isExecutionOwner(auth, execution)) {
            return Optional.empty();
        }

        return Optional.of(OperationExecutionResponse.from(execution));
    }

    public OperationExecutionResponse getExecutionById(UUID executionId, Authentication auth) {
        OperationExecution execution = authorizationService.authorizeExecutionRead(auth, executionId);
        return OperationExecutionResponse.from(execution);
    }
}
