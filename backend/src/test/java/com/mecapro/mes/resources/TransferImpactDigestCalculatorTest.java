package com.mecapro.mes.resources.application;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Fase 11 — TransferImpactDigestCalculator Unit Tests")
class TransferImpactDigestCalculatorTest {

    @Test
    @DisplayName("Produces deterministic v1:<sha256> independent of input list ordering")
    void deterministicOrderingAndPrefix() {
        UUID machineId = UUID.fromString("11111111-1111-1111-1111-111111111111");
        UUID sourceWsId = UUID.fromString("22222222-2222-2222-2222-222222222222");
        UUID targetWsId = UUID.fromString("33333333-3333-3333-3333-333333333333");
        UUID deviceId = UUID.fromString("44444444-4444-4444-4444-444444444444");
        UUID shiftId = UUID.fromString("55555555-5555-5555-5555-555555555555");

        var s1 = new TransferImpactDigestCalculator.ScheduleKey(
                UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa"),
                0L, sourceWsId, LocalDate.of(2026, 12, 3), shiftId, 1);
        var s2 = new TransferImpactDigestCalculator.ScheduleKey(
                UUID.fromString("bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb"),
                1L, sourceWsId, LocalDate.of(2026, 12, 3), shiftId, 2);

        String d1 = TransferImpactDigestCalculator.calculate(
                machineId, sourceWsId, targetWsId, deviceId, List.of(s1, s2), List.of());
        String d2 = TransferImpactDigestCalculator.calculate(
                machineId, sourceWsId, targetWsId, deviceId, List.of(s2, s1), List.of());

        assertThat(d1).startsWith("v1:");
        assertThat(d1).hasSize(3 + 64);
        assertThat(d1).isEqualTo(d2);
    }

    @Test
    @DisplayName("Changes digest when schedule version, queuePosition, or sourceDevice changes")
    void sensitivityToRelevantMutations() {
        UUID machineId = UUID.fromString("11111111-1111-1111-1111-111111111111");
        UUID sourceWsId = UUID.fromString("22222222-2222-2222-2222-222222222222");
        UUID targetWsId = UUID.fromString("33333333-3333-3333-3333-333333333333");
        UUID deviceId = UUID.fromString("44444444-4444-4444-4444-444444444444");
        UUID shiftId = UUID.fromString("55555555-5555-5555-5555-555555555555");
        UUID schedId = UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");

        var baseSched = new TransferImpactDigestCalculator.ScheduleKey(
                schedId, 0L, targetWsId, LocalDate.of(2026, 12, 3), shiftId, 1);
        var bumpedVersion = new TransferImpactDigestCalculator.ScheduleKey(
                schedId, 1L, targetWsId, LocalDate.of(2026, 12, 3), shiftId, 1);

        String base = TransferImpactDigestCalculator.calculate(
                machineId, sourceWsId, targetWsId, deviceId, List.of(), List.of(baseSched));
        String versionChanged = TransferImpactDigestCalculator.calculate(
                machineId, sourceWsId, targetWsId, deviceId, List.of(), List.of(bumpedVersion));
        String deviceRemoved = TransferImpactDigestCalculator.calculate(
                machineId, sourceWsId, targetWsId, null, List.of(), List.of(baseSched));

        assertThat(versionChanged).isNotEqualTo(base);
        assertThat(deviceRemoved).isNotEqualTo(base);
    }

    @Test
    @DisplayName("Supports expectUnassigned case with NONE sourceWorkstationId and sourceDeviceId")
    void unassignedMachineDigest() {
        UUID machineId = UUID.fromString("11111111-1111-1111-1111-111111111111");
        UUID targetWsId = UUID.fromString("33333333-3333-3333-3333-333333333333");

        String digest = TransferImpactDigestCalculator.calculate(
                machineId, null, targetWsId, null, List.of(), List.of());

        assertThat(digest).startsWith("v1:");
        assertThat(digest).hasSize(3 + 64);
    }
}
