package com.mecapro.mes.warehouse.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.hibernate.Hibernate;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "inventory_lots", schema = "app")
public class InventoryLot {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "item_id", nullable = false)
    private UUID itemId;

    @Column(name = "lot_number", length = 64, nullable = false)
    private String lotNumber;

    @Column(name = "supplier_lot", length = 64)
    private String supplierLot;

    @Column(name = "hp_id")
    private UUID hpId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected InventoryLot() {
    }

    public InventoryLot(UUID id, UUID itemId, String lotNumber, String supplierLot, UUID hpId, Instant createdAt) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.itemId = Objects.requireNonNull(itemId, "itemId must not be null");
        if (lotNumber == null || lotNumber.isBlank()) {
            throw new IllegalArgumentException("lotNumber must not be blank");
        }
        this.lotNumber = lotNumber.trim();
        this.supplierLot = (supplierLot != null && !supplierLot.isBlank()) ? supplierLot.trim() : null;
        this.hpId = hpId;
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null");
    }

    public UUID getId() {
        return id;
    }

    public UUID getItemId() {
        return itemId;
    }

    public String getLotNumber() {
        return lotNumber;
    }

    public String getSupplierLot() {
        return supplierLot;
    }

    public UUID getHpId() {
        return hpId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    /**
     * Domain-only helper: derives whether this lot originated from internal production.
     * Note: Not a persisted field, not part of public REST contract. Derives exclusively from hpId != null.
     */
    public boolean isProductionLot() {
        return hpId != null;
    }

    /**
     * Domain-only helper: derives whether this lot originated from an external supplier.
     * Note: Not a persisted field, not part of public REST contract. Derives exclusively from hpId == null.
     */
    public boolean isExternalLot() {
        return hpId == null;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || Hibernate.getClass(this) != Hibernate.getClass(o)) return false;
        InventoryLot that = (InventoryLot) o;
        return getId() != null && Objects.equals(getId(), that.getId());
    }

    @Override
    public int hashCode() {
        return Hibernate.getClass(this).hashCode();
    }
}
