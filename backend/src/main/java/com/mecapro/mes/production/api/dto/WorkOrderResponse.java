package com.mecapro.mes.production.api.dto;

import com.mecapro.mes.production.domain.WorkOrder;
import com.mecapro.mes.production.domain.WorkOrderOrigin;
import com.mecapro.mes.production.domain.WorkOrderStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record WorkOrderResponse(
        UUID id,
        String code,
        WorkOrderOrigin origin,
        String customerReference,
        String description,
        BigDecimal requestedQty,
        String unitOfMeasure,
        Instant receivedAt,
        LocalDate requiredDate,
        WorkOrderStatus status,
        String cancellationReason,
        Instant cancelledAt,
        PlantSummaryDto plant,
        CustomerSummaryDto customer,
        Instant createdAt,
        Instant updatedAt,
        Long version
) {
    public static WorkOrderResponse from(WorkOrder wo) {
        PlantSummaryDto plantSummary = new PlantSummaryDto(
                wo.getPlant().getId(),
                wo.getPlant().getCode(),
                wo.getPlant().getName()
        );
        CustomerSummaryDto customerSummary = wo.getCustomer() != null ? new CustomerSummaryDto(
                wo.getCustomer().getId(),
                wo.getCustomer().getCode(),
                wo.getCustomer().getName()
        ) : null;

        return new WorkOrderResponse(
                wo.getId(),
                wo.getCode(),
                wo.getOrigin(),
                wo.getCustomerReference(),
                wo.getDescription(),
                wo.getRequestedQty(),
                wo.getUnitOfMeasure(),
                wo.getReceivedAt(),
                wo.getRequiredDate(),
                wo.getStatus(),
                wo.getCancellationReason(),
                wo.getCancelledAt(),
                plantSummary,
                customerSummary,
                wo.getCreatedAt(),
                wo.getUpdatedAt(),
                wo.getVersion()
        );
    }
}
