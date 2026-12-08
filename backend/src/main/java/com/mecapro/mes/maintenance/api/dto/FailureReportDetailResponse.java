package com.mecapro.mes.maintenance.api.dto;

import com.mecapro.mes.maintenance.application.FailureReportDetailView;

import java.util.List;
import java.util.Map;
import java.util.UUID;

public record FailureReportDetailResponse(
        FailureReportResponse report,
        List<MaintenanceInterventionResponse> interventions,
        MachineReleaseResponse release
) {
    public static FailureReportDetailResponse fromView(FailureReportDetailView view) {
        return fromView(view, Map.of());
    }

    public static FailureReportDetailResponse fromView(FailureReportDetailView view, Map<UUID, String> workerDisplays) {
        return new FailureReportDetailResponse(
                FailureReportResponse.fromDomain(view.report(), workerDisplays),
                view.interventions().stream()
                        .map(iv -> MaintenanceInterventionResponse.fromDomain(iv, workerDisplays))
                        .toList(),
                view.release() != null ? MachineReleaseResponse.fromDomain(view.release()) : null
        );
    }
}
