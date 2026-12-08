package com.mecapro.mes.execution.infrastructure;

import com.mecapro.mes.execution.domain.OperationExecution;
import com.mecapro.mes.execution.domain.OperationExecutionStatus;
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
public interface OperationExecutionRepository extends JpaRepository<OperationExecution, UUID> {

    Optional<OperationExecution> findByOperationScheduleId(UUID scheduleId);

    Optional<OperationExecution> findByOperationIdAndStatus(UUID operationId, OperationExecutionStatus status);

    Optional<OperationExecution> findTopByOperationIdAndStatusOrderByCompletedAtDesc(UUID operationId, OperationExecutionStatus status);

    @Query("SELECT e FROM OperationExecution e JOIN e.operation op WHERE op.hp.id = :hpId AND e.status = :status ORDER BY e.completedAt DESC, e.createdAt DESC")
    List<OperationExecution> findCompletedByHpIdOrderByCompletedAtDesc(@Param("hpId") UUID hpId, @Param("status") OperationExecutionStatus status);

    Optional<OperationExecution> findByWorkstationIdAndStatus(UUID workstationId, OperationExecutionStatus status);

    Optional<OperationExecution> findByDeviceIdAndStatus(UUID deviceId, OperationExecutionStatus status);

    boolean existsByMachineIdAndStatus(UUID machineId, OperationExecutionStatus status);

    boolean existsByDeviceIdAndStatus(UUID deviceId, OperationExecutionStatus status);

    boolean existsByWorkerIdAndStatus(UUID workerId, OperationExecutionStatus status);

    boolean existsByWorkstationIdAndStatus(UUID workstationId, OperationExecutionStatus status);

    default Optional<OperationExecution> findActiveByOperationId(UUID operationId) {
        return findByOperationIdAndStatus(operationId, OperationExecutionStatus.IN_PROGRESS);
    }

    default Optional<OperationExecution> findActiveByWorkstationId(UUID workstationId) {
        return findByWorkstationIdAndStatus(workstationId, OperationExecutionStatus.IN_PROGRESS);
    }

    default boolean existsActiveByWorkstationId(UUID workstationId) {
        return existsByWorkstationIdAndStatus(workstationId, OperationExecutionStatus.IN_PROGRESS);
    }

    default Optional<OperationExecution> findActiveByDeviceId(UUID deviceId) {
        return findByDeviceIdAndStatus(deviceId, OperationExecutionStatus.IN_PROGRESS);
    }

    default boolean existsActiveByMachineId(UUID machineId) {
        return existsByMachineIdAndStatus(machineId, OperationExecutionStatus.IN_PROGRESS);
    }

    default boolean existsActiveByDeviceId(UUID deviceId) {
        return existsByDeviceIdAndStatus(deviceId, OperationExecutionStatus.IN_PROGRESS);
    }

    default boolean existsActiveByWorkerId(UUID workerId) {
        return existsByWorkerIdAndStatus(workerId, OperationExecutionStatus.IN_PROGRESS);
    }

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT e FROM OperationExecution e WHERE e.id = :id")
    Optional<OperationExecution> findByIdForUpdate(@Param("id") UUID id);
}
