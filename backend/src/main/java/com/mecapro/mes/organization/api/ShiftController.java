package com.mecapro.mes.organization.api;

import com.mecapro.mes.organization.api.dto.CreateShiftRequest;
import com.mecapro.mes.organization.api.dto.ShiftDto;
import com.mecapro.mes.organization.api.dto.UpdateShiftStatusRequest;
import com.mecapro.mes.organization.application.ShiftService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/shifts")
public class ShiftController {

    private final ShiftService shiftService;

    public ShiftController(ShiftService shiftService) {
        this.shiftService = shiftService;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('PLANTA_VER')")
    public ResponseEntity<List<ShiftDto>> listShifts(
            @RequestParam(name = "companyId", required = false) UUID companyId,
            Authentication auth) {
        return ResponseEntity.ok(shiftService.listShifts(auth, companyId));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('PLANTA_GESTIONAR')")
    public ResponseEntity<ShiftDto> createShift(
            @Valid @RequestBody CreateShiftRequest request,
            Authentication auth) {
        return ResponseEntity.status(HttpStatus.CREATED).body(shiftService.createShift(auth, request));
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasAuthority('PLANTA_GESTIONAR')")
    public ResponseEntity<ShiftDto> updateStatus(
            @PathVariable("id") UUID id,
            @Valid @RequestBody UpdateShiftStatusRequest request,
            Authentication auth) {
        return ResponseEntity.ok(shiftService.updateStatus(auth, id, request));
    }
}
