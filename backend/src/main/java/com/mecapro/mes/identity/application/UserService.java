package com.mecapro.mes.identity.application;

import com.mecapro.mes.audit.application.AuditMetadata;
import com.mecapro.mes.audit.application.AuditService;
import com.mecapro.mes.audit.domain.AuditAction;
import com.mecapro.mes.identity.api.dto.AssignScopesRequest;
import com.mecapro.mes.identity.api.dto.CreateUserRequest;
import com.mecapro.mes.identity.api.dto.ScopeAssignmentItem;
import com.mecapro.mes.identity.api.dto.UpdateUserRolesRequest;
import com.mecapro.mes.identity.api.dto.UpdateUserStatusRequest;
import com.mecapro.mes.identity.api.dto.UserDetailDto;
import com.mecapro.mes.identity.api.dto.UserScopeDto;
import com.mecapro.mes.identity.domain.Role;
import com.mecapro.mes.identity.domain.ScopeType;
import com.mecapro.mes.identity.domain.User;
import com.mecapro.mes.identity.domain.UserScope;
import com.mecapro.mes.identity.domain.UserStatus;
import com.mecapro.mes.identity.domain.Worker;
import com.mecapro.mes.identity.infrastructure.RoleRepository;
import com.mecapro.mes.identity.infrastructure.UserRepository;
import com.mecapro.mes.identity.infrastructure.WorkerRepository;
import com.mecapro.mes.organization.domain.Area;
import com.mecapro.mes.organization.domain.Company;
import com.mecapro.mes.organization.domain.Plant;
import com.mecapro.mes.organization.infrastructure.AreaRepository;
import com.mecapro.mes.organization.infrastructure.CompanyRepository;
import com.mecapro.mes.organization.infrastructure.PlantRepository;
import com.mecapro.mes.resources.domain.ResourceDomainException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;

@Service
@Transactional
public class UserService {

    private final UserRepository userRepository;
    private final CompanyRepository companyRepository;
    private final WorkerRepository workerRepository;
    private final RoleRepository roleRepository;
    private final PlantRepository plantRepository;
    private final AreaRepository areaRepository;
    private final PasswordEncoder passwordEncoder;
    private final IdentityAuthorizationService identityAuthorizationService;
    private final WorkerService workerService;
    private final AuditService auditService;

    public UserService(
            UserRepository userRepository,
            CompanyRepository companyRepository,
            WorkerRepository workerRepository,
            RoleRepository roleRepository,
            PlantRepository plantRepository,
            AreaRepository areaRepository,
            PasswordEncoder passwordEncoder,
            IdentityAuthorizationService identityAuthorizationService,
            WorkerService workerService,
            AuditService auditService) {
        this.userRepository = userRepository;
        this.companyRepository = companyRepository;
        this.workerRepository = workerRepository;
        this.roleRepository = roleRepository;
        this.plantRepository = plantRepository;
        this.areaRepository = areaRepository;
        this.passwordEncoder = passwordEncoder;
        this.identityAuthorizationService = identityAuthorizationService;
        this.workerService = workerService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<UserDetailDto> listUsers(Authentication auth) {
        return userRepository.findAll().stream()
            .filter(u -> identityAuthorizationService.isUserVisibleToActor(auth, u))
            .map(this::toDetailDto)
            .toList();
    }

    public UserDetailDto createUser(Authentication auth, CreateUserRequest request) {
        identityAuthorizationService.assertCanCreateUser(
            auth, request.companyId(), request.roleCodes(), request.scopes()
        );

        Company company = companyRepository.findById(request.companyId())
            .orElseThrow(() -> new NoSuchElementException("Company not found: " + request.companyId()));

        if (userRepository.existsByUsername(request.username())) {
            throw new ResourceDomainException("Username already exists: " + request.username());
        }

        Worker worker = null;
        if (request.workerId() != null) {
            worker = workerRepository.findById(request.workerId())
                .orElseThrow(() -> new NoSuchElementException("Worker not found: " + request.workerId()));
            if (!worker.getCompany().getId().equals(company.getId())) {
                throw new ResourceDomainException("Worker does not belong to company: " + company.getId());
            }
            if (!workerService.isWorkerVisibleToActor(auth, worker)) {
                throw new AccessDeniedException("Access denied: worker " + request.workerId() + " is out of actor scope");
            }
        }

        List<Role> resolvedRoles = List.of();
        List<String> assignedRoleCodes = new ArrayList<>();
        if (request.roleCodes() != null && !request.roleCodes().isEmpty()) {
            resolvedRoles = roleRepository.findByCodeIn(request.roleCodes());
            if (resolvedRoles.size() != request.roleCodes().stream().distinct().count()) {
                throw new ResourceDomainException("One or more roleCodes do not exist");
            }
            resolvedRoles.forEach(r -> assignedRoleCodes.add(r.getCode()));
        }

        Instant now = Instant.now();
        User user = new User(
            UUID.randomUUID(),
            company,
            worker,
            request.username(),
            passwordEncoder.encode(request.password()),
            request.status() != null ? request.status() : UserStatus.ACTIVE,
            now,
            now
        );
        resolvedRoles.forEach(user::addRole);

        List<String> scopeSummaries = request.scopes() != null && !request.scopes().isEmpty()
            ? applyScopes(user, request.scopes(), now)
            : List.of();

        User saved = userRepository.save(user);
        AppUserDetails actor = identityAuthorizationService.requireActor(auth);
        auditService.record(
            saved.getCompany().getId(),
            null,
            actor.getId(),
            actor.getUsername(),
            AuditAction.USER_CREATED,
            "USER",
            saved.getId(),
            AuditMetadata.forUserCreated(saved.getUsername(), assignedRoleCodes)
        );
        if (!scopeSummaries.isEmpty()) {
            auditService.record(
                saved.getCompany().getId(),
                null,
                actor.getId(),
                actor.getUsername(),
                AuditAction.USER_SCOPES_UPDATED,
                "USER",
                saved.getId(),
                AuditMetadata.forUserScopesUpdated(saved.getUsername(), scopeSummaries)
            );
        }
        return toDetailDto(saved);
    }

    public UserDetailDto assignRoles(Authentication auth, UUID userId, UpdateUserRolesRequest request) {
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new NoSuchElementException("User not found: " + userId));

        identityAuthorizationService.assertCanAssignRoles(auth, user, request.roleCodes());

        List<Role> roles = request.roleCodes().isEmpty()
            ? List.of()
            : roleRepository.findByCodeIn(request.roleCodes());
        if (roles.size() != request.roleCodes().stream().distinct().count()) {
            throw new ResourceDomainException("One or more roleCodes do not exist");
        }

        user.getRoles().clear();
        roles.forEach(user::addRole);

        User saved = userRepository.save(user);
        AppUserDetails actor = identityAuthorizationService.requireActor(auth);
        auditService.record(
            saved.getCompany().getId(),
            null,
            actor.getId(),
            actor.getUsername(),
            AuditAction.USER_ROLES_UPDATED,
            "USER",
            saved.getId(),
            AuditMetadata.forUserRolesUpdated(saved.getUsername(), roles.stream().map(Role::getCode).toList())
        );
        return toDetailDto(saved);
    }

    public UserDetailDto assignScopes(Authentication auth, UUID userId, AssignScopesRequest request) {
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new NoSuchElementException("User not found: " + userId));

        identityAuthorizationService.assertCanAssignScopes(auth, user, request.scopes());

        user.getScopes().clear();
        userRepository.flush();

        Instant now = Instant.now();
        List<String> scopeSummaries = applyScopes(user, request.scopes(), now);

        User saved = userRepository.save(user);
        AppUserDetails actor = identityAuthorizationService.requireActor(auth);
        auditService.record(
            saved.getCompany().getId(),
            null,
            actor.getId(),
            actor.getUsername(),
            AuditAction.USER_SCOPES_UPDATED,
            "USER",
            saved.getId(),
            AuditMetadata.forUserScopesUpdated(saved.getUsername(), scopeSummaries)
        );
        return toDetailDto(saved);
    }

    private List<String> applyScopes(User user, List<ScopeAssignmentItem> items, Instant now) {
        List<String> scopeSummaries = new ArrayList<>();
        for (ScopeAssignmentItem item : items) {
            if (item.scopeType() == ScopeType.COMPANY) {
                Company company = companyRepository.findById(item.companyId())
                    .orElseThrow(() -> new NoSuchElementException("Company not found for scope: " + item.companyId()));
                user.addScope(UserScope.ofCompany(user, company, now));
                scopeSummaries.add("COMPANY:" + company.getCode());
            } else if (item.scopeType() == ScopeType.PLANT) {
                Plant plant = plantRepository.findById(item.plantId())
                    .orElseThrow(() -> new NoSuchElementException("Plant not found for scope: " + item.plantId()));
                user.addScope(UserScope.ofPlant(user, plant, now));
                scopeSummaries.add("PLANT:" + plant.getCode());
            } else if (item.scopeType() == ScopeType.AREA) {
                Area area = areaRepository.findById(item.areaId())
                    .orElseThrow(() -> new NoSuchElementException("Area not found for scope: " + item.areaId()));
                user.addScope(UserScope.ofArea(user, area, now));
                scopeSummaries.add("AREA:" + area.getCode());
            }
        }
        return scopeSummaries;
    }

    public UserDetailDto updateStatus(Authentication auth, UUID userId, UpdateUserStatusRequest request) {
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new NoSuchElementException("User not found: " + userId));

        identityAuthorizationService.assertCanManageUser(auth, user);
        user.setStatus(request.status());
        user.setUpdatedAt(Instant.now());

        User saved = userRepository.save(user);
        AppUserDetails actor = identityAuthorizationService.requireActor(auth);
        auditService.record(
            saved.getCompany().getId(),
            null,
            actor.getId(),
            actor.getUsername(),
            AuditAction.USER_STATUS_UPDATED,
            "USER",
            saved.getId(),
            AuditMetadata.forUserStatusUpdated(saved.getUsername(), saved.getStatus().name())
        );
        return toDetailDto(saved);
    }

    private UserDetailDto toDetailDto(User u) {
        List<String> roleCodes = u.getRoles().stream()
            .map(Role::getCode)
            .toList();

        List<UserScopeDto> scopeDtos = u.getScopes().stream()
            .map(s -> new UserScopeDto(
                s.getId(),
                s.getScopeType(),
                s.getCompany() != null ? s.getCompany().getId() : null,
                s.getPlant() != null ? s.getPlant().getId() : null,
                s.getArea() != null ? s.getArea().getId() : null
            ))
            .toList();

        return new UserDetailDto(
            u.getId(),
            u.getCompany().getId(),
            u.getWorker() != null ? u.getWorker().getId() : null,
            u.getUsername(),
            u.getStatus(),
            roleCodes,
            scopeDtos
        );
    }
}
