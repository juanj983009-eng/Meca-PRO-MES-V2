package com.mecapro.mes.resources.api.dto;

import com.mecapro.mes.resources.domain.DeviceStatus;
import com.mecapro.mes.resources.domain.DeviceType;
import java.io.Serializable;
import java.util.UUID;

public record DeviceDetailDto(
    UUID id,
    UUID companyId,
    String code,
    String name,
    DeviceType deviceType,
    DeviceStatus status,
    boolean isProvisioned,
    WorkstationSummaryDto currentWorkstation
) implements Serializable {}
