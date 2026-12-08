package com.mecapro.mes.downtime.infrastructure;

import com.mecapro.mes.downtime.domain.DowntimeReason;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface DowntimeReasonRepository extends JpaRepository<DowntimeReason, UUID> {

    Optional<DowntimeReason> findByCode(String code);

    List<DowntimeReason> findAllByActiveTrueOrderByNameAsc();
}
