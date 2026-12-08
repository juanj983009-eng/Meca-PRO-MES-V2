package com.mecapro.mes.quality.infrastructure;

import com.mecapro.mes.quality.domain.ScrapRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ScrapRecordRepository extends JpaRepository<ScrapRecord, UUID> {

    @Query("SELECT s FROM ScrapRecord s JOIN FETCH s.nonConformity JOIN FETCH s.hp JOIN FETCH s.scrappedByUser WHERE s.nonConformity.id = :nonConformityId")
    Optional<ScrapRecord> findByNonConformityId(@Param("nonConformityId") UUID nonConformityId);

    @Query("SELECT s FROM ScrapRecord s JOIN FETCH s.nonConformity JOIN FETCH s.hp JOIN FETCH s.scrappedByUser WHERE s.hp.id = :hpId ORDER BY s.createdAt ASC")
    List<ScrapRecord> findByHpIdOrderByCreatedAtAsc(@Param("hpId") UUID hpId);

    @Query("SELECT COALESCE(SUM(s.scrapQty), 0) FROM ScrapRecord s WHERE s.hp.id = :hpId")
    BigDecimal sumScrapQtyByHpId(@Param("hpId") UUID hpId);

    @Query("SELECT s FROM ScrapRecord s JOIN FETCH s.nonConformity JOIN FETCH s.hp JOIN FETCH s.scrappedByUser WHERE s.id = :id")
    Optional<ScrapRecord> findByIdWithDetails(@Param("id") UUID id);
}
