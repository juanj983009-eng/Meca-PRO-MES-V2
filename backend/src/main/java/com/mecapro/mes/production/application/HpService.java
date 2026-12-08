package com.mecapro.mes.production.application;

import com.mecapro.mes.identity.domain.User;
import com.mecapro.mes.identity.infrastructure.UserRepository;
import com.mecapro.mes.production.domain.Hp;
import com.mecapro.mes.production.domain.HpPriority;
import com.mecapro.mes.production.domain.HpStatus;
import com.mecapro.mes.production.domain.Operation;
import com.mecapro.mes.production.domain.OperationStatus;
import com.mecapro.mes.production.domain.WorkOrder;
import com.mecapro.mes.production.domain.WorkOrderStatus;
import com.mecapro.mes.production.domain.exception.InvalidSequenceException;
import com.mecapro.mes.production.domain.exception.InvalidStateTransitionException;
import com.mecapro.mes.production.domain.exception.OrderFrozenException;
import com.mecapro.mes.production.domain.exception.QuantityExceededException;
import com.mecapro.mes.production.domain.exception.UnitOfMeasureMismatchException;
import com.mecapro.mes.production.infrastructure.HpRepository;
import com.mecapro.mes.production.infrastructure.OperationRepository;
import com.mecapro.mes.production.infrastructure.WorkOrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.UUID;

@Service
@Transactional
public class HpService {

    private final WorkOrderRepository workOrderRepository;
    private final HpRepository hpRepository;
    private final OperationRepository operationRepository;
    private final UserRepository userRepository;

    public HpService(
            WorkOrderRepository workOrderRepository,
            HpRepository hpRepository,
            OperationRepository operationRepository,
            UserRepository userRepository) {
        this.workOrderRepository = workOrderRepository;
        this.hpRepository = hpRepository;
        this.operationRepository = operationRepository;
        this.userRepository = userRepository;
    }

    public Hp createHp(
            UUID workOrderId,
            String code,
            Integer sequenceInOrder,
            BigDecimal plannedQty,
            String unitOfMeasure,
            HpPriority priority,
            String description,
            UUID createdByUserId) {

        WorkOrder workOrder = workOrderRepository.findByIdForUpdate(workOrderId)
                .orElseThrow(() -> new NoSuchElementException("Work order not found: " + workOrderId));

        if (workOrder.getStatus() != WorkOrderStatus.DRAFT) {
            throw new OrderFrozenException("Cannot create HP: Work order is " + workOrder.getStatus() + " and structure is frozen");
        }

        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("HP code must not be blank");
        }
        if (sequenceInOrder == null || sequenceInOrder <= 0) {
            throw new InvalidSequenceException("Sequence in order must be greater than zero");
        }
        if (plannedQty == null || plannedQty.compareTo(BigDecimal.ZERO) <= 0) {
            throw new QuantityExceededException("Planned quantity must be strictly greater than zero");
        }
        if (unitOfMeasure == null || !unitOfMeasure.trim().equalsIgnoreCase(workOrder.getUnitOfMeasure().trim())) {
            throw new UnitOfMeasureMismatchException("HP unit of measure [" + unitOfMeasure + "] does not match WorkOrder unit of measure [" + workOrder.getUnitOfMeasure() + "]");
        }

        if (hpRepository.existsByWorkOrderIdAndCode(workOrderId, code.trim())) {
            throw new InvalidSequenceException("HP code [" + code + "] already exists in work order");
        }
        if (hpRepository.existsByWorkOrderIdAndSequenceInOrder(workOrderId, sequenceInOrder)) {
            throw new InvalidSequenceException("HP sequence [" + sequenceInOrder + "] already exists in work order");
        }

        BigDecimal currentSum = hpRepository.sumActivePlannedQtyByWorkOrderId(workOrderId);
        BigDecimal newTotal = currentSum.add(plannedQty);
        if (newTotal.compareTo(workOrder.getRequestedQty()) > 0) {
            throw new QuantityExceededException("Total active planned quantity (" + newTotal + ") exceeds requested quantity (" + workOrder.getRequestedQty() + ")");
        }

        User user = userRepository.findById(createdByUserId)
                .orElseThrow(() -> new NoSuchElementException("User not found: " + createdByUserId));

        HpPriority actualPriority = priority != null ? priority : HpPriority.NORMAL;
        Instant now = Instant.now();

        Hp hp = new Hp(
                UUID.randomUUID(),
                workOrder,
                code.trim(),
                sequenceInOrder,
                plannedQty,
                workOrder.getUnitOfMeasure(),
                actualPriority,
                HpStatus.PLANNED,
                description,
                user,
                now,
                now
        );

        return hpRepository.save(hp);
    }

    public Hp updateHp(UUID hpId, BigDecimal newPlannedQty, String description) {
        Hp hp = hpRepository.findById(hpId)
                .orElseThrow(() -> new NoSuchElementException("HP not found: " + hpId));

        WorkOrder workOrder = workOrderRepository.findByIdForUpdate(hp.getWorkOrder().getId())
                .orElseThrow(() -> new NoSuchElementException("Work order not found"));

        if (workOrder.getStatus() != WorkOrderStatus.DRAFT) {
            throw new OrderFrozenException("Cannot update HP: Work order is " + workOrder.getStatus() + " and structure is frozen");
        }

        if (hp.getStatus() == HpStatus.CANCELLED) {
            throw new InvalidStateTransitionException("Cannot update a cancelled HP");
        }

        if (newPlannedQty != null) {
            if (newPlannedQty.compareTo(BigDecimal.ZERO) <= 0) {
                throw new QuantityExceededException("Planned quantity must be strictly greater than zero");
            }
            BigDecimal currentOtherSum = hpRepository.sumActivePlannedQtyByWorkOrderIdExcludingHp(workOrder.getId(), hpId);
            BigDecimal newTotal = currentOtherSum.add(newPlannedQty);
            if (newTotal.compareTo(workOrder.getRequestedQty()) > 0) {
                throw new QuantityExceededException("Total active planned quantity (" + newTotal + ") exceeds requested quantity (" + workOrder.getRequestedQty() + ")");
            }
            hp.setPlannedQty(newPlannedQty);
        }

        if (description != null) {
            hp.setDescription(description.trim());
        }
        hp.setUpdatedAt(Instant.now());
        return hpRepository.save(hp);
    }

    public Hp updateHpPriority(UUID hpId, HpPriority newPriority, String reason, UUID userId) {
        if (newPriority == null) {
            throw new IllegalArgumentException("New priority must not be null");
        }
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("Priority change reason must not be blank");
        }
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new NoSuchElementException("User not found: " + userId));

        Hp hp = hpRepository.findById(hpId)
                .orElseThrow(() -> new NoSuchElementException("HP not found: " + hpId));

        workOrderRepository.findByIdForUpdate(hp.getWorkOrder().getId())
                .orElseThrow(() -> new NoSuchElementException("Work order not found"));

        if (hp.getStatus() == HpStatus.CANCELLED) {
            throw new InvalidStateTransitionException("Cannot change priority of a cancelled HP");
        }
        if (hp.getStatus() == HpStatus.PRODUCTION_COMPLETED) {
            throw new InvalidStateTransitionException("Cannot change priority of a completed HP");
        }

        Instant now = Instant.now();
        hp.setPriority(newPriority);
        hp.setPriorityReason(reason.trim());
        hp.setPriorityChangedAt(now);
        hp.setPriorityChangedBy(user);
        hp.setUpdatedAt(now);

        return hpRepository.save(hp);
    }

    public Hp cancelHp(UUID hpId, String reason, UUID userId) {
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("Cancellation reason must not be blank");
        }
        userRepository.findById(userId)
                .orElseThrow(() -> new NoSuchElementException("User not found: " + userId));

        Hp hp = hpRepository.findById(hpId)
                .orElseThrow(() -> new NoSuchElementException("HP not found: " + hpId));

        WorkOrder workOrder = workOrderRepository.findByIdForUpdate(hp.getWorkOrder().getId())
                .orElseThrow(() -> new NoSuchElementException("Work order not found"));

        if (workOrder.getStatus() != WorkOrderStatus.DRAFT) {
            throw new OrderFrozenException("Cannot cancel individual HP when work order is " + workOrder.getStatus());
        }

        if (hp.getStatus() == HpStatus.CANCELLED) {
            throw new InvalidStateTransitionException("HP is already cancelled");
        }

        Instant now = Instant.now();
        hp.setStatus(HpStatus.CANCELLED);
        hp.setCancellationReason(reason.trim());
        hp.setCancelledAt(now);
        hp.setUpdatedAt(now);
        hpRepository.save(hp);

        List<Operation> activeOps = operationRepository.findActiveByHpIdOrderBySequenceNoAsc(hpId);
        for (Operation op : activeOps) {
            op.setStatus(OperationStatus.CANCELLED);
            op.setCancellationReason(reason.trim());
            op.setCancelledAt(now);
            op.setUpdatedAt(now);
            operationRepository.save(op);
        }

        return hp;
    }

    @Transactional(readOnly = true)
    public Optional<Hp> findById(UUID hpId) {
        return hpRepository.findById(hpId);
    }

    @Transactional(readOnly = true)
    public Hp getById(UUID hpId) {
        return hpRepository.findById(hpId)
                .orElseThrow(() -> new NoSuchElementException("HP not found: " + hpId));
    }

    @Transactional(readOnly = true)
    public List<Hp> findByWorkOrderId(UUID workOrderId) {
        return hpRepository.findByWorkOrderIdOrderBySequenceInOrderAsc(workOrderId);
    }

    @Transactional(readOnly = true)
    public List<Hp> findActiveByWorkOrderId(UUID workOrderId) {
        return hpRepository.findActiveByWorkOrderIdOrderBySequenceInOrderAsc(workOrderId);
    }
}
