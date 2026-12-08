package com.mecapro.mes.resources.api.dto;

import jakarta.validation.constraints.NotNull;
import java.util.List;

public record AssignCapabilitiesRequest(
        @NotNull List<String> capabilityCodes
) {}
