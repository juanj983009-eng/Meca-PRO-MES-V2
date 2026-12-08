package com.mecapro.mes.warehouse.domain;

import com.mecapro.mes.warehouse.domain.exception.InvalidMovementException;
import com.mecapro.mes.warehouse.domain.exception.InvalidQuantityException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.hibernate.Hibernate;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "inventory_movement_lines", schema = "app")
public class InventoryMovementLine {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "movement_id", nullable = false)
    private UUID movementId;

    @Column(name = "line_number", nullable = false)
    private int lineNumber;

    @Column(name = "item_id", nullable = false)
    private UUID itemId;

    @Column(name = "lot_id")
    private UUID lotId;

    @Column(name = "from_location_id")
    private UUID fromLocationId;

    @Column(name = "to_location_id")
    private UUID toLocationId;

    @Column(name = "quantity", precision = 14, scale = 3, nullable = false)
    private BigDecimal quantity;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected InventoryMovementLine() {
    }

    public InventoryMovementLine(UUID id, UUID movementId, int lineNumber,
                                 UUID itemId, UUID lotId,
                                 UUID fromLocationId, UUID toLocationId,
                                 BigDecimal quantity, Instant createdAt) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.movementId = Objects.requireNonNull(movementId, "movementId must not be null");
        if (lineNumber <= 0) {
            throw new IllegalArgumentException("lineNumber must be greater than zero");
        }
        this.lineNumber = lineNumber;
        this.itemId = Objects.requireNonNull(itemId, "itemId must not be null");
        this.lotId = lotId;

        if (fromLocationId == null && toLocationId == null) {
            throw new InvalidMovementException("Movement line requires at least one location (from or to)");
        }
        if (fromLocationId != null && toLocationId != null && fromLocationId.equals(toLocationId)) {
            throw new InvalidMovementException("Movement line cannot have identical fromLocationId and toLocationId");
        }
        this.fromLocationId = fromLocationId;
        this.toLocationId = toLocationId;

        if (quantity == null || quantity.compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidQuantityException("Movement line quantity must be strictly greater than zero");
        }
        this.quantity = quantity;
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null");
    }

    public UUID getId() {
        return id;
    }

    public UUID getMovementId() {
        return movementId;
    }

    public int getLineNumber() {
        return lineNumber;
    }

    public UUID getItemId() {
        return itemId;
    }

    public UUID getLotId() {
        return lotId;
    }

    public UUID getFromLocationId() {
        return fromLocationId;
    }

    public UUID getToLocationId() {
        return toLocationId;
    }

    public BigDecimal getQuantity() {
        return quantity;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || Hibernate.getClass(this) != Hibernate.getClass(o)) return false;
        InventoryMovementLine that = (InventoryMovementLine) o;
        return getId() != null && Objects.equals(getId(), that.getId());
    }

    @Override
    public int hashCode() {
        return Hibernate.getClass(this).hashCode();
    }
}
