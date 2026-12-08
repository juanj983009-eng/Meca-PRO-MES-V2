package com.mecapro.mes.production.api;

import com.mecapro.mes.production.api.dto.CancelHpRequest;
import com.mecapro.mes.production.api.dto.ChangeHpPriorityRequest;
import com.mecapro.mes.production.api.dto.CreateHpRequest;
import com.mecapro.mes.production.api.dto.HpResponse;
import com.mecapro.mes.production.api.dto.UpdateHpRequest;
import com.mecapro.mes.production.application.HpService;
import com.mecapro.mes.production.application.ProductionAuthorizationService;
import com.mecapro.mes.production.domain.Hp;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@org.springframework.transaction.annotation.Transactional(readOnly = true)
public class HpController {

    private final HpService hpService;
    private final ProductionAuthorizationService authorizationService;

    public HpController(
            HpService hpService,
            ProductionAuthorizationService authorizationService) {
        this.hpService = hpService;
        this.authorizationService = authorizationService;
    }

    @GetMapping("/api/v1/work-orders/{workOrderId}/hps")
    public ResponseEntity<List<HpResponse>> listHpsByWorkOrder(
            @PathVariable("workOrderId") UUID workOrderId,
            Authentication auth) {

        authorizationService.authorizeWorkOrder(auth, workOrderId, "HP_VER");
        List<HpResponse> hps = hpService.findByWorkOrderId(workOrderId).stream()
                .map(HpResponse::from)
                .toList();
        return ResponseEntity.ok(hps);
    }

    @PostMapping("/api/v1/work-orders/{workOrderId}/hps")
    @org.springframework.transaction.annotation.Transactional
    public ResponseEntity<HpResponse> createHp(
            @PathVariable("workOrderId") UUID workOrderId,
            @Valid @RequestBody CreateHpRequest request,
            Authentication auth) {

        authorizationService.authorizeWorkOrder(auth, workOrderId, "HP_CREAR");
        UUID authenticatedUserId = authorizationService.getAuthenticatedUserId(auth);

        Hp created = hpService.createHp(
                workOrderId,
                request.code(),
                request.sequenceInOrder(),
                request.plannedQty(),
                request.unitOfMeasure(),
                request.priority(),
                request.description(),
                authenticatedUserId
        );

        return ResponseEntity.status(HttpStatus.CREATED).body(HpResponse.from(created));
    }

    @GetMapping("/api/v1/hps/{hpId}")
    public ResponseEntity<HpResponse> getHp(
            @PathVariable("hpId") UUID hpId,
            Authentication auth) {

        Hp hp = authorizationService.authorizeHp(auth, hpId, "HP_VER");
        return ResponseEntity.ok(HpResponse.from(hp));
    }

    @PatchMapping("/api/v1/hps/{hpId}")
    @org.springframework.transaction.annotation.Transactional
    public ResponseEntity<HpResponse> updateHp(
            @PathVariable("hpId") UUID hpId,
            @Valid @RequestBody UpdateHpRequest request,
            Authentication auth) {

        authorizationService.authorizeHp(auth, hpId, "HP_EDITAR");
        Hp updated = hpService.updateHp(
                hpId,
                request.plannedQty(),
                request.description()
        );
        return ResponseEntity.ok(HpResponse.from(updated));
    }

    @PostMapping("/api/v1/hps/{hpId}/priority")
    @org.springframework.transaction.annotation.Transactional
    public ResponseEntity<HpResponse> changePriority(
            @PathVariable("hpId") UUID hpId,
            @Valid @RequestBody ChangeHpPriorityRequest request,
            Authentication auth) {

        authorizationService.authorizeHp(auth, hpId, "HP_PRIORIZAR");
        UUID authenticatedUserId = authorizationService.getAuthenticatedUserId(auth);

        Hp updated = hpService.updateHpPriority(
                hpId,
                request.priority(),
                request.reason(),
                authenticatedUserId
        );
        return ResponseEntity.ok(HpResponse.from(updated));
    }

    @PostMapping("/api/v1/hps/{hpId}/cancel")
    @org.springframework.transaction.annotation.Transactional
    public ResponseEntity<HpResponse> cancelHp(
            @PathVariable("hpId") UUID hpId,
            @Valid @RequestBody CancelHpRequest request,
            Authentication auth) {

        authorizationService.authorizeHp(auth, hpId, "HP_CANCELAR");
        UUID authenticatedUserId = authorizationService.getAuthenticatedUserId(auth);

        Hp cancelled = hpService.cancelHp(
                hpId,
                request.reason(),
                authenticatedUserId
        );
        return ResponseEntity.ok(HpResponse.from(cancelled));
    }
}
