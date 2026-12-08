package com.mecapro.mes.sig.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface SigRiskAssessmentItemJpaRepository extends JpaRepository<SigRiskAssessmentItemJpaEntity, UUID> {

    List<SigRiskAssessmentItemJpaEntity> findByAssessmentIdOrderBySequenceNoAsc(UUID assessmentId);

    Optional<SigRiskAssessmentItemJpaEntity> findByAssessmentIdAndSequenceNo(UUID assessmentId, int sequenceNo);
}
