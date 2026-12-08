package com.mecapro.mes.warehouse.infrastructure;

import com.mecapro.mes.warehouse.domain.Item;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ItemRepository extends JpaRepository<Item, UUID> {

    Optional<Item> findByCompanyIdAndCode(UUID companyId, String code);

    boolean existsByCompanyIdAndCode(UUID companyId, String code);

    List<Item> findByCompanyId(UUID companyId);

    List<Item> findByCompanyIdAndActiveTrue(UUID companyId);
}
