package com.mecapro.mes.downtime.infrastructure;

import com.mecapro.mes.downtime.domain.DowntimeEvent;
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
public interface DowntimeEventRepository extends JpaRepository<DowntimeEvent, UUID> {

    @Query("SELECT e FROM DowntimeEvent e JOIN FETCH e.reason JOIN FETCH e.startedByUser LEFT JOIN FETCH e.endedByUser WHERE e.operationExecution.id = :operationExecutionId ORDER BY e.startedAt ASC")
    List<DowntimeEvent> findByOperationExecutionIdOrderByStartedAtAsc(@Param("operationExecutionId") UUID operationExecutionId);

    @Query("SELECT e.operationExecution.id FROM DowntimeEvent e WHERE e.id = :id")
    Optional<UUID> findOperationExecutionIdById(@Param("id") UUID id);

    @Query("SELECT e FROM DowntimeEvent e JOIN FETCH e.reason JOIN FETCH e.startedByUser LEFT JOIN FETCH e.endedByUser WHERE e.operationExecution.id = :executionId AND e.endedAt IS NULL")
    Optional<DowntimeEvent> findActiveByExecutionId(@Param("executionId") UUID executionId);

    @Query("SELECT COUNT(e) > 0 FROM DowntimeEvent e WHERE e.operationExecution.id = :executionId AND e.endedAt IS NULL")
    boolean existsActiveByExecutionId(@Param("executionId") UUID executionId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT e FROM DowntimeEvent e WHERE e.id = :id")
    Optional<DowntimeEvent> findByIdForUpdate(@Param("id") UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT e FROM DowntimeEvent e WHERE e.operationExecution.id = :executionId AND e.endedAt IS NULL")
    Optional<DowntimeEvent> findActiveByExecutionIdForUpdate(@Param("executionId") UUID executionId);
}
