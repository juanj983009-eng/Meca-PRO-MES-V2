package com.mecapro.mes.sig.infrastructure.persistence;

import com.mecapro.mes.sig.domain.SigCorrectiveActionStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface SigCorrectiveActionJpaRepository extends JpaRepository<SigCorrectiveActionJpaEntity, UUID> {

    List<SigCorrectiveActionJpaEntity> findByEventId(UUID eventId);

    List<SigCorrectiveActionJpaEntity> findByEventIdAndStatus(UUID eventId, SigCorrectiveActionStatus status);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("SELECT a FROM SigCorrectiveActionJpaEntity a WHERE a.id = :id")
    java.util.Optional<SigCorrectiveActionJpaEntity> findByIdForUpdate(@org.springframework.data.repository.query.Param("id") UUID id);
}
