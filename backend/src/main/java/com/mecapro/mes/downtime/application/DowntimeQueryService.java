package com.mecapro.mes.downtime.application;

import com.mecapro.mes.downtime.api.dto.DowntimeEventResponse;
import com.mecapro.mes.downtime.api.dto.DowntimeReasonResponse;
import com.mecapro.mes.downtime.infrastructure.DowntimeEventRepository;
import com.mecapro.mes.downtime.infrastructure.DowntimeReasonRepository;
import com.mecapro.mes.execution.application.ExecutionAuthorizationService;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class DowntimeQueryService {

    private final DowntimeReasonRepository downtimeReasonRepository;
    private final DowntimeEventRepository downtimeEventRepository;
    private final ExecutionAuthorizationService executionAuthorizationService;

    public DowntimeQueryService(
            DowntimeReasonRepository downtimeReasonRepository,
            DowntimeEventRepository downtimeEventRepository,
            ExecutionAuthorizationService executionAuthorizationService
    ) {
        this.downtimeReasonRepository = Objects.requireNonNull(downtimeReasonRepository, "downtimeReasonRepository must not be null");
        this.downtimeEventRepository = Objects.requireNonNull(downtimeEventRepository, "downtimeEventRepository must not be null");
        this.executionAuthorizationService = Objects.requireNonNull(executionAuthorizationService, "executionAuthorizationService must not be null");
    }

    public List<DowntimeReasonResponse> listActiveReasons() {
        return downtimeReasonRepository.findAllByActiveTrueOrderByNameAsc()
                .stream()
                .map(DowntimeReasonResponse::from)
                .toList();
    }

    public List<DowntimeEventResponse> getDowntimeHistory(UUID executionId, Authentication auth) {
        Objects.requireNonNull(executionId, "executionId must not be null");
        executionAuthorizationService.authorizeExecutionRead(auth, executionId);

        return downtimeEventRepository.findByOperationExecutionIdOrderByStartedAtAsc(executionId)
                .stream()
                .map(DowntimeEventResponse::from)
                .toList();
    }

    public Optional<DowntimeEventResponse> getActiveDowntime(UUID executionId, Authentication auth) {
        Objects.requireNonNull(executionId, "executionId must not be null");
        executionAuthorizationService.authorizeExecutionRead(auth, executionId);

        return downtimeEventRepository.findActiveByExecutionId(executionId)
                .map(DowntimeEventResponse::from);
    }
}
