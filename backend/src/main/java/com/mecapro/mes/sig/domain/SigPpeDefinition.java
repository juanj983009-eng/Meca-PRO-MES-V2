package com.mecapro.mes.sig.domain;

import java.util.Objects;
import java.util.UUID;

/**
 * Pure domain entity representing a PPE definition over a Warehouse Item.
 * Invariants:
 * - companyId and itemId are mandatory.
 * - replacementDays, if specified, must be > 0.
 * - Does not duplicate item catalog attributes (name, code, uom, stock belong to Warehouse).
 */
public class SigPpeDefinition {

    private final UUID id;
    private final UUID companyId;
    private final UUID itemId;
    private Integer replacementDays;
    private boolean requiresReturn;
    private boolean active;
    private String purpose;
    private String characteristics;
    private String usageRecommendations;

    public SigPpeDefinition(
            UUID id,
            UUID companyId,
            UUID itemId,
            Integer replacementDays,
            boolean requiresReturn,
            boolean active
    ) {
        this(id, companyId, itemId, replacementDays, requiresReturn, active, null, null, null);
    }

    public SigPpeDefinition(
            UUID id,
            UUID companyId,
            UUID itemId,
            Integer replacementDays,
            boolean requiresReturn,
            boolean active,
            String purpose,
            String characteristics,
            String usageRecommendations
    ) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.companyId = Objects.requireNonNull(companyId, "companyId must not be null");
        this.itemId = Objects.requireNonNull(itemId, "itemId must not be null");
        setReplacementDays(replacementDays);
        this.requiresReturn = requiresReturn;
        this.active = active;
        setPurpose(purpose);
        setCharacteristics(characteristics);
        setUsageRecommendations(usageRecommendations);
    }

    public static SigPpeDefinition create(
            UUID id,
            UUID companyId,
            UUID itemId,
            Integer replacementDays,
            boolean requiresReturn,
            boolean active
    ) {
        return new SigPpeDefinition(id, companyId, itemId, replacementDays, requiresReturn, active);
    }

    public static SigPpeDefinition create(
            UUID id,
            UUID companyId,
            UUID itemId,
            Integer replacementDays,
            boolean requiresReturn,
            boolean active,
            String purpose,
            String characteristics,
            String usageRecommendations
    ) {
        return new SigPpeDefinition(
                id, companyId, itemId, replacementDays, requiresReturn, active,
                purpose, characteristics, usageRecommendations
        );
    }

    public UUID getId() {
        return id;
    }

    public UUID getCompanyId() {
        return companyId;
    }

    public UUID getItemId() {
        return itemId;
    }

    public Integer getReplacementDays() {
        return replacementDays;
    }

    public void setReplacementDays(Integer replacementDays) {
        if (replacementDays != null && replacementDays <= 0) {
            throw new IllegalArgumentException("replacementDays must be greater than zero");
        }
        this.replacementDays = replacementDays;
    }

    public boolean isRequiresReturn() {
        return requiresReturn;
    }

    public void setRequiresReturn(boolean requiresReturn) {
        this.requiresReturn = requiresReturn;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public String getPurpose() {
        return purpose;
    }

    public void setPurpose(String purpose) {
        this.purpose = normalizeOptionalText(purpose);
    }

    public String getCharacteristics() {
        return characteristics;
    }

    public void setCharacteristics(String characteristics) {
        this.characteristics = normalizeOptionalText(characteristics);
    }

    public String getUsageRecommendations() {
        return usageRecommendations;
    }

    public void setUsageRecommendations(String usageRecommendations) {
        this.usageRecommendations = normalizeOptionalText(usageRecommendations);
    }

    private static String normalizeOptionalText(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
