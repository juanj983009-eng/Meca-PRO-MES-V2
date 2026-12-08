package com.mecapro.mes.production.application;

import com.mecapro.mes.identity.application.AppUserDetails;
import com.mecapro.mes.identity.application.PolicyService;
import com.mecapro.mes.organization.domain.Plant;
import com.mecapro.mes.organization.infrastructure.PlantRepository;
import com.mecapro.mes.production.domain.Customer;
import com.mecapro.mes.production.domain.Hp;
import com.mecapro.mes.production.domain.Operation;
import com.mecapro.mes.production.domain.WorkOrder;
import com.mecapro.mes.production.infrastructure.CustomerRepository;
import com.mecapro.mes.production.infrastructure.HpRepository;
import com.mecapro.mes.production.infrastructure.OperationRepository;
import com.mecapro.mes.production.infrastructure.WorkOrderRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.NoSuchElementException;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class ProductionAuthorizationService {

    private final PolicyService policyService;
    private final WorkOrderRepository workOrderRepository;
    private final HpRepository hpRepository;
    private final OperationRepository operationRepository;
    private final CustomerRepository customerRepository;
    private final PlantRepository plantRepository;

    public ProductionAuthorizationService(
            PolicyService policyService,
            WorkOrderRepository workOrderRepository,
            HpRepository hpRepository,
            OperationRepository operationRepository,
            CustomerRepository customerRepository,
            PlantRepository plantRepository) {
        this.policyService = policyService;
        this.workOrderRepository = workOrderRepository;
        this.hpRepository = hpRepository;
        this.operationRepository = operationRepository;
        this.customerRepository = customerRepository;
        this.plantRepository = plantRepository;
    }

    public UUID getAuthenticatedUserId(Authentication auth) {
        if (auth != null && auth.getPrincipal() instanceof AppUserDetails userDetails) {
            return userDetails.getId();
        }
        throw new AccessDeniedException("User is not authenticated");
    }

    public void checkPermission(Authentication auth, String permissionCode) {
        if (!policyService.hasPermission(auth, permissionCode)) {
            throw new AccessDeniedException("Access denied: missing permission " + permissionCode);
        }
    }

    public Plant authorizePlant(Authentication auth, UUID plantId, String permissionCode) {
        checkPermission(auth, permissionCode);
        Plant plant = plantRepository.findById(plantId)
                .orElseThrow(() -> new NoSuchElementException("Plant not found: " + plantId));
        if (!policyService.isPlantInScope(auth, plantId)) {
            throw new AccessDeniedException("Access denied: plant " + plantId + " is out of user scope");
        }
        return plant;
    }

    public WorkOrder authorizeWorkOrder(Authentication auth, UUID workOrderId, String permissionCode) {
        checkPermission(auth, permissionCode);
        WorkOrder workOrder = workOrderRepository.findById(workOrderId)
                .orElseThrow(() -> new NoSuchElementException("Work order not found: " + workOrderId));
        if (!policyService.isPlantInScope(auth, workOrder.getPlant().getId())) {
            throw new AccessDeniedException("Access denied: work order is out of user scope");
        }
        return workOrder;
    }

    public Hp authorizeHp(Authentication auth, UUID hpId, String permissionCode) {
        checkPermission(auth, permissionCode);
        Hp hp = hpRepository.findById(hpId)
                .orElseThrow(() -> new NoSuchElementException("HP not found: " + hpId));
        if (!policyService.isPlantInScope(auth, hp.getWorkOrder().getPlant().getId())) {
            throw new AccessDeniedException("Access denied: HP is out of user scope");
        }
        return hp;
    }

    public Operation authorizeOperation(Authentication auth, UUID operationId, String permissionCode) {
        checkPermission(auth, permissionCode);
        Operation op = operationRepository.findById(operationId)
                .orElseThrow(() -> new NoSuchElementException("Operation not found: " + operationId));
        if (!policyService.isPlantInScope(auth, op.getHp().getWorkOrder().getPlant().getId())) {
            throw new AccessDeniedException("Access denied: operation is out of user scope");
        }
        return op;
    }

    public Customer authorizeCustomer(Authentication auth, UUID customerId, String permissionCode, boolean isMutation) {
        checkPermission(auth, permissionCode);
        Customer customer = customerRepository.findById(customerId)
                .orElseThrow(() -> new NoSuchElementException("Customer not found: " + customerId));
        UUID companyId = customer.getCompany().getId();
        if (isMutation) {
            if (!policyService.isStrictCompanyScope(auth, companyId)) {
                throw new AccessDeniedException("Access denied: customer mutation requires company scope");
            }
        } else {
            if (!policyService.isCompanyInScope(auth, companyId)) {
                throw new AccessDeniedException("Access denied: customer is out of user scope");
            }
        }
        return customer;
    }

    public void authorizeCompanyForCustomer(Authentication auth, UUID companyId, String permissionCode, boolean isMutation) {
        checkPermission(auth, permissionCode);
        if (isMutation) {
            if (!policyService.isStrictCompanyScope(auth, companyId)) {
                throw new AccessDeniedException("Access denied: customer creation requires company scope");
            }
        } else {
            if (!policyService.isCompanyInScope(auth, companyId)) {
                throw new AccessDeniedException("Access denied: company is out of user scope");
            }
        }
    }
}
