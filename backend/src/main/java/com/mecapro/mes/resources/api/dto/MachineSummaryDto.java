package com.mecapro.mes.resources.api.dto;

import java.io.Serializable;
import java.util.UUID;

public record MachineSummaryDto(
    UUID id,
    String code,
    String name,
    String status
) implements Serializable {}
