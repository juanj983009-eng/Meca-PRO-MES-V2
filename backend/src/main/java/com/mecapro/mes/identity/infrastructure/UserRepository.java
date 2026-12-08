package com.mecapro.mes.identity.infrastructure;

import com.mecapro.mes.identity.domain.User;
import com.mecapro.mes.identity.domain.UserStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface UserRepository extends JpaRepository<User, UUID> {
    Optional<User> findByUsername(String username);
    boolean existsByUsername(String username);
    List<User> findByCompanyId(UUID companyId);

    @EntityGraph(attributePaths = {"roles", "roles.permissions", "scopes", "scopes.company", "scopes.plant", "scopes.area", "scopes.area.plant", "worker"})
    Optional<User> findWithDetailsByUsername(String username);

    @EntityGraph(attributePaths = {"roles", "roles.permissions", "scopes", "scopes.company", "scopes.plant", "scopes.area", "scopes.area.plant", "worker"})
    Optional<User> findWithDetailsById(UUID id);

    @EntityGraph(attributePaths = {"scopes", "scopes.company", "scopes.plant", "scopes.area", "company", "worker"})
    List<User> findByWorkerIsNotNull();

    @EntityGraph(attributePaths = {"scopes", "scopes.company", "scopes.plant", "scopes.area", "company"})
    List<User> findByWorkerId(UUID workerId);

    @EntityGraph(attributePaths = {"worker", "roles", "roles.permissions", "scopes", "scopes.company", "scopes.plant", "scopes.area", "scopes.area.plant"})
    List<User> findByCompanyIdAndStatusAndWorkerIsNotNull(UUID companyId, UserStatus status);
}
