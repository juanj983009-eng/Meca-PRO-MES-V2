package com.mecapro.mes.identity.application;

import com.mecapro.mes.identity.api.dto.UserScopeDto;
import com.mecapro.mes.identity.domain.Role;
import com.mecapro.mes.identity.domain.User;
import com.mecapro.mes.identity.domain.UserScope;
import com.mecapro.mes.identity.domain.UserStatus;
import com.mecapro.mes.identity.infrastructure.UserRepository;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
public class CustomUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;

    public CustomUserDetailsService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        User user = userRepository.findWithDetailsByUsername(username)
            .orElseThrow(() -> new UsernameNotFoundException("User not found: " + username));
        return toActiveAppUserDetails(user);
    }

    @Transactional(readOnly = true)
    public AppUserDetails loadActiveUserById(UUID userId) throws UsernameNotFoundException {
        User user = userRepository.findWithDetailsById(userId)
            .orElseThrow(() -> new UsernameNotFoundException("User not found: " + userId));
        return toActiveAppUserDetails(user);
    }

    private AppUserDetails toActiveAppUserDetails(User user) {
        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new DisabledException("User account is not active: " + user.getUsername());
        }

        Set<GrantedAuthority> authorities = new HashSet<>();
        Set<String> roleCodes = new HashSet<>();
        Set<String> permissionCodes = new HashSet<>();

        if (user.getRoles() != null) {
            for (Role role : user.getRoles()) {
                roleCodes.add(role.getCode());
                authorities.add(new SimpleGrantedAuthority("ROLE_" + role.getCode()));
                if (role.getPermissions() != null) {
                    for (var perm : role.getPermissions()) {
                        permissionCodes.add(perm.getCode());
                        authorities.add(new SimpleGrantedAuthority(perm.getCode()));
                    }
                }
            }
        }

        List<UserScopeDto> scopeDtos = new ArrayList<>();
        if (user.getScopes() != null) {
            for (UserScope scope : user.getScopes()) {
                scopeDtos.add(new UserScopeDto(
                    scope.getId(),
                    scope.getScopeType(),
                    scope.getCompany() != null ? scope.getCompany().getId() : null,
                    scope.getPlant() != null ? scope.getPlant().getId() : null,
                    scope.getArea() != null ? scope.getArea().getId() : null
                ));
            }
        }

        String workerName = null;
        if (user.getWorker() != null) {
            workerName = user.getWorker().getFirstName() + " " + user.getWorker().getLastName();
        }

        return new AppUserDetails(
            user.getId(),
            user.getUsername(),
            user.getPasswordHash(),
            true,
            workerName,
            roleCodes,
            permissionCodes,
            scopeDtos,
            authorities
        );
    }
}
