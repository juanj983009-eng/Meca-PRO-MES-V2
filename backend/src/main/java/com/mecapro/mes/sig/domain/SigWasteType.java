package com.mecapro.mes.sig.domain;

import java.util.Objects;
import java.util.UUID;

/**
 * Pure domain entity representing an industrial waste catalog type.
 * Invariants:
 * - Single authoritative hazard dimension: hazardous (boolean).
 * - unitOfMeasure is the base authoritative unit for all records of this type.
 * - Categorical enums and color codes are excluded in MVP (ADR-012).
 */
public class SigWasteType {

    private final UUID id;
    private final UUID companyId;
    private String code;
    private String name;
    private boolean hazardous;
    private String unitOfMeasure;
    private boolean active;

    public SigWasteType(
            UUID id,
            UUID companyId,
            String code,
            String name,
            boolean hazardous,
            String unitOfMeasure,
            boolean active
    ) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.companyId = Objects.requireNonNull(companyId, "companyId must not be null");
        setCode(code);
        setName(name);
        this.hazardous = hazardous;
        setUnitOfMeasure(unitOfMeasure);
        this.active = active;
    }

    public static SigWasteType create(
            UUID id,
            UUID companyId,
            String code,
            String name,
            boolean hazardous,
            String unitOfMeasure,
            boolean active
    ) {
        return new SigWasteType(id, companyId, code, name, hazardous, unitOfMeasure, active);
    }

    public UUID getId() {
        return id;
    }

    public UUID getCompanyId() {
        return companyId;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        if (code == null || code.trim().isEmpty()) {
            throw new IllegalArgumentException("code must not be blank");
        }
        this.code = code.trim();
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("name must not be blank");
        }
        this.name = name.trim();
    }

    public boolean isHazardous() {
        return hazardous;
    }

    public void setHazardous(boolean hazardous) {
        this.hazardous = hazardous;
    }

    public String getUnitOfMeasure() {
        return unitOfMeasure;
    }

    public void setUnitOfMeasure(String unitOfMeasure) {
        if (unitOfMeasure == null || unitOfMeasure.trim().isEmpty()) {
            throw new IllegalArgumentException("unitOfMeasure must not be blank");
        }
        this.unitOfMeasure = unitOfMeasure.trim();
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }
}
