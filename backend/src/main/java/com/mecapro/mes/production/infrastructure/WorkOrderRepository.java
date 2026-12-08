package com.mecapro.mes.production.infrastructure;

import com.mecapro.mes.production.domain.WorkOrder;
import com.mecapro.mes.production.domain.WorkOrderStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface WorkOrderRepository extends JpaRepository<WorkOrder, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT wo FROM WorkOrder wo WHERE wo.id = :id")
    Optional<WorkOrder> findByIdForUpdate(@Param("id") UUID id);

    Optional<WorkOrder> findByCompanyIdAndCode(UUID companyId, String code);

    List<WorkOrder> findByPlantIdAndStatus(UUID plantId, WorkOrderStatus status);

    List<WorkOrder> findByPlantId(UUID plantId);

    List<WorkOrder> findByPlantIdIn(Collection<UUID> plantIds);

    List<WorkOrder> findByPlantIdInAndStatus(Collection<UUID> plantIds, WorkOrderStatus status);

    List<WorkOrder> findByCompanyId(UUID companyId);

    boolean existsByCompanyIdAndCode(UUID companyId, String code);
}
