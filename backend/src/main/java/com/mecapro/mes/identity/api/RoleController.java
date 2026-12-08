package com.mecapro.mes.identity.api;

import com.mecapro.mes.identity.api.dto.RoleDto;
import com.mecapro.mes.identity.infrastructure.RoleRepository;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/roles")
public class RoleController {

    private final RoleRepository roleRepository;

    public RoleController(RoleRepository roleRepository) {
        this.roleRepository = roleRepository;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('USUARIO_VER')")
    public ResponseEntity<List<RoleDto>> listRoles() {
        List<RoleDto> roles = roleRepository.findAll(Sort.by(Sort.Direction.ASC, "code")).stream()
                .map(r -> new RoleDto(r.getId(), r.getCode(), r.getName(), r.getDescription()))
                .toList();
        return ResponseEntity.ok(roles);
    }
}
