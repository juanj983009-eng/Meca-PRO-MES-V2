package com.mecapro.mes.quality.domain;

import com.mecapro.mes.identity.domain.User;
import com.mecapro.mes.production.domain.Hp;
import com.mecapro.mes.quality.domain.exception.InvalidQuantityException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "rework_cycles", schema = "app")
public class ReworkCycle {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "non_conformity_id", nullable = false)
    private NonConformity nonConformity;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "hp_id", nullable = false)
    private Hp hp;

    @Column(name = "rework_qty", precision = 14, scale = 3, nullable = false)
    private BigDecimal reworkQty;

    @Column(name = "cycle_number", nullable = false)
    private Integer cycleNumber;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "created_by_user_id", nullable = false)
    private User createdByUser;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    protected ReworkCycle() {
    }

    public ReworkCycle(
            UUID id,
            NonConformity nonConformity,
            Hp hp,
            BigDecimal reworkQty,
            Integer cycleNumber,
            User createdByUser,
            Instant createdAt,
            Instant updatedAt
    ) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.nonConformity = Objects.requireNonNull(nonConformity, "nonConformity must not be null");
        this.hp = Objects.requireNonNull(hp, "hp must not be null");
        this.reworkQty = Objects.requireNonNull(reworkQty, "reworkQty must not be null");
        this.cycleNumber = Objects.requireNonNull(cycleNumber, "cycleNumber must not be null");
        this.createdByUser = Objects.requireNonNull(createdByUser, "createdByUser must not be null");

        if (nonConformity.getDisposition() != NonConformityDisposition.REWORK) {
            throw new IllegalStateException("NonConformity disposition must be REWORK to create ReworkCycle");
        }
        if (reworkQty.compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidQuantityException("reworkQty must be greater than zero");
        }
        if (reworkQty.compareTo(nonConformity.getAffectedQty()) != 0) {
            throw new InvalidQuantityException("reworkQty must match nonConformity affectedQty");
        }
        if (cycleNumber <= 0) {
            throw new IllegalArgumentException("cycleNumber must be greater than zero");
        }
        if (!Objects.equals(hp.getId(), nonConformity.getHp().getId())) {
            throw new IllegalArgumentException("hp must match nonConformity hp");
        }

        this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null");
        this.updatedAt = Objects.requireNonNull(updatedAt, "updatedAt must not be null");
    }

    public static ReworkCycle create(
            UUID id,
            NonConformity nonConformity,
            Hp hp,
            BigDecimal reworkQty,
            Integer cycleNumber,
            User createdByUser,
            Instant createdAt
    ) {
        Objects.requireNonNull(createdAt, "createdAt must not be null");
        return new ReworkCycle(id, nonConformity, hp, reworkQty, cycleNumber, createdByUser, createdAt, createdAt);
    }

    public UUID getId() {
        return id;
    }

    public NonConformity getNonConformity() {
        return nonConformity;
    }

    public Hp getHp() {
        return hp;
    }

    public BigDecimal getReworkQty() {
        return reworkQty;
    }

    public Integer getCycleNumber() {
        return cycleNumber;
    }

    public User getCreatedByUser() {
        return createdByUser;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public Long getVersion() {
        return version;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ReworkCycle that)) return false;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}
