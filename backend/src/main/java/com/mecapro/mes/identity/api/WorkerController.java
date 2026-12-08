package com.mecapro.mes.identity.api;

import com.mecapro.mes.identity.api.dto.CreateWorkerRequest;
import com.mecapro.mes.identity.api.dto.WorkerDto;
import com.mecapro.mes.identity.application.WorkerService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/workers")
public class WorkerController {

    private final WorkerService workerService;

    public WorkerController(WorkerService workerService) {
        this.workerService = workerService;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('USUARIO_VER')")
    public ResponseEntity<List<WorkerDto>> listWorkers(Authentication auth) {
        List<WorkerDto> workers = workerService.listWorkers(auth);
        return ResponseEntity.ok(workers);
    }

    @PostMapping
    @PreAuthorize("hasAuthority('USUARIO_GESTIONAR')")
    public ResponseEntity<WorkerDto> createWorker(
            Authentication auth,
            @Valid @RequestBody CreateWorkerRequest request) {
        WorkerDto created = workerService.createWorker(auth, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }
}
