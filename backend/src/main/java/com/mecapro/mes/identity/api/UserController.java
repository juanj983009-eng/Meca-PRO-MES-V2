package com.mecapro.mes.identity.api;

import com.mecapro.mes.identity.api.dto.AssignScopesRequest;
import com.mecapro.mes.identity.api.dto.CreateUserRequest;
import com.mecapro.mes.identity.api.dto.UpdateUserRolesRequest;
import com.mecapro.mes.identity.api.dto.UpdateUserStatusRequest;
import com.mecapro.mes.identity.api.dto.UserDetailDto;
import com.mecapro.mes.identity.application.UserService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('USUARIO_VER')")
    public ResponseEntity<List<UserDetailDto>> listUsers(Authentication auth) {
        List<UserDetailDto> users = userService.listUsers(auth);
        return ResponseEntity.ok(users);
    }

    @PostMapping
    @PreAuthorize("hasAuthority('USUARIO_GESTIONAR')")
    public ResponseEntity<UserDetailDto> createUser(
            Authentication auth,
            @Valid @RequestBody CreateUserRequest request) {
        UserDetailDto created = userService.createUser(auth, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{id}/roles")
    @PreAuthorize("hasAuthority('USUARIO_GESTIONAR')")
    public ResponseEntity<UserDetailDto> assignRoles(
            Authentication auth,
            @PathVariable("id") UUID id,
            @Valid @RequestBody UpdateUserRolesRequest request) {
        UserDetailDto updated = userService.assignRoles(auth, id, request);
        return ResponseEntity.ok(updated);
    }

    @PostMapping("/{id}/scopes")
    @PreAuthorize("hasAuthority('SCOPE_ADMINISTRAR')")
    public ResponseEntity<UserDetailDto> assignScopes(
            Authentication auth,
            @PathVariable("id") UUID id,
            @Valid @RequestBody AssignScopesRequest request) {
        UserDetailDto updated = userService.assignScopes(auth, id, request);
        return ResponseEntity.ok(updated);
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasAuthority('USUARIO_GESTIONAR')")
    public ResponseEntity<UserDetailDto> updateStatus(
            Authentication auth,
            @PathVariable("id") UUID id,
            @Valid @RequestBody UpdateUserStatusRequest request) {
        UserDetailDto updated = userService.updateStatus(auth, id, request);
        return ResponseEntity.ok(updated);
    }
}
