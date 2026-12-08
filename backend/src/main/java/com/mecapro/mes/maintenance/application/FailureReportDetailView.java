package com.mecapro.mes.maintenance.application;

import com.mecapro.mes.maintenance.domain.FailureReport;
import com.mecapro.mes.maintenance.domain.MachineRelease;
import com.mecapro.mes.maintenance.domain.MaintenanceIntervention;

import java.util.List;

public record FailureReportDetailView(
        FailureReport report,
        List<MaintenanceIntervention> interventions,
        MachineRelease release
) {
}
