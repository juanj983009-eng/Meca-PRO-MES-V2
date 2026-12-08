package com.mecapro.mes.warehouse.domain;

import com.mecapro.mes.warehouse.domain.exception.InsufficientStockException;
import com.mecapro.mes.warehouse.domain.exception.InvalidQuantityException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import org.hibernate.Hibernate;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "stock_balances", schema = "app")
public class StockBalance {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "item_id", nullable = false)
    private UUID itemId;

    @Column(name = "storage_location_id", nullable = false)
    private UUID storageLocationId;

    @Column(name = "lot_id")
    private UUID lotId;

    @Column(name = "quantity", precision = 14, scale = 3, nullable = false)
    private BigDecimal quantity;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    protected StockBalance() {
    }

    public StockBalance(UUID id, UUID itemId, UUID storageLocationId, UUID lotId, BigDecimal quantity) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.itemId = Objects.requireNonNull(itemId, "itemId must not be null");
        this.storageLocationId = Objects.requireNonNull(storageLocationId, "storageLocationId must not be null");
        this.lotId = lotId;
        if (quantity == null || quantity.compareTo(BigDecimal.ZERO) < 0) {
            throw new InvalidQuantityException("Stock balance quantity must be non-null and greater than or equal to zero");
        }
        this.quantity = quantity;
    }

    public void increase(BigDecimal qty) {
        if (qty == null || qty.compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidQuantityException("Quantity to increase must be strictly greater than zero");
        }
        this.quantity = this.quantity.add(qty);
    }

    public void decrease(BigDecimal qty) {
        if (qty == null || qty.compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidQuantityException("Quantity to decrease must be strictly greater than zero");
        }
        if (this.quantity.compareTo(qty) < 0) {
            throw new InsufficientStockException(
                    "Insufficient stock: current balance is " + this.quantity + ", requested decrease is " + qty
            );
        }
        this.quantity = this.quantity.subtract(qty);
    }

    public UUID getId() {
        return id;
    }

    public UUID getItemId() {
        return itemId;
    }

    public UUID getStorageLocationId() {
        return storageLocationId;
    }

    public UUID getLotId() {
        return lotId;
    }

    public BigDecimal getQuantity() {
        return quantity;
    }

    public Long getVersion() {
        return version;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || Hibernate.getClass(this) != Hibernate.getClass(o)) return false;
        StockBalance that = (StockBalance) o;
        return getId() != null && Objects.equals(getId(), that.getId());
    }

    @Override
    public int hashCode() {
        return Hibernate.getClass(this).hashCode();
    }
}
