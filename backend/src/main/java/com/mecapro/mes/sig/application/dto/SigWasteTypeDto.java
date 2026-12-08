package com.mecapro.mes.sig.application.dto;

import com.mecapro.mes.sig.domain.SigWasteType;

import java.util.UUID;

public record SigWasteTypeDto(
        UUID id,
        UUID companyId,
        String code,
        String name,
        boolean hazardous,
        String unitOfMeasure,
        boolean active
) {
    public static SigWasteTypeDto fromDomain(SigWasteType domain) {
        return new SigWasteTypeDto(
                domain.getId(),
                domain.getCompanyId(),
                domain.getCode(),
                domain.getName(),
                domain.isHazardous(),
                domain.getUnitOfMeasure(),
                domain.isActive()
        );
    }
}
