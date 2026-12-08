package com.mecapro.mes.sig.application;

import com.mecapro.mes.infrastructure.PostgresContainerBase;
import com.mecapro.mes.sig.application.command.CreateCorrectiveActionCommand;
import com.mecapro.mes.sig.application.command.CreateEventCommand;
import com.mecapro.mes.sig.application.dto.SigCorrectiveActionDto;
import com.mecapro.mes.sig.application.dto.SigEventDto;
import com.mecapro.mes.sig.domain.SigCorrectiveActionStatus;
import com.mecapro.mes.sig.domain.SigEventStatus;
import com.mecapro.mes.sig.domain.SigEventType;
import com.mecapro.mes.sig.domain.SigSeverity;
import com.mecapro.mes.sig.domain.exception.PendingCorrectiveActionsException;
import com.mecapro.mes.sig.infrastructure.persistence.SigEventJpaEntity;
import com.mecapro.mes.sig.infrastructure.persistence.SigEventJpaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Fase 9 — SIG: Event Lifecycle & Closure Validation Integration Test")
class SigEventClosureIT extends PostgresContainerBase {

    @Autowired
    private SigEventApplicationService eventService;

    @Autowired
    private SigCorrectiveActionApplicationService actionService;

    @Autowired
    private SigEventJpaRepository eventRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private UUID companyId;
    private UUID plantId;
    private UUID workerId;
    private UUID userId;

    @BeforeEach
    void setUpTestData() {
        companyId = UUID.randomUUID();
        plantId = UUID.randomUUID();
        workerId = UUID.randomUUID();
        userId = UUID.randomUUID();

        Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);

        // 1. Company
        jdbcTemplate.update(
                "INSERT INTO app.companies (id, code, name, active, created_at, updated_at) VALUES (?, ?, ?, true, ?, ?)",
                companyId, "CMP-" + companyId.toString().substring(0, 8), "Closure Test Co", Timestamp.from(now), Timestamp.from(now)
        );

        // 2. Plant
        jdbcTemplate.update(
                "INSERT INTO app.plants (id, company_id, code, name, status, created_at, updated_at) VALUES (?, ?, ?, ?, 'ACTIVA', ?, ?)",
                plantId, companyId, "PL-" + plantId.toString().substring(0, 8), "Closure Plant", Timestamp.from(now), Timestamp.from(now)
        );

        // 3. Worker
        jdbcTemplate.update(
                "INSERT INTO app.workers (id, company_id, employee_code, first_name, last_name, document_number, active, created_at, updated_at) " +
                        "VALUES (?, ?, ?, 'Juan', 'Perez', '77889900', true, ?, ?)",
                workerId, companyId, "WRK-" + workerId.toString().substring(0, 8), Timestamp.from(now), Timestamp.from(now)
        );

        // 4. User
        jdbcTemplate.update(
                "INSERT INTO app.users (id, company_id, username, password_hash, status, created_at, updated_at) " +
                        "VALUES (?, ?, ?, 'pwd_dummy', 'ACTIVE', ?, ?)",
                userId, companyId, "usr." + userId.toString().substring(0, 8), Timestamp.from(now), Timestamp.from(now)
        );
    }

    @Test
    @DisplayName("Event closure is denied while actions are unresolved; succeeds once actions are verified")
    void closeEvent_deniedWithUnresolvedActions_succeedsWhenVerified() {
        Instant now = Instant.now();

        // 1. Create Event -> REPORTED
        CreateEventCommand eventCmd = new CreateEventCommand(
                companyId, plantId, null, null, null, workerId, userId,
                SigEventType.INCIDENT, SigSeverity.HIGH, now.minusSeconds(7200),
                "Hand entrapment risk", "Worker glove caught on roller", "Emergency stop triggered"
        );
        SigEventDto event = eventService.createEvent(eventCmd);
        final UUID eventId = event.id();
        assertThat(event.status()).isEqualTo(SigEventStatus.REPORTED);

        // 2. Start Investigation -> UNDER_INVESTIGATION
        event = eventService.startInvestigation(eventId, userId);
        assertThat(event.status()).isEqualTo(SigEventStatus.UNDER_INVESTIGATION);

        // 3. Require Actions -> ACTIONS_PENDING
        event = eventService.requireActions(eventId);
        assertThat(event.status()).isEqualTo(SigEventStatus.ACTIONS_PENDING);

        // 4. Create Action -> PENDING
        CreateCorrectiveActionCommand actionCmd = new CreateCorrectiveActionCommand(
                eventId, "Install protective interlock barrier", workerId, userId, LocalDate.of(2026, 10, 15)
        );
        SigCorrectiveActionDto action = actionService.createAction(actionCmd);
        assertThat(action.status()).isEqualTo(SigCorrectiveActionStatus.PENDING);

        // 5. Attempt close -> FAILS because action is PENDING
        assertThatThrownBy(() -> eventService.closeEvent(eventId, userId))
                .isInstanceOf(PendingCorrectiveActionsException.class);

        // 6. Start action -> IN_PROGRESS
        action = actionService.startAction(action.id());
        assertThat(action.status()).isEqualTo(SigCorrectiveActionStatus.IN_PROGRESS);

        // Attempt close -> FAILS because action is IN_PROGRESS
        assertThatThrownBy(() -> eventService.closeEvent(eventId, userId))
                .isInstanceOf(PendingCorrectiveActionsException.class);

        // 7. Complete action -> COMPLETED
        action = actionService.completeAction(action.id());
        assertThat(action.status()).isEqualTo(SigCorrectiveActionStatus.COMPLETED);

        // Attempt close -> FAILS because action is COMPLETED but not yet VERIFIED
        assertThatThrownBy(() -> eventService.closeEvent(eventId, userId))
                .isInstanceOf(PendingCorrectiveActionsException.class);

        // 8. Verify action -> VERIFIED
        action = actionService.verifyAction(action.id(), userId, "Interlock installed and tested successfully");
        assertThat(action.status()).isEqualTo(SigCorrectiveActionStatus.VERIFIED);

        // 9. Now close event -> SUCCEEDS!
        SigEventDto closedEvent = eventService.closeEvent(eventId, userId);
        assertThat(closedEvent.status()).isEqualTo(SigEventStatus.CLOSED);
        assertThat(closedEvent.closedAt()).isNotNull();

        // 10. Verify persisted event state in DB
        SigEventJpaEntity persisted = eventRepository.findById(eventId).orElseThrow();
        assertThat(persisted.getStatus()).isEqualTo(SigEventStatus.CLOSED);
        assertThat(persisted.getClosedAt()).isNotNull();
    }
}
