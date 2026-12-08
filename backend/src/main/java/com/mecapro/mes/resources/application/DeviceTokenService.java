package com.mecapro.mes.resources.application;

import com.mecapro.mes.organization.infrastructure.WorkstationRepository;
import com.mecapro.mes.resources.api.dto.DeviceProvisionResponse;
import com.mecapro.mes.resources.domain.ConcurrentResourceMutationException;
import com.mecapro.mes.resources.domain.Device;
import com.mecapro.mes.resources.domain.DeviceAssignment;
import com.mecapro.mes.resources.domain.ResourceInActiveExecutionException;
import com.mecapro.mes.resources.domain.DeviceStatus;
import com.mecapro.mes.resources.infrastructure.DeviceAssignmentRepository;
import com.mecapro.mes.resources.infrastructure.DeviceRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Service
public class DeviceTokenService {

    private final DeviceRepository deviceRepository;
    private final DeviceAssignmentRepository deviceAssignmentRepository;
    private final WorkstationRepository workstationRepository;
    private final ActiveExecutionResourceGuard activeExecutionResourceGuard;
    private final SecureRandom secureRandom = new SecureRandom();

    public DeviceTokenService(
            DeviceRepository deviceRepository,
            DeviceAssignmentRepository deviceAssignmentRepository,
            WorkstationRepository workstationRepository,
            ActiveExecutionResourceGuard activeExecutionResourceGuard) {
        this.deviceRepository = deviceRepository;
        this.deviceAssignmentRepository = deviceAssignmentRepository;
        this.workstationRepository = workstationRepository;
        this.activeExecutionResourceGuard = activeExecutionResourceGuard;
    }

    private Device lockDeviceWithWorkstationProtocol(UUID deviceId, String actionDescription) {
        // 1. Resolver source Workstation previa al lock
        Optional<DeviceAssignment> optAssignment = deviceAssignmentRepository
                .findByDeviceIdAndValidToIsNull(deviceId);
        UUID sourceWsId = optAssignment.map(a -> a.getWorkstation().getId()).orElse(null);

        // 2. Lock Workstation (si existe asignación activa)
        if (sourceWsId != null) {
            workstationRepository.findByIdForUpdate(sourceWsId);
        }

        // 3. Lock Device pesimista
        Device device = deviceRepository.findByIdForUpdate(deviceId)
                .orElseThrow(() -> new NoSuchElementException("Device not found: " + deviceId));

        // 4. Releer DeviceAssignment post-lock
        optAssignment = deviceAssignmentRepository
                .findByDeviceIdAndValidToIsNull(deviceId);
        UUID currentSourceWsId = optAssignment.map(a -> a.getWorkstation().getId()).orElse(null);

        // 5. Si source cambió: conflict
        if (!Objects.equals(sourceWsId, currentSourceWsId)) {
            throw new ConcurrentResourceMutationException(
                    "Device assignment changed concurrently during token " + actionDescription
            );
        }

        // 6. ActiveExecutionResourceGuard
        if (activeExecutionResourceGuard.isDeviceInActiveExecution(deviceId)) {
            throw new ResourceInActiveExecutionException(
                    "Device " + device.getCode() + " is currently in active execution and its token cannot be " + actionDescription
            );
        }

        return device;
    }

    @Transactional
    public DeviceProvisionResponse provisionToken(UUID deviceId) {
        Device device = lockDeviceWithWorkstationProtocol(deviceId, "provisioned");

        String rawToken = generateOpaqueToken();
        String tokenHash = hashToken(rawToken);

        device.provisionToken(tokenHash, Instant.now());
        deviceRepository.save(device);

        return new DeviceProvisionResponse(
            device.getId(),
            device.getCode(),
            rawToken,
            "Guarde este token de forma segura. No podrá volver a consultarse."
        );
    }

    @Transactional
    public DeviceProvisionResponse rotateToken(UUID deviceId) {
        Device device = lockDeviceWithWorkstationProtocol(deviceId, "rotated");

        String rawToken = generateOpaqueToken();
        String tokenHash = hashToken(rawToken);

        device.provisionToken(tokenHash, Instant.now());
        deviceRepository.save(device);

        return new DeviceProvisionResponse(
            device.getId(),
            device.getCode(),
            rawToken,
            "Guarde este token de forma segura. No podrá volver a consultarse."
        );
    }

    @Transactional
    public void revokeToken(UUID deviceId) {
        Device device = lockDeviceWithWorkstationProtocol(deviceId, "revoked");

        device.revoke(Instant.now());
        deviceRepository.save(device);
    }

    @Transactional(readOnly = true)
    public Optional<Device> findDeviceByToken(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            return Optional.empty();
        }
        String tokenHash = hashToken(rawToken);
        return deviceRepository.findByTokenHash(tokenHash);
    }

    @Transactional
    public Optional<Device> resolveDevice(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            return Optional.empty();
        }

        String tokenHash = hashToken(rawToken);
        Optional<Device> optDevice = deviceRepository.findByTokenHash(tokenHash);

        if (optDevice.isEmpty()) {
            return Optional.empty();
        }

        Device device = optDevice.get();
        if (device.getStatus() != DeviceStatus.ACTIVE) {
            return Optional.empty();
        }

        device.recordHeartbeat(Instant.now());
        deviceRepository.save(device);
        return Optional.of(device);
    }

    public String generateOpaqueToken() {
        byte[] entropy = new byte[32]; // 256 bits of entropy
        secureRandom.nextBytes(entropy);
        return "sec_dev_" + Base64.getUrlEncoder().withoutPadding().encodeToString(entropy);
    }

    public String hashToken(String rawToken) {
        if (rawToken == null) {
            return null;
        }
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashBytes = digest.digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hashBytes);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm not available", e);
        }
    }
}
