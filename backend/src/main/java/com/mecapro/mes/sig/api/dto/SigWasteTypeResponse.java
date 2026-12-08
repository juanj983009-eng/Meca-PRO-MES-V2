package com.mecapro.mes.sig.api.dto;

import com.mecapro.mes.sig.application.dto.SigWasteTypeDto;

import java.util.UUID;

public record SigWasteTypeResponse(
        UUID id,
        UUID companyId,
        String code,
        String name,
        boolean hazardous,
        String unitOfMeasure,
        boolean active
) {
    public static SigWasteTypeResponse fromDto(SigWasteTypeDto dto) {
        return new SigWasteTypeResponse(
                dto.id(),
                dto.companyId(),
                dto.code(),
                dto.name(),
                dto.hazardous(),
                dto.unitOfMeasure(),
                dto.active()
        );
    }
}
