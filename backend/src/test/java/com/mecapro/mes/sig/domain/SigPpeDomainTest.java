package com.mecapro.mes.sig.domain;

import com.mecapro.mes.sig.domain.exception.InvalidSigStateTransitionException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("SigPpeDefinition & SigPpeAssignment Domain Invariants Unit Tests")
class SigPpeDomainTest {

    private static final UUID COMPANY_ID = UUID.fromString("00000000-0000-0000-0000-000000000401");
    private static final UUID ITEM_ID = UUID.fromString("00000000-0000-0000-0000-000000000402");
    private static final UUID WORKER_ID = UUID.fromString("00000000-0000-0000-0000-000000000403");
    private static final UUID USER_ID = UUID.fromString("00000000-0000-0000-0000-000000000404");
    private static final UUID MOVEMENT_ID = UUID.fromString("00000000-0000-0000-0000-000000000405");

    @Nested
    @DisplayName("1. SigPpeDefinition Invariants")
    class DefinitionTests {

        @Test
        @DisplayName("1.1 Creación válida con o sin replacementDays")
        void validCreation() {
            UUID defId = UUID.randomUUID();
            SigPpeDefinition defWithDays = SigPpeDefinition.create(
                    defId, COMPANY_ID, ITEM_ID, 180, true, true
            );

            assertThat(defWithDays.getId()).isEqualTo(defId);
            assertThat(defWithDays.getCompanyId()).isEqualTo(COMPANY_ID);
            assertThat(defWithDays.getItemId()).isEqualTo(ITEM_ID);
            assertThat(defWithDays.getReplacementDays()).isEqualTo(180);
            assertThat(defWithDays.isRequiresReturn()).isTrue();
            assertThat(defWithDays.isActive()).isTrue();

            SigPpeDefinition defWithoutDays = SigPpeDefinition.create(
                    UUID.randomUUID(), COMPANY_ID, ITEM_ID, null, false, true
            );
            assertThat(defWithoutDays.getReplacementDays()).isNull();
            assertThat(defWithoutDays.isRequiresReturn()).isFalse();
        }

        @Test
        @DisplayName("1.2 Rechaza replacementDays <= 0")
        void rejectsNonPositiveReplacementDays() {
            assertThatThrownBy(() -> SigPpeDefinition.create(
                    UUID.randomUUID(), COMPANY_ID, ITEM_ID, 0, false, true
            )).isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("replacementDays must be greater than zero");

            assertThatThrownBy(() -> SigPpeDefinition.create(
                    UUID.randomUUID(), COMPANY_ID, ITEM_ID, -10, false, true
            )).isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("replacementDays must be greater than zero");
        }

        @Test
        @DisplayName("1.3 Rechaza campos obligatorios nulos")
        void rejectsNullIdentifiers() {
            assertThatThrownBy(() -> SigPpeDefinition.create(
                    null, COMPANY_ID, ITEM_ID, 90, false, true
            )).isInstanceOf(NullPointerException.class);

            assertThatThrownBy(() -> SigPpeDefinition.create(
                    UUID.randomUUID(), null, ITEM_ID, 90, false, true
            )).isInstanceOf(NullPointerException.class);

            assertThatThrownBy(() -> SigPpeDefinition.create(
                    UUID.randomUUID(), COMPANY_ID, null, 90, false, true
            )).isInstanceOf(NullPointerException.class);
        }

        @Test
        @DisplayName("1.4 Modificación de configuración preserva invariantes")
        void modificationPreservesInvariants() {
            SigPpeDefinition def = SigPpeDefinition.create(
                    UUID.randomUUID(), COMPANY_ID, ITEM_ID, 90, false, true
            );

            def.setReplacementDays(120);
            assertThat(def.getReplacementDays()).isEqualTo(120);

            def.setRequiresReturn(true);
            assertThat(def.isRequiresReturn()).isTrue();

            def.setActive(false);
            assertThat(def.isActive()).isFalse();

            assertThatThrownBy(() -> def.setReplacementDays(-1))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    @DisplayName("2. SigPpeAssignment Creation & Validation")
    class AssignmentCreationTests {

        @Test
        @DisplayName("2.1 Creación válida inicializa en ACTIVE con warehouseMovementId obligatorio")
        void validAssignmentCreation() {
            UUID assignmentId = UUID.randomUUID();
            Instant deliveredAt = Instant.now();
            LocalDate expiresAt = LocalDate.now().plusDays(180);

            SigPpeAssignment assignment = SigPpeAssignment.create(
                    assignmentId, COMPANY_ID, WORKER_ID, ITEM_ID, 2,
                    deliveredAt, expiresAt, USER_ID, MOVEMENT_ID, "Casco y protector"
            );

            assertThat(assignment.getId()).isEqualTo(assignmentId);
            assertThat(assignment.getCompanyId()).isEqualTo(COMPANY_ID);
            assertThat(assignment.getWorkerId()).isEqualTo(WORKER_ID);
            assertThat(assignment.getItemId()).isEqualTo(ITEM_ID);
            assertThat(assignment.getQuantity()).isEqualTo(2);
            assertThat(assignment.getDeliveredAt()).isEqualTo(deliveredAt);
            assertThat(assignment.getExpiresAt()).isEqualTo(expiresAt);
            assertThat(assignment.getDeliveredByUserId()).isEqualTo(USER_ID);
            assertThat(assignment.getWarehouseMovementId()).isEqualTo(MOVEMENT_ID);
            assertThat(assignment.getNotes()).isEqualTo("Casco y protector");
            assertThat(assignment.getStatus()).isEqualTo(SigPpeAssignmentStatus.ACTIVE);
        }

        @Test
        @DisplayName("2.2 Invariante ADR-004: warehouseMovementId es estrictamente obligatorio (NOT NULL)")
        void rejectsNullWarehouseMovementId() {
            assertThatThrownBy(() -> SigPpeAssignment.create(
                    UUID.randomUUID(), COMPANY_ID, WORKER_ID, ITEM_ID, 1,
                    Instant.now(), LocalDate.now().plusDays(30), USER_ID, null, "Sin salida"
            )).isInstanceOf(NullPointerException.class)
                    .hasMessageContaining("warehouseMovementId must not be null");
        }

        @Test
        @DisplayName("2.3 Rechaza cantidad <= 0 o referencias nulas")
        void rejectsInvalidQuantityOrNulls() {
            assertThatThrownBy(() -> SigPpeAssignment.create(
                    UUID.randomUUID(), COMPANY_ID, WORKER_ID, ITEM_ID, 0,
                    Instant.now(), null, USER_ID, MOVEMENT_ID, null
            )).isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("quantity must be greater than zero");

            assertThatThrownBy(() -> SigPpeAssignment.create(
                    UUID.randomUUID(), COMPANY_ID, null, ITEM_ID, 1,
                    Instant.now(), null, USER_ID, MOVEMENT_ID, null
            )).isInstanceOf(NullPointerException.class);

            assertThatThrownBy(() -> SigPpeAssignment.create(
                    UUID.randomUUID(), COMPANY_ID, WORKER_ID, null, 1,
                    Instant.now(), null, USER_ID, MOVEMENT_ID, null
            )).isInstanceOf(NullPointerException.class);
        }
    }

    @Nested
    @DisplayName("3. SigPpeAssignment Lifecycle & Effective Status")
    class AssignmentLifecycleTests {

        private SigPpeAssignment createActiveAssignment(LocalDate expiresAt) {
            return SigPpeAssignment.create(
                    UUID.randomUUID(), COMPANY_ID, WORKER_ID, ITEM_ID, 1,
                    Instant.now(), expiresAt, USER_ID, MOVEMENT_ID, null
            );
        }

        @Test
        @DisplayName("3.1 effectiveStatus deriva EXPIRED en tiempo real si expiresAt < today")
        void effectiveStatusDerivesExpired() {
            LocalDate today = LocalDate.of(2026, 9, 22);

            // Vigente: expiresAt en el futuro -> ACTIVE
            SigPpeAssignment valid = createActiveAssignment(today.plusDays(10));
            assertThat(valid.effectiveStatus(today)).isEqualTo(SigPpeEffectiveStatus.ACTIVE);

            // Mismo día: expiresAt == today -> ACTIVE (vence al día siguiente)
            SigPpeAssignment sameDay = createActiveAssignment(today);
            assertThat(sameDay.effectiveStatus(today)).isEqualTo(SigPpeEffectiveStatus.ACTIVE);

            // Vencido: expiresAt en el pasado -> EXPIRED
            SigPpeAssignment expired = createActiveAssignment(today.minusDays(1));
            assertThat(expired.effectiveStatus(today)).isEqualTo(SigPpeEffectiveStatus.EXPIRED);

            // Sin fecha de expiración -> siempre ACTIVE
            SigPpeAssignment noExpiration = createActiveAssignment(null);
            assertThat(noExpiration.effectiveStatus(today)).isEqualTo(SigPpeEffectiveStatus.ACTIVE);
        }

        @Test
        @DisplayName("3.2 markReturned transiciona a RETURNED y effectiveStatus permanece RETURNED aunque esté vencido")
        void markReturnedSemantics() {
            LocalDate today = LocalDate.of(2026, 9, 22);
            SigPpeAssignment assignment = createActiveAssignment(today.minusDays(5));

            assertThat(assignment.effectiveStatus(today)).isEqualTo(SigPpeEffectiveStatus.EXPIRED);

            assignment.markReturned();
            assertThat(assignment.getStatus()).isEqualTo(SigPpeAssignmentStatus.RETURNED);
            assertThat(assignment.effectiveStatus(today)).isEqualTo(SigPpeEffectiveStatus.RETURNED);
        }

        @Test
        @DisplayName("3.3 markReplaced transiciona a REPLACED y effectiveStatus permanece REPLACED")
        void markReplacedSemantics() {
            LocalDate today = LocalDate.of(2026, 9, 22);
            SigPpeAssignment assignment = createActiveAssignment(today.plusDays(30));

            assignment.markReplaced();
            assertThat(assignment.getStatus()).isEqualTo(SigPpeAssignmentStatus.REPLACED);
            assertThat(assignment.effectiveStatus(today)).isEqualTo(SigPpeEffectiveStatus.REPLACED);
        }

        @Test
        @DisplayName("3.4 Rechaza transiciones desde estados terminales (RETURNED o REPLACED)")
        void rejectsTransitionsFromTerminalStatuses() {
            SigPpeAssignment assignment = createActiveAssignment(null);
            assignment.markReturned();

            assertThatThrownBy(assignment::markReturned)
                    .isInstanceOf(InvalidSigStateTransitionException.class)
                    .hasMessageContaining("Cannot return PPE assignment with status: RETURNED");

            assertThatThrownBy(assignment::markReplaced)
                    .isInstanceOf(InvalidSigStateTransitionException.class)
                    .hasMessageContaining("Cannot replace PPE assignment with status: RETURNED");
        }

        @Test
        @DisplayName("3.5 effectiveStatus rechaza fecha nula")
        void effectiveStatusRejectsNullDate() {
            SigPpeAssignment assignment = createActiveAssignment(LocalDate.now());
            assertThatThrownBy(() -> assignment.effectiveStatus(null))
                    .isInstanceOf(NullPointerException.class)
                    .hasMessageContaining("today must not be null");
        }
    }
}
