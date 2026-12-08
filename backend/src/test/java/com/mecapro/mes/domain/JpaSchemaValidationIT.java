package com.mecapro.mes.domain;

import com.mecapro.mes.infrastructure.PostgresContainerBase;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Task 3 - JPA Schema Validation Integration Test")
class JpaSchemaValidationIT extends PostgresContainerBase {

    @Autowired
    private ApplicationContext applicationContext;

    @Autowired
    private EntityManager entityManager;

    @Test
    @DisplayName("Spring Boot ApplicationContext starts cleanly with ddl-auto=validate against schema app")
    void applicationContextLoadsAndValidatesSchema() {
        assertThat(applicationContext).isNotNull();
        assertThat(entityManager).isNotNull();
        assertThat(entityManager.isOpen()).isTrue();
    }
}
