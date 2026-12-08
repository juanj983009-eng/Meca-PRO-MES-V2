package com.mecapro.mes.planning.infrastructure;

import com.mecapro.mes.planning.domain.OperationSchedule;
import com.mecapro.mes.planning.domain.OperationScheduleStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface OperationScheduleRepository extends JpaRepository<OperationSchedule, UUID> {

    Optional<OperationSchedule> findByOperationIdAndStatus(UUID operationId, OperationScheduleStatus status);

    default Optional<OperationSchedule> findActiveByOperationId(UUID operationId) {
        return findByOperationIdAndStatus(operationId, OperationScheduleStatus.SCHEDULED);
    }

    @Query("SELECT s FROM OperationSchedule s WHERE s.operation.id = :operationId ORDER BY s.scheduledAt DESC, s.createdAt DESC, s.id DESC")
    List<OperationSchedule> findByOperationIdOrderByScheduledAtDescCreatedAtDescIdDesc(@Param("operationId") UUID operationId);

    @Query("SELECT s FROM OperationSchedule s " +
           "JOIN FETCH s.workstation ws " +
           "JOIN FETCH s.shift sh " +
           "LEFT JOIN FETCH s.scheduledBy " +
           "LEFT JOIN FETCH s.rescheduledBy " +
           "LEFT JOIN FETCH s.cancelledBy " +
           "LEFT JOIN FETCH s.previousSchedule " +
           "WHERE s.operation.id = :operationId " +
           "ORDER BY s.scheduledAt DESC, s.createdAt DESC, s.id DESC")
    List<OperationSchedule> findHistoryWithDetailsByOperationId(@Param("operationId") UUID operationId);

    default List<OperationSchedule> findHistoryByOperationId(UUID operationId) {
        return findByOperationIdOrderByScheduledAtDescCreatedAtDescIdDesc(operationId);
    }

    @Query("SELECT s FROM OperationSchedule s " +
           "JOIN FETCH s.operation op " +
           "JOIN FETCH s.workstation ws " +
           "JOIN FETCH s.shift sh " +
           "WHERE s.workstation.id = :workstationId AND s.status = com.mecapro.mes.planning.domain.OperationScheduleStatus.SCHEDULED " +
           "ORDER BY s.id ASC")
    List<OperationSchedule> findScheduledImpactByWorkstationId(@Param("workstationId") UUID workstationId);

    @Query("SELECT s FROM OperationSchedule s WHERE s.workstation.id = :workstationId AND s.scheduledDate = :scheduledDate AND s.shift.id = :shiftId AND s.status = com.mecapro.mes.planning.domain.OperationScheduleStatus.SCHEDULED ORDER BY s.queuePosition ASC")
    List<OperationSchedule> findActiveQueue(
            @Param("workstationId") UUID workstationId,
            @Param("scheduledDate") LocalDate scheduledDate,
            @Param("shiftId") UUID shiftId
    );

    @Query("SELECT s FROM OperationSchedule s " +
           "JOIN FETCH s.operation op " +
           "JOIN FETCH op.hp hp " +
           "JOIN FETCH hp.workOrder wo " +
           "JOIN FETCH s.workstation ws " +
           "JOIN FETCH s.shift sh " +
           "WHERE s.workstation.id = :workstationId AND s.scheduledDate = :scheduledDate AND s.shift.id = :shiftId AND s.status = com.mecapro.mes.planning.domain.OperationScheduleStatus.SCHEDULED " +
           "ORDER BY s.queuePosition ASC")
    List<OperationSchedule> findActiveQueueWithDetails(
            @Param("workstationId") UUID workstationId,
            @Param("scheduledDate") LocalDate scheduledDate,
            @Param("shiftId") UUID shiftId
    );

    @Query("SELECT s FROM OperationSchedule s " +
           "JOIN FETCH s.operation op " +
           "JOIN FETCH op.hp hp " +
           "JOIN FETCH hp.workOrder wo " +
           "JOIN FETCH s.workstation ws " +
           "JOIN FETCH s.shift sh " +
           "WHERE s.workstation.id = :workstationId " +
           "AND s.status = com.mecapro.mes.planning.domain.OperationScheduleStatus.SCHEDULED " +
           "AND s.scheduledDate <= :maxDate " +
           "AND op.status = com.mecapro.mes.production.domain.OperationStatus.SCHEDULED " +
           "AND hp.status IN (com.mecapro.mes.production.domain.HpStatus.PLANNED, com.mecapro.mes.production.domain.HpStatus.IN_PRODUCTION) " +
           "AND wo.status IN (com.mecapro.mes.production.domain.WorkOrderStatus.CONFIRMED, com.mecapro.mes.production.domain.WorkOrderStatus.IN_PRODUCTION) " +
           "ORDER BY s.scheduledDate ASC, sh.startTime ASC, s.queuePosition ASC, s.id ASC")
    List<OperationSchedule> findExecutableQueueWithDetails(
            @Param("workstationId") UUID workstationId,
            @Param("maxDate") LocalDate maxDate
    );

    List<OperationSchedule> findByWorkstationIdAndScheduledDateAndShiftIdAndStatusOrderByQueuePositionAsc(
            UUID workstationId,
            LocalDate scheduledDate,
            UUID shiftId,
            OperationScheduleStatus status
    );

    @Query("SELECT COALESCE(MAX(s.queuePosition), 0) FROM OperationSchedule s WHERE s.workstation.id = :workstationId AND s.scheduledDate = :scheduledDate AND s.shift.id = :shiftId AND s.status = com.mecapro.mes.planning.domain.OperationScheduleStatus.SCHEDULED")
    Integer findMaxQueuePosition(
            @Param("workstationId") UUID workstationId,
            @Param("scheduledDate") LocalDate scheduledDate,
            @Param("shiftId") UUID shiftId
    );

    boolean existsByOperationIdAndStatus(UUID operationId, OperationScheduleStatus status);

    default boolean existsActiveByOperationId(UUID operationId) {
        return existsByOperationIdAndStatus(operationId, OperationScheduleStatus.SCHEDULED);
    }

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM OperationSchedule s WHERE s.id = :id")
    Optional<OperationSchedule> findByIdForUpdate(@Param("id") UUID id);

    @Query("SELECT s.operation.id FROM OperationSchedule s WHERE s.id = :id")
    Optional<UUID> findOperationIdByScheduleId(@Param("id") UUID id);
}
