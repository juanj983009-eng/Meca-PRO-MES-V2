package com.mecapro.mes.quality.domain;

import com.mecapro.mes.identity.domain.User;
import com.mecapro.mes.production.domain.Hp;
import com.mecapro.mes.quality.domain.exception.InvalidInspectionStateException;
import com.mecapro.mes.quality.domain.exception.InvalidQuantityException;
import com.mecapro.mes.quality.domain.exception.NonConformityAlreadyDisposedException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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
@Table(name = "non_conformities", schema = "app")
public class NonConformity {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "inspection_id", nullable = false)
    private QualityInspection inspection;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "hp_id", nullable = false)
    private Hp hp;

    @Column(name = "affected_qty", precision = 14, scale = 3, nullable = false)
    private BigDecimal affectedQty;

    @Enumerated(EnumType.STRING)
    @Column(name = "defect_code", length = 32, nullable = false)
    private DefectCode defectCode;

    @Column(name = "description", length = 500, nullable = false)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "disposition", length = 32, nullable = false)
    private NonConformityDisposition disposition;

    @Column(name = "disposed_at")
    private Instant disposedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "disposed_by_user_id")
    private User disposedByUser;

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

    protected NonConformity() {
    }

    public NonConformity(
            UUID id,
            QualityInspection inspection,
            Hp hp,
            BigDecimal affectedQty,
            DefectCode defectCode,
            String description,
            User createdByUser,
            Instant createdAt,
            Instant updatedAt
    ) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.inspection = Objects.requireNonNull(inspection, "inspection must not be null");
        this.hp = Objects.requireNonNull(hp, "hp must not be null");
        this.affectedQty = Objects.requireNonNull(affectedQty, "affectedQty must not be null");
        this.defectCode = Objects.requireNonNull(defectCode, "defectCode must not be null");
        this.createdByUser = Objects.requireNonNull(createdByUser, "createdByUser must not be null");

        if (!inspection.isCompleted()) {
            throw new InvalidInspectionStateException("Cannot create NonConformity from an inspection that is not completed");
        }
        if (inspection.getNonconformingQty() == null || inspection.getNonconformingQty().compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidQuantityException("Inspection has no non-conforming quantity to create NonConformity");
        }
        if (affectedQty.compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidQuantityException("affectedQty must be greater than zero");
        }
        if (affectedQty.compareTo(inspection.getNonconformingQty()) > 0) {
            throw new InvalidQuantityException("affectedQty cannot exceed inspection nonconformingQty");
        }
        if (!hp.equals(inspection.getHp())) {
            throw new IllegalArgumentException("hp must match inspection hp");
        }
        if (description == null || description.trim().isEmpty()) {
            throw new IllegalArgumentException("description must not be null or blank");
        }
        if (description.trim().length() > 500) {
            throw new IllegalArgumentException("description cannot exceed 500 characters");
        }

        this.description = description.trim();
        this.disposition = NonConformityDisposition.PENDING;
        this.disposedAt = null;
        this.disposedByUser = null;
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null");
        this.updatedAt = Objects.requireNonNull(updatedAt, "updatedAt must not be null");
    }

    public static NonConformity create(
            UUID id,
            QualityInspection inspection,
            Hp hp,
            BigDecimal affectedQty,
            DefectCode defectCode,
            String description,
            User createdByUser,
            Instant createdAt
    ) {
        Objects.requireNonNull(createdAt, "createdAt must not be null");
        return new NonConformity(
                id,
                inspection,
                hp,
                affectedQty,
                defectCode,
                description,
                createdByUser,
                createdAt,
                createdAt
        );
    }

    public void disposeRework(User user, Instant disposedAt) {
        if (this.disposition != NonConformityDisposition.PENDING) {
            throw new NonConformityAlreadyDisposedException("NonConformity already disposed with disposition: " + this.disposition);
        }
        Objects.requireNonNull(user, "user must not be null");
        Objects.requireNonNull(disposedAt, "disposedAt must not be null");
        if (disposedAt.isBefore(this.createdAt)) {
            throw new IllegalArgumentException("disposedAt cannot be earlier than createdAt");
        }

        this.disposition = NonConformityDisposition.REWORK;
        this.disposedByUser = user;
        this.disposedAt = disposedAt;
        this.updatedAt = disposedAt;
    }

    public void disposeScrap(User user, Instant disposedAt) {
        if (this.disposition != NonConformityDisposition.PENDING) {
            throw new NonConformityAlreadyDisposedException("NonConformity already disposed with disposition: " + this.disposition);
        }
        Objects.requireNonNull(user, "user must not be null");
        Objects.requireNonNull(disposedAt, "disposedAt must not be null");
        if (disposedAt.isBefore(this.createdAt)) {
            throw new IllegalArgumentException("disposedAt cannot be earlier than createdAt");
        }

        this.disposition = NonConformityDisposition.SCRAP;
        this.disposedByUser = user;
        this.disposedAt = disposedAt;
        this.updatedAt = disposedAt;
    }

    public boolean isPending() {
        return this.disposition == NonConformityDisposition.PENDING;
    }

    public boolean isDisposed() {
        return this.disposition != NonConformityDisposition.PENDING;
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

    public BigDecimal getAffectedQty() {
        return affectedQty;
    }

    public DefectCode getDefectCode() {
        return defectCode;
    }

    public String getDescription() {
        return description;
    }

    public NonConformityDisposition getDisposition() {
        return disposition;
    }

    public Instant getDisposedAt() {
        return disposedAt;
    }

    public User getDisposedByUser() {
        return disposedByUser;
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
        if (!(o instanceof NonConformity that)) return false;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}
