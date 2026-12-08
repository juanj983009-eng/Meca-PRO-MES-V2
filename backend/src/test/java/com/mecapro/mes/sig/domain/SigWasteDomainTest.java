package com.mecapro.mes.sig.domain;

import com.mecapro.mes.sig.domain.exception.InvalidWasteOperationException;
import com.mecapro.mes.sig.domain.exception.InvalidWasteQuantityException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("SigWasteType & SigWasteRecord Domain Invariants Unit Tests")
class SigWasteDomainTest {

    private static final UUID COMPANY_ID = UUID.fromString("00000000-0000-0000-0000-000000000501");
    private static final UUID PLANT_ID = UUID.fromString("00000000-0000-0000-0000-000000000502");
    private static final UUID AREA_ID = UUID.fromString("00000000-0000-0000-0000-000000000503");
    private static final UUID WASTE_TYPE_ID = UUID.fromString("00000000-0000-0000-0000-000000000504");
    private static final UUID USER_ID = UUID.fromString("00000000-0000-0000-0000-000000000505");
    private static final UUID DISPOSER_ID = UUID.fromString("00000000-0000-0000-0000-000000000506");

    @Nested
    @DisplayName("1. SigWasteType Invariants & Creation")
    class WasteTypeTests {

        @Test
        @DisplayName("1.1 Creación válida con dimensión única hazardous")
        void validWasteTypeCreation() {
            UUID id = UUID.randomUUID();
            SigWasteType wasteType = SigWasteType.create(
                    id, COMPANY_ID, "VIR-AC-01", "Viruta de Acero Inoxidable", false, "KG", true
            );

            assertThat(wasteType.getId()).isEqualTo(id);
            assertThat(wasteType.getCompanyId()).isEqualTo(COMPANY_ID);
            assertThat(wasteType.getCode()).isEqualTo("VIR-AC-01");
            assertThat(wasteType.getName()).isEqualTo("Viruta de Acero Inoxidable");
            assertThat(wasteType.isHazardous()).isFalse();
            assertThat(wasteType.getUnitOfMeasure()).isEqualTo("KG");
            assertThat(wasteType.isActive()).isTrue();
        }

        @Test
        @DisplayName("1.2 Rechaza campos en blanco o nulos")
        void rejectsInvalidInputs() {
            assertThatThrownBy(() -> SigWasteType.create(
                    null, COMPANY_ID, "CODE", "Name", true, "KG", true
            )).isInstanceOf(NullPointerException.class);

            assertThatThrownBy(() -> SigWasteType.create(
                    UUID.randomUUID(), null, "CODE", "Name", true, "KG", true
            )).isInstanceOf(NullPointerException.class);

            assertThatThrownBy(() -> SigWasteType.create(
                    UUID.randomUUID(), COMPANY_ID, "   ", "Name", true, "KG", true
            )).isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("code must not be blank");

            assertThatThrownBy(() -> SigWasteType.create(
                    UUID.randomUUID(), COMPANY_ID, "CODE", "", true, "KG", true
            )).isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("name must not be blank");

            assertThatThrownBy(() -> SigWasteType.create(
                    UUID.randomUUID(), COMPANY_ID, "CODE", "Name", true, "  ", true
            )).isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("unitOfMeasure must not be blank");
        }

        @Test
        @DisplayName("1.3 Modificación de atributos preserva invariantes")
        void allowsUpdatingAttributes() {
            SigWasteType wasteType = SigWasteType.create(
                    UUID.randomUUID(), COMPANY_ID, "CODE", "Name", false, "KG", true
            );

            wasteType.setName("Updated Name");
            assertThat(wasteType.getName()).isEqualTo("Updated Name");

            wasteType.setHazardous(true);
            assertThat(wasteType.isHazardous()).isTrue();

            wasteType.setActive(false);
            assertThat(wasteType.isActive()).isFalse();
        }
    }

    @Nested
    @DisplayName("2. SigWasteRecord Creation & Quantity Invariants")
    class WasteRecordCreationTests {

        @Test
        @DisplayName("2.1 Creación válida inicializa en GENERATED con cantidad > 0")
        void validRecordCreation() {
            UUID recordId = UUID.randomUUID();
            Instant recordedAt = Instant.now();
            BigDecimal qty = new BigDecimal("45.750");

            SigWasteRecord record = SigWasteRecord.create(
                    recordId, COMPANY_ID, PLANT_ID, AREA_ID, WASTE_TYPE_ID,
                    qty, recordedAt, USER_ID, "Tambor 2 - Viruta limpia"
            );

            assertThat(record.getId()).isEqualTo(recordId);
            assertThat(record.getCompanyId()).isEqualTo(COMPANY_ID);
            assertThat(record.getPlantId()).isEqualTo(PLANT_ID);
            assertThat(record.getAreaId()).isEqualTo(AREA_ID);
            assertThat(record.getWasteTypeId()).isEqualTo(WASTE_TYPE_ID);
            assertThat(record.getQuantity()).isEqualTo(qty);
            assertThat(record.getRecordedAt()).isEqualTo(recordedAt);
            assertThat(record.getRecordedByUserId()).isEqualTo(USER_ID);
            assertThat(record.getNotes()).isEqualTo("Tambor 2 - Viruta limpia");
            assertThat(record.getStatus()).isEqualTo(SigWasteStatus.GENERATED);
            assertThat(record.getDisposedAt()).isNull();
            assertThat(record.getDisposedByUserId()).isNull();
            assertThat(record.getCancelledAt()).isNull();
            assertThat(record.getCancelledByUserId()).isNull();
            assertThat(record.getCancellationReason()).isNull();
        }

        @Test
        @DisplayName("2.2 Rechaza cantidad <= 0 o nula")
        void rejectsZeroOrNegativeQuantity() {
            assertThatThrownBy(() -> SigWasteRecord.create(
                    UUID.randomUUID(), COMPANY_ID, PLANT_ID, null, WASTE_TYPE_ID,
                    BigDecimal.ZERO, Instant.now(), USER_ID, null
            )).isInstanceOf(InvalidWasteQuantityException.class)
                    .hasMessageContaining("quantity must be strictly greater than zero");

            assertThatThrownBy(() -> SigWasteRecord.create(
                    UUID.randomUUID(), COMPANY_ID, PLANT_ID, null, WASTE_TYPE_ID,
                    new BigDecimal("-1.500"), Instant.now(), USER_ID, null
            )).isInstanceOf(InvalidWasteQuantityException.class)
                    .hasMessageContaining("quantity must be strictly greater than zero");

            assertThatThrownBy(() -> SigWasteRecord.create(
                    UUID.randomUUID(), COMPANY_ID, PLANT_ID, null, WASTE_TYPE_ID,
                    null, Instant.now(), USER_ID, null
            )).isInstanceOf(NullPointerException.class)
                    .hasMessageContaining("quantity must not be null");
        }

        @Test
        @DisplayName("2.3 Rechaza identificadores obligatorios nulos")
        void rejectsNullIdentifiers() {
            assertThatThrownBy(() -> SigWasteRecord.create(
                    null, COMPANY_ID, PLANT_ID, null, WASTE_TYPE_ID,
                    new BigDecimal("10.0"), Instant.now(), USER_ID, null
            )).isInstanceOf(NullPointerException.class);

            assertThatThrownBy(() -> SigWasteRecord.create(
                    UUID.randomUUID(), null, PLANT_ID, null, WASTE_TYPE_ID,
                    new BigDecimal("10.0"), Instant.now(), USER_ID, null
            )).isInstanceOf(NullPointerException.class);

            assertThatThrownBy(() -> SigWasteRecord.create(
                    UUID.randomUUID(), COMPANY_ID, null, null, WASTE_TYPE_ID,
                    new BigDecimal("10.0"), Instant.now(), USER_ID, null
            )).isInstanceOf(NullPointerException.class);

            assertThatThrownBy(() -> SigWasteRecord.create(
                    UUID.randomUUID(), COMPANY_ID, PLANT_ID, null, null,
                    new BigDecimal("10.0"), Instant.now(), USER_ID, null
            )).isInstanceOf(NullPointerException.class);

            assertThatThrownBy(() -> SigWasteRecord.create(
                    UUID.randomUUID(), COMPANY_ID, PLANT_ID, null, WASTE_TYPE_ID,
                    new BigDecimal("10.0"), null, USER_ID, null
            )).isInstanceOf(NullPointerException.class);

            assertThatThrownBy(() -> SigWasteRecord.create(
                    UUID.randomUUID(), COMPANY_ID, PLANT_ID, null, WASTE_TYPE_ID,
                    new BigDecimal("10.0"), Instant.now(), null, null
            )).isInstanceOf(NullPointerException.class);
        }
    }

    @Nested
    @DisplayName("3. SigWasteRecord Lifecycle & Terminal States")
    class WasteRecordLifecycleTests {

        private SigWasteRecord createGeneratedRecord() {
            return SigWasteRecord.create(
                    UUID.randomUUID(), COMPANY_ID, PLANT_ID, AREA_ID, WASTE_TYPE_ID,
                    new BigDecimal("20.000"), Instant.now(), USER_ID, null
            );
        }

        @Test
        @DisplayName("3.1 GENERATED -> DISPOSED registra actor y timestamp terminal")
        void recordDisposalSuccess() {
            SigWasteRecord record = createGeneratedRecord();
            Instant disposedAt = Instant.now();

            record.recordDisposal(DISPOSER_ID, disposedAt);

            assertThat(record.getStatus()).isEqualTo(SigWasteStatus.DISPOSED);
            assertThat(record.getDisposedByUserId()).isEqualTo(DISPOSER_ID);
            assertThat(record.getDisposedAt()).isEqualTo(disposedAt);
        }

        @Test
        @DisplayName("3.2 GENERATED -> CANCELLED registra motivo obligatorio, actor y timestamp terminal")
        void cancelSuccess() {
            SigWasteRecord record = createGeneratedRecord();
            Instant cancelledAt = Instant.now();

            record.cancel(DISPOSER_ID, cancelledAt, "Error de pesaje en báscula 3: tara no descontada");

            assertThat(record.getStatus()).isEqualTo(SigWasteStatus.CANCELLED);
            assertThat(record.getCancelledByUserId()).isEqualTo(DISPOSER_ID);
            assertThat(record.getCancelledAt()).isEqualTo(cancelledAt);
            assertThat(record.getCancellationReason()).isEqualTo("Error de pesaje en báscula 3: tara no descontada");
        }

        @Test
        @DisplayName("3.3 cancel rechaza motivo nulo o en blanco (ADR-003)")
        void cancelRejectsBlankReason() {
            SigWasteRecord record = createGeneratedRecord();

            assertThatThrownBy(() -> record.cancel(DISPOSER_ID, Instant.now(), null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("cancellationReason must not be blank");

            assertThatThrownBy(() -> record.cancel(DISPOSER_ID, Instant.now(), "   "))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("cancellationReason must not be blank");
        }

        @Test
        @DisplayName("3.4 recordDisposal rechaza actor o fecha nulos")
        void disposalRejectsNulls() {
            SigWasteRecord record = createGeneratedRecord();

            assertThatThrownBy(() -> record.recordDisposal(null, Instant.now()))
                    .isInstanceOf(NullPointerException.class)
                    .hasMessageContaining("disposedByUserId must not be null");

            assertThatThrownBy(() -> record.recordDisposal(DISPOSER_ID, null))
                    .isInstanceOf(NullPointerException.class)
                    .hasMessageContaining("disposedAt must not be null");
        }

        @Test
        @DisplayName("3.5 Invariante terminal: DISPOSED no permite re-disposición ni cancelación")
        void disposedIsTerminal() {
            SigWasteRecord record = createGeneratedRecord();
            record.recordDisposal(DISPOSER_ID, Instant.now());

            assertThatThrownBy(() -> record.recordDisposal(DISPOSER_ID, Instant.now()))
                    .isInstanceOf(InvalidWasteOperationException.class)
                    .hasMessageContaining("Cannot dispose waste record in status: DISPOSED");

            assertThatThrownBy(() -> record.cancel(DISPOSER_ID, Instant.now(), "Motivo"))
                    .isInstanceOf(InvalidWasteOperationException.class)
                    .hasMessageContaining("Cannot cancel waste record in status: DISPOSED");
        }

        @Test
        @DisplayName("3.6 Invariante terminal: CANCELLED no permite disposición ni re-cancelación")
        void cancelledIsTerminal() {
            SigWasteRecord record = createGeneratedRecord();
            record.cancel(DISPOSER_ID, Instant.now(), "Motivo válido");

            assertThatThrownBy(() -> record.recordDisposal(DISPOSER_ID, Instant.now()))
                    .isInstanceOf(InvalidWasteOperationException.class)
                    .hasMessageContaining("Cannot dispose waste record in status: CANCELLED");

            assertThatThrownBy(() -> record.cancel(DISPOSER_ID, Instant.now(), "Otro motivo"))
                    .isInstanceOf(InvalidWasteOperationException.class)
                    .hasMessageContaining("Cannot cancel waste record in status: CANCELLED");
        }
    }
}
