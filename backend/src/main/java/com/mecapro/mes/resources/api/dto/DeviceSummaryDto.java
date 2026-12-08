package com.mecapro.mes.resources.api.dto;

import java.io.Serializable;
import java.util.UUID;

public record DeviceSummaryDto(
    UUID id,
    String code,
    String name
) implements Serializable {}
