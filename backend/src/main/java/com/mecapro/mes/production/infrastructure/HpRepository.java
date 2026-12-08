package com.mecapro.mes.production.infrastructure;

import com.mecapro.mes.production.domain.Hp;
import com.mecapro.mes.production.domain.HpStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface HpRepository extends JpaRepository<Hp, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT hp FROM Hp hp WHERE hp.id = :id")
    Optional<Hp> findByIdForUpdate(@Param("id") UUID id);

    List<Hp> findByWorkOrderIdOrderBySequenceInOrderAsc(UUID workOrderId);

    Optional<Hp> findByWorkOrderIdAndCode(UUID workOrderId, String code);

    Optional<Hp> findByWorkOrderIdAndSequenceInOrder(UUID workOrderId, Integer sequenceInOrder);

    List<Hp> findByWorkOrderIdAndStatus(UUID workOrderId, HpStatus status);

    long countByWorkOrderId(UUID workOrderId);

    boolean existsByWorkOrderIdAndCode(UUID workOrderId, String code);

    boolean existsByWorkOrderIdAndSequenceInOrder(UUID workOrderId, Integer sequenceInOrder);

    @Query("SELECT COALESCE(SUM(hp.plannedQty), 0) FROM Hp hp WHERE hp.workOrder.id = :workOrderId AND hp.status != com.mecapro.mes.production.domain.HpStatus.CANCELLED")
    BigDecimal sumActivePlannedQtyByWorkOrderId(@Param("workOrderId") UUID workOrderId);

    @Query("SELECT COALESCE(SUM(hp.plannedQty), 0) FROM Hp hp WHERE hp.workOrder.id = :workOrderId AND hp.status != com.mecapro.mes.production.domain.HpStatus.CANCELLED AND hp.id != :excludeHpId")
    BigDecimal sumActivePlannedQtyByWorkOrderIdExcludingHp(@Param("workOrderId") UUID workOrderId, @Param("excludeHpId") UUID excludeHpId);

    @Query("SELECT hp FROM Hp hp WHERE hp.workOrder.id = :workOrderId AND hp.status != com.mecapro.mes.production.domain.HpStatus.CANCELLED ORDER BY hp.sequenceInOrder ASC")
    List<Hp> findActiveByWorkOrderIdOrderBySequenceInOrderAsc(@Param("workOrderId") UUID workOrderId);

    @Query("SELECT COUNT(hp) FROM Hp hp WHERE hp.workOrder.id = :workOrderId AND hp.status != com.mecapro.mes.production.domain.HpStatus.CANCELLED")
    long countActiveByWorkOrderId(@Param("workOrderId") UUID workOrderId);

    @Query("SELECT hp FROM Hp hp JOIN FETCH hp.workOrder wo JOIN FETCH wo.plant p WHERE (:plantId IS NULL OR p.id = :plantId) AND hp.status = com.mecapro.mes.production.domain.HpStatus.PRODUCTION_COMPLETED ORDER BY hp.updatedAt DESC")
    List<Hp> findProductionCompletedByPlantId(@Param("plantId") UUID plantId);
}
