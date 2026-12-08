package com.mecapro.mes.error;

import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import static org.assertj.core.api.Assertions.assertThat;

class ApiProblemFactoryTest {
    @Test void createsRfc9457ProblemWithStableCodeAndUtcTimestamp() {
        ApiProblemFactory factory = new ApiProblemFactory(Clock.fixed(Instant.parse("2026-09-17T20:00:00Z"), ZoneOffset.UTC));
        var problem = factory.create(HttpStatus.NOT_FOUND, ProblemCode.RESOURCE_NOT_FOUND, "Resource was not found", URI.create("/test-fixtures/missing"));
        assertThat(problem.getStatus()).isEqualTo(404);
        assertThat(problem.getProperties()).containsEntry("code", "RESOURCE_NOT_FOUND").containsEntry("timestamp", "2026-09-17T20:00:00Z");
    }
}
