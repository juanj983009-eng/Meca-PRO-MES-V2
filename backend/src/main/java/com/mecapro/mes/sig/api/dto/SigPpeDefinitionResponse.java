package com.mecapro.mes.sig.api.dto;

import com.mecapro.mes.sig.application.dto.SigPpeDefinitionDto;

import java.time.Instant;
import java.util.UUID;

public record SigPpeDefinitionResponse(
        UUID id,
        UUID companyId,
        UUID itemId,
        Integer replacementDays,
        boolean requiresReturn,
        boolean active,
        String itemCode,
        String itemName,
        String itemDescription,
        String unitOfMeasure,
        String purpose,
        String characteristics,
        String usageRecommendations,
        boolean hasImage,
        String imageUrl,
        String imageFilename,
        Instant imageUpdatedAt
) {
    public static SigPpeDefinitionResponse fromDto(SigPpeDefinitionDto dto) {
        String imageUrl = dto.hasImage()
                ? "/api/v1/sig/ppe-definitions/" + dto.id() + "/image"
                    + (dto.imageUpdatedAt() != null ? "?v=" + dto.imageUpdatedAt().toEpochMilli() : "")
                : null;
        return new SigPpeDefinitionResponse(
                dto.id(),
                dto.companyId(),
                dto.itemId(),
                dto.replacementDays(),
                dto.requiresReturn(),
                dto.active(),
                dto.itemCode(),
                dto.itemName(),
                dto.itemDescription(),
                dto.unitOfMeasure(),
                dto.purpose(),
                dto.characteristics(),
                dto.usageRecommendations(),
                dto.hasImage(),
                imageUrl,
                dto.imageFilename(),
                dto.imageUpdatedAt()
        );
    }
}
