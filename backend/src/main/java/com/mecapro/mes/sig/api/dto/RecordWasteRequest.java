package com.mecapro.mes.sig.api.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;
import java.util.UUID;

public record RecordWasteRequest(
        @NotNull UUID companyId,
        @NotNull UUID plantId,
        UUID areaId,
        @NotNull UUID wasteTypeId,
        @NotNull @Positive BigDecimal quantity,
        String notes
) {}
