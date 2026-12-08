package com.mecapro.mes.identity.domain;

import com.mecapro.mes.organization.domain.Area;
import com.mecapro.mes.organization.domain.Company;
import com.mecapro.mes.organization.domain.Plant;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "user_scopes", schema = "app")
public class UserScope {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(name = "scope_type", length = 20, nullable = false)
    private ScopeType scopeType;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "company_id")
    private Company company;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "plant_id")
    private Plant plant;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "area_id")
    private Area area;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected UserScope() {
    }

    public UserScope(UUID id, User user, ScopeType scopeType, Company company,
                     Plant plant, Area area, Instant createdAt) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.user = Objects.requireNonNull(user, "user must not be null");
        this.scopeType = Objects.requireNonNull(scopeType, "scopeType must not be null");
        this.company = company;
        this.plant = plant;
        this.area = area;
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null");
        validateScopeReference();
    }

    public static UserScope ofCompany(User user, Company company, Instant at) {
        return new UserScope(UUID.randomUUID(), user, ScopeType.COMPANY, company, null, null, at);
    }

    public static UserScope ofPlant(User user, Plant plant, Instant at) {
        return new UserScope(UUID.randomUUID(), user, ScopeType.PLANT, null, plant, null, at);
    }

    public static UserScope ofArea(User user, Area area, Instant at) {
        return new UserScope(UUID.randomUUID(), user, ScopeType.AREA, null, null, area, at);
    }

    public void validateScopeReference() {
        if (scopeType == null) {
            throw new IllegalArgumentException("scopeType must not be null");
        }
        switch (scopeType) {
            case COMPANY -> {
                if (company == null || plant != null || area != null) {
                    throw new IllegalArgumentException("COMPANY scope requires company and must not have plant or area");
                }
            }
            case PLANT -> {
                if (plant == null || company != null || area != null) {
                    throw new IllegalArgumentException("PLANT scope requires plant and must not have company or area");
                }
            }
            case AREA -> {
                if (area == null || company != null || plant != null) {
                    throw new IllegalArgumentException("AREA scope requires area and must not have company or plant");
                }
            }
        }
    }

    public UUID getId() {
        return id;
    }

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
    }

    public ScopeType getScopeType() {
        return scopeType;
    }

    public Company getCompany() {
        return company;
    }

    public Plant getPlant() {
        return plant;
    }

    public Area getArea() {
        return area;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof UserScope userScope)) return false;
        return Objects.equals(id, userScope.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}
