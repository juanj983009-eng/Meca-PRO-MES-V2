package com.mecapro.mes.production.api;

import com.mecapro.mes.production.api.dto.CancelOperationRequest;
import com.mecapro.mes.production.api.dto.CreateOperationRequest;
import com.mecapro.mes.production.api.dto.OperationResponse;
import com.mecapro.mes.production.api.dto.UpdateOperationRequest;
import com.mecapro.mes.production.application.OperationService;
import com.mecapro.mes.production.application.ProductionAuthorizationService;
import com.mecapro.mes.production.domain.Operation;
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
public class OperationController {

    private final OperationService operationService;
    private final ProductionAuthorizationService authorizationService;

    public OperationController(
            OperationService operationService,
            ProductionAuthorizationService authorizationService) {
        this.operationService = operationService;
        this.authorizationService = authorizationService;
    }

    @GetMapping("/api/v1/hps/{hpId}/operations")
    public ResponseEntity<List<OperationResponse>> listOperationsByHp(
            @PathVariable("hpId") UUID hpId,
            Authentication auth) {

        authorizationService.authorizeHp(auth, hpId, "OPERACION_VER");
        List<OperationResponse> operations = operationService.findByHpId(hpId).stream()
                .map(OperationResponse::from)
                .toList();
        return ResponseEntity.ok(operations);
    }

    @PostMapping("/api/v1/hps/{hpId}/operations")
    @org.springframework.transaction.annotation.Transactional
    public ResponseEntity<OperationResponse> addOperation(
            @PathVariable("hpId") UUID hpId,
            @Valid @RequestBody CreateOperationRequest request,
            Authentication auth) {

        authorizationService.authorizeHp(auth, hpId, "OPERACION_CREAR");
        UUID authenticatedUserId = authorizationService.getAuthenticatedUserId(auth);

        Operation created = operationService.addOperation(
                hpId,
                request.sequenceNo(),
                request.code(),
                request.operationType(),
                request.description(),
                request.estimatedDurationMinutes(),
                request.requiredCapabilityIds(),
                authenticatedUserId
        );

        return ResponseEntity.status(HttpStatus.CREATED).body(OperationResponse.from(created));
    }

    @GetMapping("/api/v1/operations/{operationId}")
    public ResponseEntity<OperationResponse> getOperation(
            @PathVariable("operationId") UUID operationId,
            Authentication auth) {

        Operation op = authorizationService.authorizeOperation(auth, operationId, "OPERACION_VER");
        return ResponseEntity.ok(OperationResponse.from(op));
    }

    @PatchMapping("/api/v1/operations/{operationId}")
    @org.springframework.transaction.annotation.Transactional
    public ResponseEntity<OperationResponse> updateOperation(
            @PathVariable("operationId") UUID operationId,
            @Valid @RequestBody UpdateOperationRequest request,
            Authentication auth) {

        authorizationService.authorizeOperation(auth, operationId, "OPERACION_EDITAR");
        Operation updated = operationService.updateOperation(
                operationId,
                request.description(),
                request.estimatedDurationMinutes(),
                request.requiredCapabilityIds()
        );
        return ResponseEntity.ok(OperationResponse.from(updated));
    }

    @PostMapping("/api/v1/operations/{operationId}/cancel")
    @org.springframework.transaction.annotation.Transactional
    public ResponseEntity<OperationResponse> cancelOperation(
            @PathVariable("operationId") UUID operationId,
            @Valid @RequestBody CancelOperationRequest request,
            Authentication auth) {

        authorizationService.authorizeOperation(auth, operationId, "OPERACION_CANCELAR");
        UUID authenticatedUserId = authorizationService.getAuthenticatedUserId(auth);

        Operation cancelled = operationService.cancelOperation(
                operationId,
                request.reason(),
                authenticatedUserId
        );
        return ResponseEntity.ok(OperationResponse.from(cancelled));
    }
}
