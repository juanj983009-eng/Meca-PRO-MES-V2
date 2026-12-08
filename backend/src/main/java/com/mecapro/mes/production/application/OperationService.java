package com.mecapro.mes.production.application;

import com.mecapro.mes.identity.domain.User;
import com.mecapro.mes.identity.infrastructure.UserRepository;
import com.mecapro.mes.production.domain.Hp;
import com.mecapro.mes.production.domain.HpStatus;
import com.mecapro.mes.production.domain.Operation;
import com.mecapro.mes.production.domain.OperationStatus;
import com.mecapro.mes.production.domain.WorkOrder;
import com.mecapro.mes.production.domain.WorkOrderStatus;
import com.mecapro.mes.production.domain.exception.InvalidSequenceException;
import com.mecapro.mes.production.domain.exception.InvalidStateTransitionException;
import com.mecapro.mes.production.domain.exception.OrderFrozenException;
import com.mecapro.mes.production.infrastructure.HpRepository;
import com.mecapro.mes.production.infrastructure.OperationRepository;
import com.mecapro.mes.production.infrastructure.WorkOrderRepository;
import com.mecapro.mes.resources.domain.Capability;
import com.mecapro.mes.resources.infrastructure.CapabilityRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Service
@Transactional
public class OperationService {

    private final WorkOrderRepository workOrderRepository;
    private final HpRepository hpRepository;
    private final OperationRepository operationRepository;
    private final CapabilityRepository capabilityRepository;
    private final UserRepository userRepository;

    public OperationService(
            WorkOrderRepository workOrderRepository,
            HpRepository hpRepository,
            OperationRepository operationRepository,
            CapabilityRepository capabilityRepository,
            UserRepository userRepository) {
        this.workOrderRepository = workOrderRepository;
        this.hpRepository = hpRepository;
        this.operationRepository = operationRepository;
        this.capabilityRepository = capabilityRepository;
        this.userRepository = userRepository;
    }

    public Operation addOperation(
            UUID hpId,
            Integer sequenceNo,
            String code,
            String operationType,
            String description,
            Integer estimatedDurationMinutes,
            Set<UUID> requiredCapabilityIds,
            UUID createdByUserId) {

        Hp hp = hpRepository.findById(hpId)
                .orElseThrow(() -> new NoSuchElementException("HP not found: " + hpId));

        WorkOrder workOrder = workOrderRepository.findByIdForUpdate(hp.getWorkOrder().getId())
                .orElseThrow(() -> new NoSuchElementException("Work order not found"));

        if (workOrder.getStatus() != WorkOrderStatus.DRAFT) {
            throw new OrderFrozenException("Cannot add operation: Work order is " + workOrder.getStatus() + " and structure is frozen");
        }

        if (hp.getStatus() == HpStatus.CANCELLED) {
            throw new InvalidStateTransitionException("Cannot add operation to a cancelled HP");
        }

        if (sequenceNo == null || sequenceNo <= 0) {
            throw new InvalidSequenceException("Sequence number must be greater than zero");
        }
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("Operation code must not be blank");
        }
        if (operationType == null || operationType.isBlank()) {
            throw new IllegalArgumentException("Operation type must not be blank");
        }
        if (description == null || description.isBlank()) {
            throw new IllegalArgumentException("Description must not be blank");
        }
        if (estimatedDurationMinutes != null && estimatedDurationMinutes <= 0) {
            throw new IllegalArgumentException("Estimated duration must be greater than zero");
        }

        if (operationRepository.existsByHpIdAndSequenceNo(hpId, sequenceNo)) {
            throw new InvalidSequenceException("Operation sequence [" + sequenceNo + "] already exists in HP");
        }
        if (operationRepository.existsByHpIdAndCode(hpId, code.trim())) {
            throw new InvalidSequenceException("Operation code [" + code + "] already exists in HP");
        }

        User user = userRepository.findById(createdByUserId)
                .orElseThrow(() -> new NoSuchElementException("User not found: " + createdByUserId));

        Set<Capability> capabilities = new HashSet<>();
        if (requiredCapabilityIds != null && !requiredCapabilityIds.isEmpty()) {
            List<Capability> found = capabilityRepository.findByIdIn(requiredCapabilityIds);
            if (found.size() != requiredCapabilityIds.size()) {
                throw new NoSuchElementException("One or more required capabilities were not found");
            }
            capabilities.addAll(found);
        }

        Instant now = Instant.now();
        Operation op = new Operation(
                UUID.randomUUID(),
                hp,
                sequenceNo,
                code.trim(),
                operationType.trim(),
                description.trim(),
                estimatedDurationMinutes,
                OperationStatus.PENDING,
                user,
                now,
                now
        );
        op.setRequiredCapabilities(capabilities);

        return operationRepository.save(op);
    }

    public Operation updateOperation(
            UUID operationId,
            String description,
            Integer estimatedDurationMinutes,
            Set<UUID> requiredCapabilityIds) {

        Operation op = operationRepository.findById(operationId)
                .orElseThrow(() -> new NoSuchElementException("Operation not found: " + operationId));

        WorkOrder workOrder = workOrderRepository.findByIdForUpdate(op.getHp().getWorkOrder().getId())
                .orElseThrow(() -> new NoSuchElementException("Work order not found"));

        if (workOrder.getStatus() != WorkOrderStatus.DRAFT) {
            throw new OrderFrozenException("Cannot update operation: Work order is " + workOrder.getStatus() + " and structure is frozen");
        }

        if (op.getStatus() == OperationStatus.CANCELLED) {
            throw new InvalidStateTransitionException("Cannot update a cancelled operation");
        }

        if (description != null && !description.isBlank()) {
            op.setDescription(description.trim());
        }
        if (estimatedDurationMinutes != null) {
            if (estimatedDurationMinutes <= 0) {
                throw new IllegalArgumentException("Estimated duration must be greater than zero");
            }
            op.setEstimatedDurationMinutes(estimatedDurationMinutes);
        }
        if (requiredCapabilityIds != null) {
            Set<Capability> capabilities = new HashSet<>();
            if (!requiredCapabilityIds.isEmpty()) {
                List<Capability> found = capabilityRepository.findByIdIn(requiredCapabilityIds);
                if (found.size() != requiredCapabilityIds.size()) {
                    throw new NoSuchElementException("One or more required capabilities were not found");
                }
                capabilities.addAll(found);
            }
            op.setRequiredCapabilities(capabilities);
        }

        op.setUpdatedAt(Instant.now());
        return operationRepository.save(op);
    }

    public Operation cancelOperation(UUID operationId, String reason, UUID userId) {
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("Cancellation reason must not be blank");
        }
        userRepository.findById(userId)
                .orElseThrow(() -> new NoSuchElementException("User not found: " + userId));

        Operation op = operationRepository.findById(operationId)
                .orElseThrow(() -> new NoSuchElementException("Operation not found: " + operationId));

        WorkOrder workOrder = workOrderRepository.findByIdForUpdate(op.getHp().getWorkOrder().getId())
                .orElseThrow(() -> new NoSuchElementException("Work order not found"));

        if (workOrder.getStatus() != WorkOrderStatus.DRAFT) {
            throw new OrderFrozenException("Cannot cancel operation when work order is " + workOrder.getStatus());
        }

        if (op.getStatus() == OperationStatus.CANCELLED) {
            throw new InvalidStateTransitionException("Operation is already cancelled");
        }

        Instant now = Instant.now();
        op.setStatus(OperationStatus.CANCELLED);
        op.setCancellationReason(reason.trim());
        op.setCancelledAt(now);
        op.setUpdatedAt(now);

        return operationRepository.save(op);
    }

    @Transactional(readOnly = true)
    public Optional<Operation> findById(UUID operationId) {
        return operationRepository.findById(operationId);
    }

    @Transactional(readOnly = true)
    public Operation getById(UUID operationId) {
        return operationRepository.findById(operationId)
                .orElseThrow(() -> new NoSuchElementException("Operation not found: " + operationId));
    }

    @Transactional(readOnly = true)
    public List<Operation> findByHpId(UUID hpId) {
        return operationRepository.findByHpIdOrderBySequenceNoAsc(hpId);
    }

    @Transactional(readOnly = true)
    public List<Operation> findActiveByHpId(UUID hpId) {
        return operationRepository.findActiveByHpIdOrderBySequenceNoAsc(hpId);
    }
}
