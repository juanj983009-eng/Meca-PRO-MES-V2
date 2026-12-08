package com.mecapro.mes.error;
import java.net.URI;
import java.util.List;
import org.springframework.http.*;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.context.request.WebRequest;
@RestControllerAdvice
public class GlobalExceptionHandler {
    private final ApiProblemFactory factory = new ApiProblemFactory();
    @ExceptionHandler(MethodArgumentNotValidException.class)
    ProblemDetail validation(MethodArgumentNotValidException ex, WebRequest request) {
        ProblemDetail p=factory.create(HttpStatus.BAD_REQUEST, ProblemCode.VALIDATION_ERROR,"Validation failed",URI.create(request.getDescription(false).replace("uri=", "")));
        p.setProperty("fieldErrors", ex.getBindingResult().getFieldErrors().stream().map(e->new FieldErrorResponse(e.getField(),e.getCode(),e.getDefaultMessage())).toList()); return p;
    }
    @ExceptionHandler(org.springframework.web.server.ResponseStatusException.class)
    ProblemDetail status(org.springframework.web.server.ResponseStatusException ex, WebRequest r) { return factory.create(ex.getStatusCode(), ProblemCode.CONFLICT,"Conflict",URI.create(r.getDescription(false).replace("uri=", ""))); }
    @ExceptionHandler(com.mecapro.mes.resources.domain.TransferImpactChangedException.class)
    ProblemDetail transferImpactChanged(com.mecapro.mes.resources.domain.TransferImpactChangedException ex, WebRequest r) {
        return factory.create(HttpStatus.CONFLICT, ProblemCode.IMPACT_CHANGED, ex.getMessage(), URI.create(r.getDescription(false).replace("uri=", "")));
    }
    @ExceptionHandler(com.mecapro.mes.resources.domain.ResourceDomainException.class)
    ProblemDetail resourceConflict(com.mecapro.mes.resources.domain.ResourceDomainException ex, WebRequest r) {
        return factory.create(HttpStatus.CONFLICT, ProblemCode.CONFLICT, ex.getMessage(), URI.create(r.getDescription(false).replace("uri=", "")));
    }
    @ExceptionHandler(com.mecapro.mes.production.domain.exception.ProductionDomainException.class)
    ProblemDetail productionConflict(com.mecapro.mes.production.domain.exception.ProductionDomainException ex, WebRequest r) {
        return factory.create(HttpStatus.CONFLICT, ProblemCode.CONFLICT, ex.getMessage(), URI.create(r.getDescription(false).replace("uri=", "")));
    }
    @ExceptionHandler(com.mecapro.mes.execution.domain.exception.ExecutionDomainException.class)
    ProblemDetail executionDomain(com.mecapro.mes.execution.domain.exception.ExecutionDomainException ex, WebRequest r) {
        HttpStatus status = HttpStatus.CONFLICT;
        if (ex instanceof com.mecapro.mes.execution.domain.exception.InvalidProcessedQuantityException
                || ex instanceof com.mecapro.mes.execution.domain.exception.ExecutionTooEarlyException
                || ex instanceof com.mecapro.mes.execution.domain.exception.DeviceNotConfiguredException
                || ex instanceof com.mecapro.mes.execution.domain.exception.DeviceInactiveException
                || ex instanceof com.mecapro.mes.execution.domain.exception.WorkstationMismatchException
                || ex instanceof com.mecapro.mes.execution.domain.exception.WorkstationNotActiveException
                || ex instanceof com.mecapro.mes.execution.domain.exception.MachineNotAvailableException
                || ex instanceof com.mecapro.mes.execution.domain.exception.MachineRequiredException
                || ex instanceof com.mecapro.mes.execution.domain.exception.ExecutionIncompatibleResourceException
                || ex instanceof com.mecapro.mes.execution.domain.exception.OperatorWorkerNotFoundException
                || ex instanceof com.mecapro.mes.downtime.domain.exception.DowntimeReasonNotActiveException) {
            status = HttpStatus.UNPROCESSABLE_ENTITY;
        }
        return factory.create(status, ProblemCode.CONFLICT, ex.getMessage(), URI.create(r.getDescription(false).replace("uri=", "")));
    }
    @ExceptionHandler(com.mecapro.mes.planning.domain.exception.InvalidPlanningStateException.class)
    ProblemDetail invalidPlanningState(com.mecapro.mes.planning.domain.exception.InvalidPlanningStateException ex, WebRequest r) {
        return factory.create(HttpStatus.CONFLICT, ProblemCode.INVALID_STATE_TRANSITION, ex.getMessage(), URI.create(r.getDescription(false).replace("uri=", "")));
    }
    @ExceptionHandler(com.mecapro.mes.planning.domain.exception.ConcurrentMutationException.class)
    ProblemDetail concurrentMutation(com.mecapro.mes.planning.domain.exception.ConcurrentMutationException ex, WebRequest r) {
        return factory.create(HttpStatus.CONFLICT, ProblemCode.CONCURRENT_MUTATION, ex.getMessage(), URI.create(r.getDescription(false).replace("uri=", "")));
    }
    @ExceptionHandler(com.mecapro.mes.planning.domain.exception.PlanningOrganizationalConsistencyException.class)
    ProblemDetail planningOrgConsistency(com.mecapro.mes.planning.domain.exception.PlanningOrganizationalConsistencyException ex, WebRequest r) {
        return factory.create(HttpStatus.UNPROCESSABLE_ENTITY, ProblemCode.ORGANIZATIONAL_INCONSISTENCY, ex.getMessage(), URI.create(r.getDescription(false).replace("uri=", "")));
    }
    @ExceptionHandler(com.mecapro.mes.planning.domain.exception.InvalidPlanningDateException.class)
    ProblemDetail invalidPlanningDate(com.mecapro.mes.planning.domain.exception.InvalidPlanningDateException ex, WebRequest r) {
        return factory.create(HttpStatus.UNPROCESSABLE_ENTITY, ProblemCode.INVALID_PLANNING_DATE, ex.getMessage(), URI.create(r.getDescription(false).replace("uri=", "")));
    }
    @ExceptionHandler(com.mecapro.mes.planning.domain.exception.InvalidQueuePositionException.class)
    ProblemDetail invalidQueuePosition(com.mecapro.mes.planning.domain.exception.InvalidQueuePositionException ex, WebRequest r) {
        return factory.create(HttpStatus.UNPROCESSABLE_ENTITY, ProblemCode.INVALID_QUEUE_POSITION, ex.getMessage(), URI.create(r.getDescription(false).replace("uri=", "")));
    }
    @ExceptionHandler(com.mecapro.mes.planning.domain.exception.InvalidQueueOrderException.class)
    ProblemDetail invalidQueueOrder(com.mecapro.mes.planning.domain.exception.InvalidQueueOrderException ex, WebRequest r) {
        return factory.create(HttpStatus.UNPROCESSABLE_ENTITY, ProblemCode.INVALID_QUEUE_ORDER, ex.getMessage(), URI.create(r.getDescription(false).replace("uri=", "")));
    }
    @ExceptionHandler(com.mecapro.mes.planning.domain.exception.WorkstationNotAvailableException.class)
    ProblemDetail workstationNotAvailable(com.mecapro.mes.planning.domain.exception.WorkstationNotAvailableException ex, WebRequest r) {
        return factory.create(HttpStatus.UNPROCESSABLE_ENTITY, ProblemCode.WORKSTATION_NOT_AVAILABLE, ex.getMessage(), URI.create(r.getDescription(false).replace("uri=", "")));
    }
    @ExceptionHandler(com.mecapro.mes.planning.domain.exception.IncompatibleWorkstationException.class)
    ProblemDetail incompatibleWorkstation(com.mecapro.mes.planning.domain.exception.IncompatibleWorkstationException ex, WebRequest r) {
        String detail = ex.getMessage();
        if (detail != null && detail.contains("missing required capabilities")) {
            detail = "Workstation does not possess all required capabilities for this operation";
        }
        return factory.create(HttpStatus.UNPROCESSABLE_ENTITY, ProblemCode.INCOMPATIBLE_WORKSTATION, detail, URI.create(r.getDescription(false).replace("uri=", "")));
    }
    @ExceptionHandler(com.mecapro.mes.planning.domain.exception.InvalidShiftException.class)
    ProblemDetail invalidShift(com.mecapro.mes.planning.domain.exception.InvalidShiftException ex, WebRequest r) {
        return factory.create(HttpStatus.UNPROCESSABLE_ENTITY, ProblemCode.INVALID_SHIFT, ex.getMessage(), URI.create(r.getDescription(false).replace("uri=", "")));
    }
    @ExceptionHandler(com.mecapro.mes.planning.domain.exception.PlanningDomainException.class)
    ProblemDetail planningDomain(com.mecapro.mes.planning.domain.exception.PlanningDomainException ex, WebRequest r) {
        return factory.create(HttpStatus.UNPROCESSABLE_ENTITY, ProblemCode.CONFLICT, ex.getMessage(), URI.create(r.getDescription(false).replace("uri=", "")));
    }
    @ExceptionHandler(com.mecapro.mes.quality.application.exception.QualityResourceNotFoundException.class)
    ProblemDetail qualityNotFound(com.mecapro.mes.quality.application.exception.QualityResourceNotFoundException ex, WebRequest r) {
        return factory.create(HttpStatus.NOT_FOUND, ProblemCode.RESOURCE_NOT_FOUND, ex.getMessage(), URI.create(r.getDescription(false).replace("uri=", "")));
    }
    @ExceptionHandler({
        com.mecapro.mes.quality.application.exception.ActiveInspectionConflictException.class,
        com.mecapro.mes.quality.application.exception.QualityReleaseAlreadyExistsException.class,
        com.mecapro.mes.quality.domain.exception.NonConformityAlreadyDisposedException.class,
        com.mecapro.mes.quality.application.exception.InvalidQualityLifecycleStateException.class,
        com.mecapro.mes.quality.domain.exception.InvalidInspectionStateException.class,
        com.mecapro.mes.quality.application.exception.ReworkCreationConflictException.class
    })
    ProblemDetail qualityConflict(RuntimeException ex, WebRequest r) {
        return factory.create(HttpStatus.CONFLICT, ProblemCode.CONFLICT, ex.getMessage(), URI.create(r.getDescription(false).replace("uri=", "")));
    }
    @ExceptionHandler({
        com.mecapro.mes.quality.application.exception.NonConformityCoverageExceededException.class,
        com.mecapro.mes.quality.domain.exception.InvalidQuantityException.class,
        com.mecapro.mes.quality.domain.exception.InvalidMeasurementException.class,
        com.mecapro.mes.quality.domain.exception.QualityDomainException.class
    })
    ProblemDetail qualityValidation(RuntimeException ex, WebRequest r) {
        return factory.create(HttpStatus.UNPROCESSABLE_ENTITY, ProblemCode.VALIDATION_ERROR, ex.getMessage(), URI.create(r.getDescription(false).replace("uri=", "")));
    }
    @ExceptionHandler({
        com.mecapro.mes.warehouse.domain.exception.ItemNotFoundException.class,
        com.mecapro.mes.warehouse.domain.exception.WarehouseNotFoundException.class,
        com.mecapro.mes.warehouse.domain.exception.StorageLocationNotFoundException.class,
        com.mecapro.mes.warehouse.domain.exception.InventoryLotNotFoundException.class
    })
    ProblemDetail warehouseNotFound(RuntimeException ex, WebRequest r) {
        return factory.create(HttpStatus.NOT_FOUND, ProblemCode.RESOURCE_NOT_FOUND, ex.getMessage(), URI.create(r.getDescription(false).replace("uri=", "")));
    }
    @ExceptionHandler({
        com.mecapro.mes.warehouse.domain.exception.InsufficientStockException.class,
        com.mecapro.mes.warehouse.domain.exception.DuplicateProductionReceiptException.class
    })
    ProblemDetail warehouseConflict(RuntimeException ex, WebRequest r) {
        return factory.create(HttpStatus.CONFLICT, ProblemCode.CONFLICT, ex.getMessage(), URI.create(r.getDescription(false).replace("uri=", "")));
    }
    @ExceptionHandler({
        com.mecapro.mes.warehouse.domain.exception.InvalidWarehouseContextException.class,
        com.mecapro.mes.warehouse.domain.exception.InvalidMovementException.class,
        com.mecapro.mes.warehouse.domain.exception.InvalidQuantityException.class
    })
    ProblemDetail warehouseBadRequest(RuntimeException ex, WebRequest r) {
        return factory.create(HttpStatus.BAD_REQUEST, ProblemCode.VALIDATION_ERROR, ex.getMessage(), URI.create(r.getDescription(false).replace("uri=", "")));
    }
    @ExceptionHandler(com.mecapro.mes.warehouse.domain.exception.WarehouseDomainException.class)
    ProblemDetail warehouseDomain(com.mecapro.mes.warehouse.domain.exception.WarehouseDomainException ex, WebRequest r) {
        return factory.create(HttpStatus.CONFLICT, ProblemCode.CONFLICT, ex.getMessage(), URI.create(r.getDescription(false).replace("uri=", "")));
    }
    @ExceptionHandler(com.mecapro.mes.sig.application.exception.SigResourceNotFoundException.class)
    ProblemDetail sigNotFound(com.mecapro.mes.sig.application.exception.SigResourceNotFoundException ex, WebRequest r) {
        return factory.create(HttpStatus.NOT_FOUND, ProblemCode.RESOURCE_NOT_FOUND, ex.getMessage(), URI.create(r.getDescription(false).replace("uri=", "")));
    }
    @ExceptionHandler(com.mecapro.mes.sig.application.exception.SigValidationException.class)
    ProblemDetail sigValidation(com.mecapro.mes.sig.application.exception.SigValidationException ex, WebRequest r) {
        return factory.create(HttpStatus.BAD_REQUEST, ProblemCode.VALIDATION_ERROR, ex.getMessage(), URI.create(r.getDescription(false).replace("uri=", "")));
    }
    @ExceptionHandler({
        com.mecapro.mes.sig.application.exception.SigConflictException.class,
        com.mecapro.mes.sig.domain.exception.PendingCorrectiveActionsException.class,
        com.mecapro.mes.sig.domain.exception.InvalidSigStateTransitionException.class,
        com.mecapro.mes.sig.domain.exception.ImmutableRiskAssessmentException.class
    })
    ProblemDetail sigConflict(RuntimeException ex, WebRequest r) {
        return factory.create(HttpStatus.CONFLICT, ProblemCode.CONFLICT, ex.getMessage(), URI.create(r.getDescription(false).replace("uri=", "")));
    }
    @ExceptionHandler({
        com.mecapro.mes.sig.domain.exception.InvalidRiskEvaluationException.class,
        com.mecapro.mes.sig.domain.exception.InvalidWasteQuantityException.class,
        com.mecapro.mes.sig.domain.exception.InvalidWasteOperationException.class,
        com.mecapro.mes.sig.domain.exception.SigDomainException.class
    })
    ProblemDetail sigDomain(RuntimeException ex, WebRequest r) {
        return factory.create(HttpStatus.BAD_REQUEST, ProblemCode.VALIDATION_ERROR, ex.getMessage(), URI.create(r.getDescription(false).replace("uri=", "")));
    }
    @ExceptionHandler(com.mecapro.mes.maintenance.application.exception.MaintenanceResourceNotFoundException.class)
    ProblemDetail maintenanceNotFound(com.mecapro.mes.maintenance.application.exception.MaintenanceResourceNotFoundException ex, WebRequest r) {
        return factory.create(HttpStatus.NOT_FOUND, ProblemCode.RESOURCE_NOT_FOUND, ex.getMessage(), URI.create(r.getDescription(false).replace("uri=", "")));
    }
    @ExceptionHandler(com.mecapro.mes.maintenance.application.exception.MaintenanceValidationException.class)
    ProblemDetail maintenanceValidation(com.mecapro.mes.maintenance.application.exception.MaintenanceValidationException ex, WebRequest r) {
        return factory.create(HttpStatus.BAD_REQUEST, ProblemCode.VALIDATION_ERROR, ex.getMessage(), URI.create(r.getDescription(false).replace("uri=", "")));
    }
    @ExceptionHandler({
        com.mecapro.mes.maintenance.application.exception.MaintenanceConflictException.class,
        com.mecapro.mes.maintenance.domain.exception.InvalidMaintenanceStateException.class,
        com.mecapro.mes.maintenance.domain.exception.MachineAlreadyHasActiveFailureException.class,
        com.mecapro.mes.maintenance.domain.exception.ActiveInterventionAlreadyExistsException.class
    })
    ProblemDetail maintenanceConflict(RuntimeException ex, WebRequest r) {
        return factory.create(HttpStatus.CONFLICT, ProblemCode.CONFLICT, ex.getMessage(), URI.create(r.getDescription(false).replace("uri=", "")));
    }
    @ExceptionHandler(com.mecapro.mes.maintenance.domain.exception.MachineUnderMaintenanceException.class)
    ProblemDetail machineUnderMaintenance(com.mecapro.mes.maintenance.domain.exception.MachineUnderMaintenanceException ex, WebRequest r) {
        return factory.create(HttpStatus.UNPROCESSABLE_ENTITY, ProblemCode.CONFLICT, ex.getMessage(), URI.create(r.getDescription(false).replace("uri=", "")));
    }
    @ExceptionHandler(com.mecapro.mes.maintenance.domain.exception.MaintenanceDomainException.class)
    ProblemDetail maintenanceDomain(com.mecapro.mes.maintenance.domain.exception.MaintenanceDomainException ex, WebRequest r) {
        return factory.create(HttpStatus.UNPROCESSABLE_ENTITY, ProblemCode.VALIDATION_ERROR, ex.getMessage(), URI.create(r.getDescription(false).replace("uri=", "")));
    }
    @ExceptionHandler(org.springframework.dao.DataIntegrityViolationException.class)
    ProblemDetail dataIntegrity(org.springframework.dao.DataIntegrityViolationException ex, WebRequest r) {
        return factory.create(HttpStatus.CONFLICT, ProblemCode.CONFLICT, "A data integrity conflict occurred", URI.create(r.getDescription(false).replace("uri=", "")));
    }
    @ExceptionHandler(org.springframework.dao.OptimisticLockingFailureException.class)
    ProblemDetail optimisticLocking(org.springframework.dao.OptimisticLockingFailureException ex, WebRequest r) {
        return factory.create(HttpStatus.CONFLICT, ProblemCode.CONFLICT, "The resource has been updated by another transaction", URI.create(r.getDescription(false).replace("uri=", "")));
    }
    @ExceptionHandler(org.springframework.security.core.AuthenticationException.class)
    ProblemDetail authentication(org.springframework.security.core.AuthenticationException ex, WebRequest request) {
        return factory.create(HttpStatus.UNAUTHORIZED, ProblemCode.UNAUTHENTICATED, ex.getMessage() != null ? ex.getMessage() : "Authentication is required", URI.create(request.getDescription(false).replace("uri=", "")));
    }
    @ExceptionHandler(org.springframework.security.access.AccessDeniedException.class)
    ProblemDetail accessDenied(org.springframework.security.access.AccessDeniedException ex, WebRequest request) {
        return factory.create(HttpStatus.FORBIDDEN, ProblemCode.ACCESS_DENIED, ex.getMessage() != null ? ex.getMessage() : "Access is denied", URI.create(request.getDescription(false).replace("uri=", "")));
    }
    @ExceptionHandler(IllegalArgumentException.class)
    ProblemDetail badRequest(IllegalArgumentException ex, WebRequest request) {
        return factory.create(HttpStatus.BAD_REQUEST, ProblemCode.VALIDATION_ERROR, ex.getMessage() != null ? ex.getMessage() : "Bad request", URI.create(request.getDescription(false).replace("uri=", "")));
    }
    @ExceptionHandler(java.util.NoSuchElementException.class)
    ProblemDetail notFound(java.util.NoSuchElementException ex, WebRequest request) {
        return factory.create(HttpStatus.NOT_FOUND, ProblemCode.RESOURCE_NOT_FOUND, ex.getMessage() != null ? ex.getMessage() : "Resource not found", URI.create(request.getDescription(false).replace("uri=", "")));
    }
    @ExceptionHandler(org.springframework.web.servlet.resource.NoResourceFoundException.class)
    ProblemDetail noResource(org.springframework.web.servlet.resource.NoResourceFoundException ex, WebRequest request) {
        return factory.create(HttpStatus.NOT_FOUND, ProblemCode.RESOURCE_NOT_FOUND, "Resource not found", URI.create(request.getDescription(false).replace("uri=", "")));
    }
    @ExceptionHandler(org.springframework.web.HttpRequestMethodNotSupportedException.class)
    org.springframework.http.ResponseEntity<ProblemDetail> methodNotAllowed(
            org.springframework.web.HttpRequestMethodNotSupportedException ex, WebRequest request) {
        ProblemDetail problem = factory.create(
                HttpStatus.METHOD_NOT_ALLOWED,
                ProblemCode.VALIDATION_ERROR,
                ex.getMessage() != null ? ex.getMessage() : "Method not allowed",
                URI.create(request.getDescription(false).replace("uri=", "")));
        return org.springframework.http.ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED)
                .headers(ex.getHeaders())
                .body(problem);
    }
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(Exception.class)
    ProblemDetail internal(Exception ex, WebRequest r) {
        log.error("Unhandled exception caught in GlobalExceptionHandler", ex);
        return factory.create(HttpStatus.INTERNAL_SERVER_ERROR,ProblemCode.INTERNAL_ERROR,"An unexpected error occurred",URI.create(r.getDescription(false).replace("uri=", "")));
    }
}
