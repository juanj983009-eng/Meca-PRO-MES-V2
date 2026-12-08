package com.mecapro.mes.quality.domain;

import com.mecapro.mes.identity.domain.User;
import com.mecapro.mes.production.domain.Hp;
import com.mecapro.mes.quality.domain.exception.InvalidInspectionStateException;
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
@Table(name = "quality_releases", schema = "app")
public class QualityRelease {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "inspection_id", nullable = false)
    private QualityInspection inspection;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "hp_id", nullable = false)
    private Hp hp;

    @Column(name = "released_qty", precision = 14, scale = 3, nullable = false)
    private BigDecimal releasedQty;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "released_by_user_id", nullable = false)
    private User releasedByUser;

    @Column(name = "released_at", nullable = false)
    private Instant releasedAt;

    @Column(name = "notes", length = 500)
    private String notes;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    protected QualityRelease() {
    }

    public QualityRelease(
            UUID id,
            QualityInspection inspection,
            Hp hp,
            BigDecimal releasedQty,
            User releasedByUser,
            Instant releasedAt,
            String notes,
            Instant createdAt
    ) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.inspection = Objects.requireNonNull(inspection, "inspection must not be null");
        this.hp = Objects.requireNonNull(hp, "hp must not be null");
        this.releasedQty = Objects.requireNonNull(releasedQty, "releasedQty must not be null");
        this.releasedByUser = Objects.requireNonNull(releasedByUser, "releasedByUser must not be null");
        this.releasedAt = Objects.requireNonNull(releasedAt, "releasedAt must not be null");

        if (!inspection.isCompleted()) {
            throw new InvalidInspectionStateException("Cannot release from an inspection that is not completed");
        }
        if (inspection.getConformingQty() == null || inspection.getConformingQty().compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidQuantityException("Inspection has no conforming quantity to release");
        }
        if (releasedQty.compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidQuantityException("releasedQty must be greater than zero");
        }
        if (releasedQty.compareTo(inspection.getConformingQty()) != 0) {
            throw new InvalidQuantityException("releasedQty must match inspection conformingQty");
        }
        if (!Objects.equals(hp.getId(), inspection.getHp().getId())) {
            throw new IllegalArgumentException("hp must match inspection hp");
        }
        if (notes != null && notes.length() > 500) {
            throw new IllegalArgumentException("notes cannot exceed 500 characters");
        }

        this.notes = notes;
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null");
    }

    public static QualityRelease create(
            UUID id,
            QualityInspection inspection,
            Hp hp,
            BigDecimal releasedQty,
            User releasedByUser,
            Instant releasedAt,
            String notes
    ) {
        Objects.requireNonNull(releasedAt, "releasedAt must not be null");
        return new QualityRelease(id, inspection, hp, releasedQty, releasedByUser, releasedAt, notes, releasedAt);
    }

    public UUID getId() {
        return id;
    }

    public QualityInspection getInspection() {
        return inspection;
    }

    public Hp getHp() {
        return hp;
    }

    public BigDecimal getReleasedQty() {
        return releasedQty;
    }

    public User getReleasedByUser() {
        return releasedByUser;
    }

    public Instant getReleasedAt() {
        return releasedAt;
    }

    public String getNotes() {
        return notes;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Long getVersion() {
        return version;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof QualityRelease that)) return false;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}
