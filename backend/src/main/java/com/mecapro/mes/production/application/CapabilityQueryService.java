package com.mecapro.mes.production.application;

import com.mecapro.mes.production.api.dto.CapabilitySummaryDto;
import com.mecapro.mes.resources.domain.Capability;
import com.mecapro.mes.resources.infrastructure.CapabilityRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class CapabilityQueryService {

    private final CapabilityRepository capabilityRepository;

    public CapabilityQueryService(CapabilityRepository capabilityRepository) {
        this.capabilityRepository = capabilityRepository;
    }

    public List<CapabilitySummaryDto> listCapabilities() {
        return capabilityRepository.findAllByOrderByCodeAsc().stream()
                .map(this::toDto)
                .toList();
    }

    private CapabilitySummaryDto toDto(Capability capability) {
        return new CapabilitySummaryDto(
                capability.getId(),
                capability.getCode(),
                capability.getName()
        );
    }
}
