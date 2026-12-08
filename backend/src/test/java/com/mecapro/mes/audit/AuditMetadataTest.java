package com.mecapro.mes.audit;

import com.mecapro.mes.audit.application.AuditMetadata;
import com.mecapro.mes.audit.application.AuditSummaryFormatter;
import com.mecapro.mes.audit.domain.AuditAction;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Fase 11 — AuditMetadata & AuditSummaryFormatter Unit Tests")
class AuditMetadataTest {

    @Test
    @DisplayName("AuditSummaryFormatter generates fixed template summaries without free-text copying")
    void summaryFormatterUsesFixedTemplatesWithoutFreeText() {
        String transferSummary = AuditSummaryFormatter.format(
                AuditAction.MACHINE_TRANSFERRED,
                AuditMetadata.forMachineTransfer(
                        UUID.randomUUID(),
                        "VF2YT-01",
                        "EST-CNC-014",
                        "EST-CNC-015"
                )
        );
        assertThat(transferSummary)
                .isEqualTo("Traslado de máquina VF2YT-01 de EST-CNC-014 a EST-CNC-015")
                .hasSizeLessThanOrEqualTo(300);

        String unassignedTransferSummary = AuditSummaryFormatter.format(
                AuditAction.MACHINE_TRANSFERRED,
                AuditMetadata.forMachineTransfer(
                        UUID.randomUUID(),
                        "VF2YT-01",
                        null,
                        "EST-CNC-015"
                )
        );
        assertThat(unassignedTransferSummary)
                .isEqualTo("Traslado de máquina VF2YT-01 de SIN_ASIGNACION a EST-CNC-015");

        String userSummary = AuditSummaryFormatter.format(
                AuditAction.USER_ROLES_UPDATED,
                AuditMetadata.forUserRolesUpdated("calidad.ana", List.of("CALIDAD"))
        );
        assertThat(userSummary)
                .isEqualTo("Actualización de roles para usuario calidad.ana");
    }

    @Test
    @DisplayName("forMachineTransfer stores only structured identifiers/codes and never stores reason or free text")
    void machineTransferMetadataStoresOnlyStructuredIdentifiers() {
        UUID assignmentId = UUID.randomUUID();
        AuditMetadata metadata = AuditMetadata.forMachineTransfer(
                assignmentId,
                "ST20-01",
                "EST-CNC-014",
                "EST-HID-001"
        );

        Map<String, Object> map = metadata.toMap();
        assertThat(map).containsOnlyKeys(
                "assignmentId",
                "machineCode",
                "sourceWorkstationCode",
                "targetWorkstationCode"
        );
        assertThat(map.get("assignmentId")).isEqualTo(assignmentId.toString());
        assertThat(map.get("machineCode")).isEqualTo("ST20-01");
        assertThat(map.get("sourceWorkstationCode")).isEqualTo("EST-CNC-014");
        assertThat(map.get("targetWorkstationCode")).isEqualTo("EST-HID-001");
        assertThat(map).doesNotContainKey("reason");
    }

    @Test
    @DisplayName("forDeviceCredential and forUserCreated store only codes/usernames/roles and never tokens or passwords")
    void credentialAndUserMetadataContainNoSecrets() {
        AuditMetadata deviceMeta = AuditMetadata.forDeviceCredential("TAB-017");
        assertThat(deviceMeta.toMap()).containsOnlyKeys("deviceCode");
        assertThat(deviceMeta.toMap().get("deviceCode")).isEqualTo("TAB-017");

        AuditMetadata userMeta = AuditMetadata.forUserCreated("operario.nuevo", List.of("OPERARIO"));
        assertThat(userMeta.toMap()).containsOnlyKeys("targetUsername", "assignedRoles");
        assertThat(userMeta.toMap()).doesNotContainKeys("password", "passwordHash", "deviceToken", "rawToken");
    }

    @Test
    @DisplayName("AuditMetadata map is immutable and rejects null/blank required codes")
    void metadataIsImmutableAndValidatesRequiredFields() {
        AuditMetadata meta = AuditMetadata.forCapabilityAssigned("MACHINE", "CNC-01", List.of("TORNEADO"));
        assertThatThrownBy(() -> meta.toMap().put("extra", "hack"))
                .isInstanceOf(UnsupportedOperationException.class);

        assertThatThrownBy(() -> AuditMetadata.forDeviceCredential("   "))
                .isInstanceOf(IllegalArgumentException.class);

        assertThatThrownBy(() -> AuditMetadata.forDeviceCredential("TAB-017\nSECRET=1"))
                .isInstanceOf(IllegalArgumentException.class);

        assertThatThrownBy(() -> AuditMetadata.forResourceCode("A".repeat(101)))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
