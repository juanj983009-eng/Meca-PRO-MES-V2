package com.mecapro.mes.identity.application;

import com.mecapro.mes.identity.api.dto.UserScopeDto;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.io.Serializable;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public class AppUserDetails implements UserDetails, Serializable {

    private final UUID id;
    private final String username;
    private final String password;
    private final boolean enabled;
    private final String workerName;
    private final Set<String> roles;
    private final Set<String> permissions;
    private final List<UserScopeDto> scopes;
    private final Collection<? extends GrantedAuthority> authorities;

    public AppUserDetails(
            UUID id,
            String username,
            String password,
            boolean enabled,
            String workerName,
            Set<String> roles,
            Set<String> permissions,
            List<UserScopeDto> scopes,
            Collection<? extends GrantedAuthority> authorities) {
        this.id = id;
        this.username = username;
        this.password = password;
        this.enabled = enabled;
        this.workerName = workerName;
        this.roles = roles != null ? Collections.unmodifiableSet(roles) : Collections.emptySet();
        this.permissions = permissions != null ? Collections.unmodifiableSet(permissions) : Collections.emptySet();
        this.scopes = scopes != null ? Collections.unmodifiableList(scopes) : Collections.emptyList();
        this.authorities = authorities != null ? Collections.unmodifiableCollection(authorities) : Collections.emptyList();
    }

    public UUID getId() {
        return id;
    }

    public String getWorkerName() {
        return workerName;
    }

    public Set<String> getRoles() {
        return roles;
    }

    public Set<String> getPermissions() {
        return permissions;
    }

    public List<UserScopeDto> getScopes() {
        return scopes;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return authorities;
    }

    @Override
    public String getPassword() {
        return password;
    }

    @Override
    public String getUsername() {
        return username;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return enabled;
    }
}
