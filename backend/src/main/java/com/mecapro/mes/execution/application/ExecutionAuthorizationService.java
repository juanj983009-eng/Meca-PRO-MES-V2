package com.mecapro.mes.execution.application;

import com.mecapro.mes.execution.domain.OperationExecution;
import com.mecapro.mes.execution.infrastructure.OperationExecutionRepository;
import com.mecapro.mes.identity.application.AppUserDetails;
import com.mecapro.mes.identity.application.PolicyService;
import com.mecapro.mes.identity.domain.User;
import com.mecapro.mes.identity.domain.Worker;
import com.mecapro.mes.identity.infrastructure.UserRepository;
import com.mecapro.mes.planning.domain.OperationSchedule;
import com.mecapro.mes.planning.infrastructure.OperationScheduleRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class ExecutionAuthorizationService {

    private final PolicyService policyService;
    private final OperationScheduleRepository operationScheduleRepository;
    private final OperationExecutionRepository operationExecutionRepository;
    private final UserRepository userRepository;

    public ExecutionAuthorizationService(
            PolicyService policyService,
            OperationScheduleRepository operationScheduleRepository,
            OperationExecutionRepository operationExecutionRepository,
            UserRepository userRepository) {
        this.policyService = policyService;
        this.operationScheduleRepository = operationScheduleRepository;
        this.operationExecutionRepository = operationExecutionRepository;
        this.userRepository = userRepository;
    }

    public UUID getAuthenticatedUserId(Authentication auth) {
        if (auth != null && auth.getPrincipal() instanceof AppUserDetails userDetails) {
            return userDetails.getId();
        }
        throw new AccessDeniedException("User is not authenticated");
    }

    public OperationSchedule authorizeExecutionStart(Authentication auth, UUID scheduleId) {
        Objects.requireNonNull(scheduleId, "scheduleId must not be null");
        OperationSchedule schedule = operationScheduleRepository.findById(scheduleId)
                .orElseThrow(() -> new NoSuchElementException("OperationSchedule not found: " + scheduleId));

        UUID areaId = schedule.getWorkstation().getArea().getId();
        if (!policyService.isAreaInScope(auth, areaId)) {
            throw new AccessDeniedException("Access denied: workstation area is out of user scope");
        }
        return schedule;
    }

    public OperationExecution authorizeExecutionComplete(Authentication auth, UUID executionId) {
        Objects.requireNonNull(executionId, "executionId must not be null");
        OperationExecution execution = operationExecutionRepository.findById(executionId)
                .orElseThrow(() -> new NoSuchElementException("OperationExecution not found: " + executionId));

        UUID areaId = execution.getWorkstation().getArea().getId();
        if (!policyService.isAreaInScope(auth, areaId)) {
            throw new AccessDeniedException("Access denied: workstation area is out of user scope");
        }

        UUID userId = getAuthenticatedUserId(auth);
        if (!execution.getUser().getId().equals(userId)) {
            throw new AccessDeniedException(
                    "Only the user who started the execution (" + execution.getUser().getUsername() + ") can complete it"
            );
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new AccessDeniedException("User not found: " + userId));
        Worker worker = user.getWorker();
        if (worker == null || !execution.getWorker().getId().equals(worker.getId())) {
            throw new AccessDeniedException("Only the worker who started the execution can complete it");
        }

        return execution;
    }

    public OperationExecution authorizeExecutionRead(Authentication auth, UUID executionId) {
        Objects.requireNonNull(executionId, "executionId must not be null");
        OperationExecution execution = operationExecutionRepository.findById(executionId)
                .orElseThrow(() -> new NoSuchElementException("OperationExecution not found: " + executionId));

        UUID areaId = execution.getWorkstation().getArea().getId();
        if (!policyService.isAreaInScope(auth, areaId)) {
            throw new AccessDeniedException("Access denied: workstation area is out of user scope");
        }
        return execution;
    }

    public boolean isAreaInScope(Authentication auth, UUID areaId) {
        return policyService.isAreaInScope(auth, areaId);
    }

    public boolean isExecutionOwner(Authentication auth, OperationExecution execution) {
        if (auth == null || !(auth.getPrincipal() instanceof AppUserDetails userDetails)) {
            return false;
        }
        UUID userId = userDetails.getId();
        if (!execution.getUser().getId().equals(userId)) {
            return false;
        }
        User user = userRepository.findById(userId).orElse(null);
        if (user == null || user.getWorker() == null) {
            return false;
        }
        return execution.getWorker().getId().equals(user.getWorker().getId());
    }

    public void authorizeActiveExecution(Authentication auth, OperationExecution activeExecution) {
        Objects.requireNonNull(activeExecution, "activeExecution must not be null");
        UUID areaId = activeExecution.getWorkstation().getArea().getId();
        if (!policyService.isAreaInScope(auth, areaId)) {
            throw new AccessDeniedException("Access denied: workstation area is out of user scope");
        }

        UUID userId = getAuthenticatedUserId(auth);
        if (!activeExecution.getUser().getId().equals(userId)) {
            throw new AccessDeniedException(
                    "Only the user who started the execution (" + activeExecution.getUser().getUsername() + ") can view active execution"
            );
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new AccessDeniedException("User not found: " + userId));
        Worker worker = user.getWorker();
        if (worker == null || !activeExecution.getWorker().getId().equals(worker.getId())) {
            throw new AccessDeniedException("Only the worker who started the execution can view active execution");
        }
    }
}
