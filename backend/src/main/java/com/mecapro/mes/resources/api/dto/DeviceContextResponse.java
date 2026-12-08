package com.mecapro.mes.resources.api.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.io.Serializable;

public record DeviceContextResponse(
    boolean configured,
    DeviceSummaryDto device,
    WorkstationSummaryDto workstation,
    AreaSummaryDto area,
    PlantSummaryDto plant,
    MachineSummaryDto currentMachine,
    @JsonInclude(JsonInclude.Include.NON_NULL)
    String message
) implements Serializable {

    public static DeviceContextResponse configured(
            DeviceSummaryDto device,
            WorkstationSummaryDto workstation,
            AreaSummaryDto area,
            PlantSummaryDto plant,
            MachineSummaryDto currentMachine) {
        return new DeviceContextResponse(true, device, workstation, area, plant, currentMachine, null);
    }

    public static DeviceContextResponse unconfigured(
            DeviceSummaryDto device,
            String message) {
        return new DeviceContextResponse(false, device, null, null, null, null, message);
    }
}
