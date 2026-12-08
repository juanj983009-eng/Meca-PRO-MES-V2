package com.mecapro.mes.quality.infrastructure;

import com.mecapro.mes.quality.domain.QualityMeasurement;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface QualityMeasurementRepository extends JpaRepository<QualityMeasurement, UUID> {

    @Query("SELECT m FROM QualityMeasurement m WHERE m.inspection.id = :inspectionId ORDER BY m.createdAt ASC")
    List<QualityMeasurement> findByInspectionIdOrderByCreatedAtAsc(@Param("inspectionId") UUID inspectionId);
}
