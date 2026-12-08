package com.mecapro.mes.identity.application;

import com.mecapro.mes.identity.api.dto.CreateWorkerRequest;
import com.mecapro.mes.identity.api.dto.WorkerDto;
import com.mecapro.mes.identity.domain.User;
import com.mecapro.mes.identity.domain.Worker;
import com.mecapro.mes.identity.infrastructure.UserRepository;
import com.mecapro.mes.identity.infrastructure.WorkerRepository;
import com.mecapro.mes.organization.domain.Company;
import com.mecapro.mes.organization.infrastructure.CompanyRepository;
import com.mecapro.mes.resources.domain.ResourceDomainException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@Transactional
public class WorkerService {

    private final WorkerRepository workerRepository;
    private final CompanyRepository companyRepository;
    private final UserRepository userRepository;
    private final PolicyService policyService;
    private final IdentityAuthorizationService identityAuthorizationService;

    public WorkerService(
            WorkerRepository workerRepository,
            CompanyRepository companyRepository,
            UserRepository userRepository,
            PolicyService policyService,
            IdentityAuthorizationService identityAuthorizationService) {
        this.workerRepository = workerRepository;
        this.companyRepository = companyRepository;
        this.userRepository = userRepository;
        this.policyService = policyService;
        this.identityAuthorizationService = identityAuthorizationService;
    }

    @Transactional(readOnly = true)
    public List<WorkerDto> listWorkers(Authentication auth) {
        Map<UUID, List<User>> linkedUsersByWorker = userRepository.findByWorkerIsNotNull().stream()
                .collect(Collectors.groupingBy(u -> u.getWorker().getId()));

        return workerRepository.findAll().stream()
                .filter(w -> isWorkerVisibleToActor(auth, w, linkedUsersByWorker))
                .map(w -> toDto(w, policyService.isStrictCompanyScope(auth, w.getCompany().getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public boolean isWorkerVisibleToActor(Authentication auth, Worker worker) {
        if (policyService.isStrictCompanyScope(auth, worker.getCompany().getId())) {
            return true;
        }
        return userRepository.findByWorkerId(worker.getId()).stream()
                .anyMatch(u -> identityAuthorizationService.isUserVisibleToActor(auth, u));
    }

    private boolean isWorkerVisibleToActor(
            Authentication auth,
            Worker worker,
            Map<UUID, List<User>> linkedUsersByWorker) {
        if (policyService.isStrictCompanyScope(auth, worker.getCompany().getId())) {
            return true;
        }
        return linkedUsersByWorker.getOrDefault(worker.getId(), List.of()).stream()
                .anyMatch(u -> identityAuthorizationService.isUserVisibleToActor(auth, u));
    }

    public WorkerDto createWorker(Authentication auth, CreateWorkerRequest request) {
        if (!policyService.isStrictCompanyScope(auth, request.companyId())) {
            throw new AccessDeniedException("Access denied: company " + request.companyId() + " is out of actor scope");
        }
        Company company = companyRepository.findById(request.companyId())
            .orElseThrow(() -> new NoSuchElementException("Company not found: " + request.companyId()));

        if (workerRepository.findByCompanyIdAndEmployeeCode(company.getId(), request.employeeCode()).isPresent()) {
            throw new ResourceDomainException("Worker code already exists in company: " + request.employeeCode());
        }

        Instant now = Instant.now();
        Worker worker = new Worker(
            UUID.randomUUID(),
            company,
            request.employeeCode(),
            request.firstName(),
            request.lastName(),
            request.documentNumber(),
            true,
            now,
            now
        );
        return toDto(workerRepository.save(worker), true);
    }

    private WorkerDto toDto(Worker w, boolean includeDocumentNumber) {
        return new WorkerDto(
            w.getId(),
            w.getCompany().getId(),
            w.getEmployeeCode(),
            w.getFirstName(),
            w.getLastName(),
            includeDocumentNumber ? w.getDocumentNumber() : null,
            w.isActive()
        );
    }
}
