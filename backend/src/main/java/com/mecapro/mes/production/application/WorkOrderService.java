package com.mecapro.mes.production.application;

import com.mecapro.mes.identity.domain.User;
import com.mecapro.mes.identity.infrastructure.UserRepository;
import com.mecapro.mes.organization.domain.Company;
import com.mecapro.mes.organization.domain.Plant;
import com.mecapro.mes.organization.infrastructure.CompanyRepository;
import com.mecapro.mes.organization.infrastructure.PlantRepository;
import com.mecapro.mes.production.domain.Customer;
import com.mecapro.mes.production.domain.Hp;
import com.mecapro.mes.production.domain.HpStatus;
import com.mecapro.mes.production.domain.Operation;
import com.mecapro.mes.production.domain.OperationStatus;
import com.mecapro.mes.production.domain.WorkOrder;
import com.mecapro.mes.production.domain.WorkOrderOrigin;
import com.mecapro.mes.production.domain.WorkOrderStatus;
import com.mecapro.mes.production.domain.exception.InvalidSequenceException;
import com.mecapro.mes.production.domain.exception.InvalidStateTransitionException;
import com.mecapro.mes.production.domain.exception.OrderFrozenException;
import com.mecapro.mes.production.domain.exception.OrganizationalConsistencyException;
import com.mecapro.mes.production.domain.exception.QuantityExceededException;
import com.mecapro.mes.production.infrastructure.CustomerRepository;
import com.mecapro.mes.production.infrastructure.HpRepository;
import com.mecapro.mes.production.infrastructure.OperationRepository;
import com.mecapro.mes.production.infrastructure.WorkOrderRepository;
import com.mecapro.mes.warehouse.domain.Item;
import com.mecapro.mes.warehouse.domain.ItemType;
import com.mecapro.mes.warehouse.infrastructure.ItemRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Service
@Transactional
public class WorkOrderService {

    private final WorkOrderRepository workOrderRepository;
    private final HpRepository hpRepository;
    private final OperationRepository operationRepository;
    private final CompanyRepository companyRepository;
    private final PlantRepository plantRepository;
    private final CustomerRepository customerRepository;
    private final UserRepository userRepository;
    private final ItemRepository itemRepository;

    public WorkOrderService(
            WorkOrderRepository workOrderRepository,
            HpRepository hpRepository,
            OperationRepository operationRepository,
            CompanyRepository companyRepository,
            PlantRepository plantRepository,
            CustomerRepository customerRepository,
            UserRepository userRepository,
            ItemRepository itemRepository) {
        this.workOrderRepository = workOrderRepository;
        this.hpRepository = hpRepository;
        this.operationRepository = operationRepository;
        this.companyRepository = companyRepository;
        this.plantRepository = plantRepository;
        this.customerRepository = customerRepository;
        this.userRepository = userRepository;
        this.itemRepository = itemRepository;
    }

    public WorkOrder createWorkOrder(
            UUID companyId,
            UUID plantId,
            UUID customerId,
            String code,
            UUID itemId,
            WorkOrderOrigin origin,
            String customerReference,
            String description,
            BigDecimal requestedQty,
            String unitOfMeasure,
            Instant receivedAt,
            LocalDate requiredDate,
            UUID createdByUserId) {

        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new NoSuchElementException("Company not found: " + companyId));

        Plant plant = plantRepository.findById(plantId)
                .orElseThrow(() -> new NoSuchElementException("Plant not found: " + plantId));

        if (!plant.getCompany().getId().equals(company.getId())) {
            throw new OrganizationalConsistencyException("Plant company does not match work order company");
        }

        Customer customer = null;
        if (customerId != null) {
            customer = customerRepository.findById(customerId)
                    .orElseThrow(() -> new NoSuchElementException("Customer not found: " + customerId));
            if (!customer.getCompany().getId().equals(company.getId())) {
                throw new OrganizationalConsistencyException("Customer company does not match work order company");
            }
        }

        User user = userRepository.findById(createdByUserId)
                .orElseThrow(() -> new NoSuchElementException("User not found: " + createdByUserId));

        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("Work order code must not be blank");
        }
        Objects.requireNonNull(itemId, "itemId must not be null");

        Item item = itemRepository.findById(itemId)
                .orElseThrow(() -> new NoSuchElementException("Item not found: " + itemId));
        if (!item.isActive()) {
            throw new IllegalStateException("Item is not active: " + itemId);
        }
        if (!item.getCompanyId().equals(company.getId())) {
            throw new OrganizationalConsistencyException("Item company does not match work order company");
        }
        if (item.getItemType() != ItemType.FINISHED_GOOD && item.getItemType() != ItemType.WIP) {
            throw new IllegalArgumentException("Manufactured item must be of type FINISHED_GOOD or WIP, found: " + item.getItemType());
        }

        if (origin == null) {
            throw new IllegalArgumentException("Origin must not be null");
        }
        if (description == null || description.isBlank()) {
            throw new IllegalArgumentException("Description must not be blank");
        }
        if (requestedQty == null || requestedQty.compareTo(BigDecimal.ZERO) <= 0) {
            throw new QuantityExceededException("Requested quantity must be strictly greater than zero");
        }
        if (unitOfMeasure == null || unitOfMeasure.isBlank()) {
            throw new IllegalArgumentException("Unit of measure must not be blank");
        }

        if (workOrderRepository.existsByCompanyIdAndCode(companyId, code.trim())) {
            throw new InvalidSequenceException("Work order code already exists in company: " + code);
        }

        Instant now = Instant.now();
        WorkOrder workOrder = new WorkOrder(
                UUID.randomUUID(),
                company,
                plant,
                customer,
                code.trim(),
                itemId,
                origin,
                customerReference,
                description.trim(),
                requestedQty,
                unitOfMeasure.trim(),
                receivedAt != null ? receivedAt : now,
                requiredDate,
                WorkOrderStatus.DRAFT,
                user,
                now,
                now
        );

        return workOrderRepository.save(workOrder);
    }

    public WorkOrder confirmWorkOrder(UUID workOrderId) {
        WorkOrder workOrder = workOrderRepository.findByIdForUpdate(workOrderId)
                .orElseThrow(() -> new NoSuchElementException("Work order not found: " + workOrderId));

        if (workOrder.getStatus() != WorkOrderStatus.DRAFT) {
            throw new InvalidStateTransitionException("Only DRAFT work orders can be confirmed. Current status: " + workOrder.getStatus());
        }

        List<Hp> activeHps = hpRepository.findActiveByWorkOrderIdOrderBySequenceInOrderAsc(workOrderId);
        if (activeHps.isEmpty()) {
            throw new InvalidStateTransitionException("Cannot confirm work order without active HPs");
        }

        Instant now = Instant.now();
        for (Hp hp : activeHps) {
            List<Operation> activeOps = operationRepository.findActiveByHpIdOrderBySequenceNoAsc(hp.getId());
            if (activeOps.isEmpty()) {
                throw new InvalidStateTransitionException("Cannot confirm work order: HP " + hp.getCode() + " has no active operations");
            }

            // INV-PROD-007: min(sequence_no) transitions to READY
            Operation firstOp = activeOps.get(0);
            firstOp.setStatus(OperationStatus.READY);
            firstOp.setUpdatedAt(now);
            operationRepository.save(firstOp);

            // Subsequent active operations remain PENDING
            for (int i = 1; i < activeOps.size(); i++) {
                Operation otherOp = activeOps.get(i);
                otherOp.setStatus(OperationStatus.PENDING);
                otherOp.setUpdatedAt(now);
                operationRepository.save(otherOp);
            }
        }

        workOrder.setStatus(WorkOrderStatus.CONFIRMED);
        workOrder.setUpdatedAt(now);
        return workOrderRepository.save(workOrder);
    }

    public WorkOrder cancelWorkOrder(UUID workOrderId, String reason, UUID userId) {
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("Cancellation reason must not be blank");
        }
        userRepository.findById(userId)
                .orElseThrow(() -> new NoSuchElementException("User not found: " + userId));

        WorkOrder workOrder = workOrderRepository.findByIdForUpdate(workOrderId)
                .orElseThrow(() -> new NoSuchElementException("Work order not found: " + workOrderId));

        if (workOrder.getStatus() == WorkOrderStatus.CANCELLED) {
            throw new InvalidStateTransitionException("Work order is already cancelled");
        }
        if (workOrder.getStatus() != WorkOrderStatus.DRAFT && workOrder.getStatus() != WorkOrderStatus.CONFIRMED) {
            throw new InvalidStateTransitionException("Cannot cancel work order in status: " + workOrder.getStatus());
        }

        Instant now = Instant.now();
        workOrder.setStatus(WorkOrderStatus.CANCELLED);
        workOrder.setCancellationReason(reason);
        workOrder.setCancelledAt(now);
        workOrder.setUpdatedAt(now);

        List<Hp> activeHps = hpRepository.findActiveByWorkOrderIdOrderBySequenceInOrderAsc(workOrderId);
        for (Hp hp : activeHps) {
            hp.setStatus(HpStatus.CANCELLED);
            hp.setCancellationReason(reason);
            hp.setCancelledAt(now);
            hp.setUpdatedAt(now);
            hpRepository.save(hp);

            List<Operation> activeOps = operationRepository.findActiveByHpIdOrderBySequenceNoAsc(hp.getId());
            for (Operation op : activeOps) {
                op.setStatus(OperationStatus.CANCELLED);
                op.setCancellationReason(reason);
                op.setCancelledAt(now);
                op.setUpdatedAt(now);
                operationRepository.save(op);
            }
        }

        return workOrderRepository.save(workOrder);
    }

    public WorkOrder updateWorkOrder(UUID workOrderId, String customerReference, String description, LocalDate requiredDate) {
        WorkOrder workOrder = workOrderRepository.findByIdForUpdate(workOrderId)
                .orElseThrow(() -> new NoSuchElementException("Work order not found: " + workOrderId));

        if (workOrder.getStatus() != WorkOrderStatus.DRAFT) {
            throw new OrderFrozenException("Cannot modify work order: order is not in DRAFT status (" + workOrder.getStatus() + ")");
        }

        if (description != null && !description.isBlank()) {
            workOrder.setDescription(description.trim());
        }
        workOrder.setCustomerReference(customerReference);
        workOrder.setRequiredDate(requiredDate);
        workOrder.setUpdatedAt(Instant.now());
        return workOrderRepository.save(workOrder);
    }

    @Transactional(readOnly = true)
    public Optional<WorkOrder> findById(UUID workOrderId) {
        return workOrderRepository.findById(workOrderId);
    }

    @Transactional(readOnly = true)
    public WorkOrder getById(UUID workOrderId) {
        return workOrderRepository.findById(workOrderId)
                .orElseThrow(() -> new NoSuchElementException("Work order not found: " + workOrderId));
    }

    @Transactional(readOnly = true)
    public List<WorkOrder> findByPlantId(UUID plantId) {
        return workOrderRepository.findByPlantId(plantId);
    }

    @Transactional(readOnly = true)
    public List<WorkOrder> findByCompanyId(UUID companyId) {
        return workOrderRepository.findByCompanyId(companyId);
    }
}
