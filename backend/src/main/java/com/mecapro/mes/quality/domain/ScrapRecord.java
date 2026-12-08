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

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "scrap_records", schema = "app")
public class ScrapRecord {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "non_conformity_id", nullable = false)
    private NonConformity nonConformity;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "hp_id", nullable = false)
    private Hp hp;

    @Column(name = "scrap_qty", precision = 14, scale = 3, nullable = false)
    private BigDecimal scrapQty;

    @Column(name = "reason_code", length = 50, nullable = false)
    private String reasonCode;

    @Column(name = "notes", length = 500)
    private String notes;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "scrapped_by_user_id", nullable = false)
    private User scrappedByUser;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected ScrapRecord() {
    }

    public ScrapRecord(
            UUID id,
            NonConformity nonConformity,
            Hp hp,
            BigDecimal scrapQty,
            String reasonCode,
            String notes,
            User scrappedByUser,
            Instant createdAt
    ) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.nonConformity = Objects.requireNonNull(nonConformity, "nonConformity must not be null");
        this.hp = Objects.requireNonNull(hp, "hp must not be null");
        this.scrapQty = Objects.requireNonNull(scrapQty, "scrapQty must not be null");
        this.scrappedByUser = Objects.requireNonNull(scrappedByUser, "scrappedByUser must not be null");

        if (reasonCode == null || reasonCode.trim().isEmpty()) {
            throw new IllegalArgumentException("reasonCode must not be null or blank");
        }
        if (reasonCode.trim().length() > 50) {
            throw new IllegalArgumentException("reasonCode cannot exceed 50 characters");
        }
        this.reasonCode = reasonCode.trim();

        if (notes != null && notes.length() > 500) {
            throw new IllegalArgumentException("notes cannot exceed 500 characters");
        }
        this.notes = notes;

        if (nonConformity.getDisposition() != NonConformityDisposition.SCRAP) {
            throw new IllegalStateException("NonConformity disposition must be SCRAP to create ScrapRecord");
        }
        if (scrapQty.compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidQuantityException("scrapQty must be greater than zero");
        }
        if (scrapQty.compareTo(nonConformity.getAffectedQty()) != 0) {
            throw new InvalidQuantityException("scrapQty must match nonConformity affectedQty");
        }
        if (!Objects.equals(hp.getId(), nonConformity.getHp().getId())) {
            throw new IllegalArgumentException("hp must match nonConformity hp");
        }

        this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null");
    }

    public static ScrapRecord create(
            UUID id,
            NonConformity nonConformity,
            Hp hp,
            BigDecimal scrapQty,
            String reasonCode,
            String notes,
            User scrappedByUser,
            Instant createdAt
    ) {
        Objects.requireNonNull(createdAt, "createdAt must not be null");
        return new ScrapRecord(id, nonConformity, hp, scrapQty, reasonCode, notes, scrappedByUser, createdAt);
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

    public BigDecimal getScrapQty() {
        return scrapQty;
    }

    public String getReasonCode() {
        return reasonCode;
    }

    public String getNotes() {
        return notes;
    }

    public User getScrappedByUser() {
        return scrappedByUser;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ScrapRecord that)) return false;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}
