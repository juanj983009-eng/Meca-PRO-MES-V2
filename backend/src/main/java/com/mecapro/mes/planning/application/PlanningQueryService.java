package com.mecapro.mes.planning.application;

import com.mecapro.mes.organization.domain.Plant;
import com.mecapro.mes.organization.domain.Shift;
import com.mecapro.mes.organization.infrastructure.PlantRepository;
import com.mecapro.mes.organization.infrastructure.ShiftRepository;
import com.mecapro.mes.planning.api.dto.CapabilitySummaryDto;
import com.mecapro.mes.planning.api.dto.FloorQueueItemDto;
import com.mecapro.mes.planning.api.dto.OperationScheduleHistoryDto;
import com.mecapro.mes.planning.api.dto.PlanningQueueItemDto;
import com.mecapro.mes.planning.api.dto.ReadyOperationDto;
import com.mecapro.mes.planning.api.dto.ShiftDto;
import com.mecapro.mes.planning.domain.OperationSchedule;
import com.mecapro.mes.planning.infrastructure.OperationScheduleRepository;
import com.mecapro.mes.production.domain.Operation;
import com.mecapro.mes.production.infrastructure.OperationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class PlanningQueryService {

    private final OperationRepository operationRepository;
    private final OperationScheduleRepository operationScheduleRepository;
    private final PlantRepository plantRepository;
    private final ShiftRepository shiftRepository;

    public PlanningQueryService(
            OperationRepository operationRepository,
            OperationScheduleRepository operationScheduleRepository,
            PlantRepository plantRepository,
            ShiftRepository shiftRepository) {
        this.operationRepository = operationRepository;
        this.operationScheduleRepository = operationScheduleRepository;
        this.plantRepository = plantRepository;
        this.shiftRepository = shiftRepository;
    }

    public List<ReadyOperationDto> getReadyOperations(UUID plantId) {
        Objects.requireNonNull(plantId, "plantId must not be null");
        List<Operation> operations = operationRepository.findReadyByPlantId(plantId);
        return operations.stream().map(op -> {
            List<CapabilitySummaryDto> caps = op.getRequiredCapabilities() != null
                    ? op.getRequiredCapabilities().stream()
                        .map(c -> new CapabilitySummaryDto(c.getId(), c.getCode(), c.getName()))
                        .sorted(Comparator.comparing(CapabilitySummaryDto::code))
                        .toList()
                    : List.of();

            return new ReadyOperationDto(
                    op.getId(),
                    op.getCode(),
                    op.getOperationType(),
                    op.getDescription(),
                    op.getEstimatedDurationMinutes(),
                    caps,
                    op.getHp().getId(),
                    op.getHp().getCode(),
                    op.getHp().getPriority(),
                    op.getHp().getWorkOrder().getId(),
                    op.getHp().getWorkOrder().getCode(),
                    op.getHp().getWorkOrder().getRequiredDate()
            );
        }).toList();
    }

    public List<OperationScheduleHistoryDto> getOperationScheduleHistory(UUID operationId) {
        Objects.requireNonNull(operationId, "operationId must not be null");
        List<OperationSchedule> history = operationScheduleRepository.findHistoryWithDetailsByOperationId(operationId);
        return history.stream().map(s -> new OperationScheduleHistoryDto(
                s.getId(),
                s.getStatus(),
                s.getWorkstation().getId(),
                s.getWorkstation().getCode(),
                s.getWorkstation().getName(),
                s.getShift().getId(),
                s.getShift().getCode(),
                s.getShift().getName(),
                s.getScheduledDate(),
                s.getQueuePosition(),
                s.getPreviousSchedule() != null ? s.getPreviousSchedule().getId() : null,
                s.getScheduledAt(),
                s.getScheduledBy().getId(),
                s.getScheduledBy().getUsername(),
                s.getRescheduledAt(),
                s.getRescheduledBy() != null ? s.getRescheduledBy().getId() : null,
                s.getRescheduledBy() != null ? s.getRescheduledBy().getUsername() : null,
                s.getRescheduleReason(),
                s.getCancelledAt(),
                s.getCancelledBy() != null ? s.getCancelledBy().getId() : null,
                s.getCancelledBy() != null ? s.getCancelledBy().getUsername() : null,
                s.getCancellationReason()
        )).toList();
    }

    public List<PlanningQueueItemDto> getAdministrativeQueue(UUID workstationId, LocalDate date, UUID shiftId) {
        Objects.requireNonNull(workstationId, "workstationId must not be null");
        Objects.requireNonNull(date, "date must not be null");
        Objects.requireNonNull(shiftId, "shiftId must not be null");

        List<OperationSchedule> queue = operationScheduleRepository.findActiveQueueWithDetails(workstationId, date, shiftId);
        return queue.stream().map(s -> new PlanningQueueItemDto(
                s.getId(),
                s.getQueuePosition(),
                s.getOperation().getId(),
                s.getOperation().getCode(),
                s.getOperation().getOperationType(),
                s.getOperation().getEstimatedDurationMinutes(),
                s.getOperation().getHp().getId(),
                s.getOperation().getHp().getCode(),
                s.getOperation().getHp().getPriority(),
                s.getOperation().getHp().getWorkOrder().getId(),
                s.getOperation().getHp().getWorkOrder().getCode(),
                s.getWorkstation().getId(),
                s.getWorkstation().getCode(),
                s.getWorkstation().getName(),
                s.getShift().getId(),
                s.getShift().getCode(),
                s.getShift().getName(),
                s.getScheduledDate()
        )).toList();
    }

    public List<FloorQueueItemDto> getFloorQueue(UUID workstationId, LocalDate date, UUID shiftId) {
        Objects.requireNonNull(workstationId, "workstationId must not be null");
        Objects.requireNonNull(date, "date must not be null");
        Objects.requireNonNull(shiftId, "shiftId must not be null");

        List<OperationSchedule> queue = operationScheduleRepository.findActiveQueueWithDetails(workstationId, date, shiftId);
        return queue.stream().map(s -> new FloorQueueItemDto(
                s.getQueuePosition(),
                s.getOperation().getCode(),
                s.getOperation().getHp().getCode(),
                s.getOperation().getHp().getPriority(),
                s.getOperation().getHp().getWorkOrder().getCode(),
                s.getOperation().getEstimatedDurationMinutes(),
                s.getScheduledDate()
        )).toList();
    }

    public List<ShiftDto> getActiveShiftsByPlant(UUID plantId) {
        Objects.requireNonNull(plantId, "plantId must not be null");
        Plant plant = plantRepository.findById(plantId)
                .orElseThrow(() -> new NoSuchElementException("Plant not found: " + plantId));
        UUID companyId = plant.getCompany().getId();
        return shiftRepository.findByCompanyIdAndActiveTrueOrderByNameAsc(companyId).stream()
                .map(ShiftDto::from)
                .toList();
    }
}
