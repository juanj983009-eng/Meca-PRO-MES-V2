package com.mecapro.mes.maintenance.application;

import java.util.List;
import java.util.UUID;

public record MachineMaintenanceHistoryView(
        UUID machineId,
        List<FailureReportDetailView> reports
) {
}
