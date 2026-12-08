package com.mecapro.mes.resources.application;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

public final class TransferImpactDigestCalculator {

    private static final String VERSION_PREFIX = "v1:";

    private TransferImpactDigestCalculator() {
    }

    public record ScheduleKey(
            UUID id,
            Long version,
            UUID workstationId,
            LocalDate scheduledDate,
            UUID shiftId,
            Integer queuePosition
    ) {
        public String canonicalElement() {
            return id + ":" + version + ":" + workstationId + ":" + scheduledDate + ":" + shiftId + ":" + queuePosition;
        }
    }

    public static String calculate(
            UUID machineId,
            UUID sourceWorkstationId,
            UUID targetWorkstationId,
            UUID sourceDeviceId,
            List<ScheduleKey> originSchedules,
            List<ScheduleKey> targetSchedules
    ) {
        Objects.requireNonNull(machineId, "machineId must not be null");
        Objects.requireNonNull(targetWorkstationId, "targetWorkstationId must not be null");

        UUID effectiveDeviceId = sourceWorkstationId != null ? sourceDeviceId : null;
        List<ScheduleKey> effectiveOrigin = sourceWorkstationId != null && originSchedules != null
                ? originSchedules
                : List.of();
        List<ScheduleKey> effectiveTarget = targetSchedules != null ? targetSchedules : List.of();

        String originSerialized = serializeSchedules(effectiveOrigin);
        String targetSerialized = serializeSchedules(effectiveTarget);

        String canonical = new StringBuilder()
                .append("version=v1\n")
                .append("machineId=").append(machineId).append('\n')
                .append("sourceWorkstationId=").append(sourceWorkstationId != null ? sourceWorkstationId : "NONE").append('\n')
                .append("targetWorkstationId=").append(targetWorkstationId).append('\n')
                .append("sourceDeviceId=").append(effectiveDeviceId != null ? effectiveDeviceId : "NONE").append('\n')
                .append("originSchedules=[").append(originSerialized).append("]\n")
                .append("targetSchedules=[").append(targetSerialized).append("]")
                .toString();

        return VERSION_PREFIX + sha256Hex(canonical);
    }

    private static String serializeSchedules(List<ScheduleKey> schedules) {
        return schedules.stream()
                .sorted(Comparator.comparing(s -> s.id().toString()))
                .map(ScheduleKey::canonicalElement)
                .collect(Collectors.joining(","));
    }

    private static String sha256Hex(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm not available", e);
        }
    }
}
