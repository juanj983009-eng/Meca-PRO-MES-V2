package com.mecapro.mes.maintenance.api.dto;

import com.mecapro.mes.maintenance.application.MachineMaintenanceHistoryView;

import java.util.List;
import java.util.UUID;

public record MachineMaintenanceHistoryResponse(
        UUID machineId,
        List<FailureReportDetailResponse> reports
) {
    public static MachineMaintenanceHistoryResponse fromView(MachineMaintenanceHistoryView view) {
        return new MachineMaintenanceHistoryResponse(
                view.machineId(),
                view.reports().stream().map(FailureReportDetailResponse::fromView).toList()
        );
    }
}
