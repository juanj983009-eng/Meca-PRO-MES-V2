package com.mecapro.mes.production.infrastructure;

import com.mecapro.mes.production.domain.Operation;
import com.mecapro.mes.production.domain.OperationStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface OperationRepository extends JpaRepository<Operation, UUID> {

    List<Operation> findByHpIdOrderBySequenceNoAsc(UUID hpId);

    Optional<Operation> findByHpIdAndCode(UUID hpId, String code);

    Optional<Operation> findByHpIdAndSequenceNo(UUID hpId, Integer sequenceNo);

    List<Operation> findByHpIdAndStatus(UUID hpId, OperationStatus status);

    Optional<Operation> findByReworkCycleId(UUID reworkCycleId);

    boolean existsByHpIdAndCode(UUID hpId, String code);

    boolean existsByHpIdAndSequenceNo(UUID hpId, Integer sequenceNo);

    @Query("SELECT op FROM Operation op WHERE op.hp.id = :hpId AND op.status != com.mecapro.mes.production.domain.OperationStatus.CANCELLED ORDER BY op.sequenceNo ASC")
    List<Operation> findActiveByHpIdOrderBySequenceNoAsc(@Param("hpId") UUID hpId);

    @Query("SELECT COUNT(op) FROM Operation op WHERE op.hp.id = :hpId AND op.status != com.mecapro.mes.production.domain.OperationStatus.CANCELLED")
    long countActiveByHpId(@Param("hpId") UUID hpId);

    @Query("SELECT op FROM Operation op LEFT JOIN FETCH op.requiredCapabilities WHERE op.id = :id")
    Optional<Operation> findByIdWithCapabilities(@Param("id") UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT op FROM Operation op WHERE op.id = :id")
    Optional<Operation> findByIdForUpdate(@Param("id") UUID id);

    @Query("SELECT op FROM Operation op " +
           "JOIN FETCH op.hp hp " +
           "JOIN FETCH hp.workOrder wo " +
           "WHERE wo.plant.id = :plantId AND op.status = com.mecapro.mes.production.domain.OperationStatus.READY " +
           "ORDER BY CASE hp.priority " +
           "  WHEN com.mecapro.mes.production.domain.HpPriority.CRITICAL THEN 1 " +
           "  WHEN com.mecapro.mes.production.domain.HpPriority.HIGH THEN 2 " +
           "  WHEN com.mecapro.mes.production.domain.HpPriority.NORMAL THEN 3 " +
           "  WHEN com.mecapro.mes.production.domain.HpPriority.LOW THEN 4 " +
           "  ELSE 5 END ASC, " +
           "wo.requiredDate ASC, hp.code ASC, op.sequenceNo ASC, op.id ASC")
    List<Operation> findReadyByPlantId(@Param("plantId") UUID plantId);
}
