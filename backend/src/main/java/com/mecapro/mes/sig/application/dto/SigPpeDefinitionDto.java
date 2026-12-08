package com.mecapro.mes.sig.application.dto;

import com.mecapro.mes.sig.domain.SigPpeDefinition;

import java.time.Instant;
import java.util.UUID;

public record SigPpeDefinitionDto(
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
        String imageContentType,
        String imageFilename,
        Instant imageUpdatedAt
) {
    public static SigPpeDefinitionDto fromDomain(SigPpeDefinition domain) {
        return new SigPpeDefinitionDto(
                domain.getId(),
                domain.getCompanyId(),
                domain.getItemId(),
                domain.getReplacementDays(),
                domain.isRequiresReturn(),
                domain.isActive(),
                null,
                null,
                null,
                null,
                domain.getPurpose(),
                domain.getCharacteristics(),
                domain.getUsageRecommendations(),
                false,
                null,
                null,
                null
        );
    }
}
