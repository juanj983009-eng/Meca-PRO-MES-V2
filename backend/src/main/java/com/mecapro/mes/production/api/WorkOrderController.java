package com.mecapro.mes.production.api;

import com.mecapro.mes.identity.application.PolicyService;
import com.mecapro.mes.organization.domain.Plant;
import com.mecapro.mes.production.api.dto.CancelWorkOrderRequest;
import com.mecapro.mes.production.api.dto.CreateWorkOrderRequest;
import com.mecapro.mes.production.api.dto.UpdateWorkOrderRequest;
import com.mecapro.mes.production.api.dto.WorkOrderResponse;
import com.mecapro.mes.production.application.ProductionAuthorizationService;
import com.mecapro.mes.production.application.WorkOrderService;
import com.mecapro.mes.production.domain.WorkOrder;
import com.mecapro.mes.production.domain.WorkOrderStatus;
import com.mecapro.mes.production.infrastructure.WorkOrderRepository;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Set;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/work-orders")
@org.springframework.transaction.annotation.Transactional(readOnly = true)
public class WorkOrderController {

    private final WorkOrderService workOrderService;
    private final ProductionAuthorizationService authorizationService;
    private final PolicyService policyService;
    private final WorkOrderRepository workOrderRepository;

    public WorkOrderController(
            WorkOrderService workOrderService,
            ProductionAuthorizationService authorizationService,
            PolicyService policyService,
            WorkOrderRepository workOrderRepository) {
        this.workOrderService = workOrderService;
        this.authorizationService = authorizationService;
        this.policyService = policyService;
        this.workOrderRepository = workOrderRepository;
    }

    @GetMapping
    public ResponseEntity<List<WorkOrderResponse>> listWorkOrders(
            @RequestParam(name = "plantId", required = false) UUID plantId,
            @RequestParam(name = "status", required = false) WorkOrderStatus status,
            Authentication auth) {

        authorizationService.checkPermission(auth, "ORDEN_TRABAJO_VER");
        Set<UUID> allowedPlantIds = policyService.getAllowedPlantIds(auth);
        if (allowedPlantIds.isEmpty()) {
            throw new AccessDeniedException("Access denied: user has no authorized plant or company scope for work orders");
        }

        List<WorkOrder> workOrders;
        if (plantId != null) {
            if (!allowedPlantIds.contains(plantId)) {
                throw new AccessDeniedException("Access denied: requested plant " + plantId + " is out of user scope");
            }
            if (status != null) {
                workOrders = workOrderRepository.findByPlantIdAndStatus(plantId, status);
            } else {
                workOrders = workOrderRepository.findByPlantId(plantId);
            }
        } else {
            if (status != null) {
                workOrders = workOrderRepository.findByPlantIdInAndStatus(allowedPlantIds, status);
            } else {
                workOrders = workOrderRepository.findByPlantIdIn(allowedPlantIds);
            }
        }

        List<WorkOrderResponse> response = workOrders.stream()
                .map(WorkOrderResponse::from)
                .toList();
        return ResponseEntity.ok(response);
    }

    @PostMapping
    @org.springframework.transaction.annotation.Transactional
    public ResponseEntity<WorkOrderResponse> createWorkOrder(
            @Valid @RequestBody CreateWorkOrderRequest request,
            Authentication auth) {

        Plant plant = authorizationService.authorizePlant(auth, request.plantId(), "ORDEN_TRABAJO_CREAR");
        UUID authenticatedUserId = authorizationService.getAuthenticatedUserId(auth);
        UUID derivedCompanyId = plant.getCompany().getId();

        WorkOrder created = workOrderService.createWorkOrder(
                derivedCompanyId,
                plant.getId(),
                request.customerId(),
                request.code(),
                request.itemId(),
                request.origin(),
                request.customerReference(),
                request.description(),
                request.requestedQty(),
                request.unitOfMeasure(),
                request.receivedAt(),
                request.requiredDate(),
                authenticatedUserId
        );

        return ResponseEntity.status(HttpStatus.CREATED).body(WorkOrderResponse.from(created));
    }

    @GetMapping("/{workOrderId}")
    public ResponseEntity<WorkOrderResponse> getWorkOrder(
            @PathVariable("workOrderId") UUID workOrderId,
            Authentication auth) {

        WorkOrder workOrder = authorizationService.authorizeWorkOrder(auth, workOrderId, "ORDEN_TRABAJO_VER");
        return ResponseEntity.ok(WorkOrderResponse.from(workOrder));
    }

    @PatchMapping("/{workOrderId}")
    @org.springframework.transaction.annotation.Transactional
    public ResponseEntity<WorkOrderResponse> updateWorkOrder(
            @PathVariable("workOrderId") UUID workOrderId,
            @Valid @RequestBody UpdateWorkOrderRequest request,
            Authentication auth) {

        authorizationService.authorizeWorkOrder(auth, workOrderId, "ORDEN_TRABAJO_EDITAR");
        WorkOrder updated = workOrderService.updateWorkOrder(
                workOrderId,
                request.customerReference(),
                request.description(),
                request.requiredDate()
        );
        return ResponseEntity.ok(WorkOrderResponse.from(updated));
    }

    @PostMapping("/{workOrderId}/confirm")
    @org.springframework.transaction.annotation.Transactional
    public ResponseEntity<WorkOrderResponse> confirmWorkOrder(
            @PathVariable("workOrderId") UUID workOrderId,
            Authentication auth) {

        authorizationService.authorizeWorkOrder(auth, workOrderId, "ORDEN_TRABAJO_CONFIRMAR");
        WorkOrder confirmed = workOrderService.confirmWorkOrder(workOrderId);
        return ResponseEntity.ok(WorkOrderResponse.from(confirmed));
    }

    @PostMapping("/{workOrderId}/cancel")
    @org.springframework.transaction.annotation.Transactional
    public ResponseEntity<WorkOrderResponse> cancelWorkOrder(
            @PathVariable("workOrderId") UUID workOrderId,
            @Valid @RequestBody CancelWorkOrderRequest request,
            Authentication auth) {

        authorizationService.authorizeWorkOrder(auth, workOrderId, "ORDEN_TRABAJO_CANCELAR");
        UUID authenticatedUserId = authorizationService.getAuthenticatedUserId(auth);
        WorkOrder cancelled = workOrderService.cancelWorkOrder(workOrderId, request.reason(), authenticatedUserId);
        return ResponseEntity.ok(WorkOrderResponse.from(cancelled));
    }
}
