package com.mecapro.mes.resources.api.dto;

import java.io.Serializable;
import java.util.UUID;

public record DeviceProvisionResponse(
    UUID deviceId,
    String code,
    String deviceToken,
    String warning
) implements Serializable {}
