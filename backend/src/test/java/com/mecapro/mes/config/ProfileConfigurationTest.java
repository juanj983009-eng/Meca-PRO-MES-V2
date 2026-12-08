package com.mecapro.mes.config;

import com.mecapro.mes.MecaProMesApplication;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProfileConfigurationTest {

    @Test
    void localProfileResolvesSafeDatabaseDefaults() {
        contextRunnerFor("local").run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context.getEnvironment().getProperty("spring.datasource.url"))
                    .isEqualTo("jdbc:postgresql://localhost:5432/mecapro");
            assertThat(context.getEnvironment().getProperty("spring.datasource.username"))
                    .isEqualTo("mecapro");
            assertThat(context.getEnvironment().getProperty("spring.datasource.password"))
                    .isEqualTo("mecapro_local");
        });
    }

    @Test
    void prodProfileRequiresDatabaseEnvironmentVariables() {
        contextRunnerFor("prod").run(context -> {
            assertThat(context).hasNotFailed();
            assertThatThrownBy(() -> context.getEnvironment().getRequiredProperty("spring.datasource.url"))
                    .hasMessageContaining("DB_HOST");
            assertThatThrownBy(() -> context.getEnvironment().getRequiredProperty("spring.datasource.username"))
                    .hasMessageContaining("DB_USER");
            assertThatThrownBy(() -> context.getEnvironment().getRequiredProperty("spring.datasource.password"))
                    .hasMessageContaining("DB_PASSWORD");
        });
    }

    @Test
    void prodApplicationFailsAtStartupWithoutDatabaseEnvironmentVariables() {
        SpringApplication application = new SpringApplication(MecaProMesApplication.class);
        application.setWebApplicationType(WebApplicationType.NONE);
        application.setEnvironment(new MockEnvironment()
                .withProperty("spring.profiles.active", "prod"));

        assertThatThrownBy(() -> {
            try (ConfigurableApplicationContext ignored = application.run()) {
                // A successful start violates prod fail-fast.
            }
        }).rootCause()
                .hasMessageContaining("${DB_HOST}")
                .hasMessageContaining("${DB_PORT}")
                .hasMessageContaining("${DB_NAME}");
    }

    private ApplicationContextRunner contextRunnerFor(String profile) {
        MockEnvironment environment = new MockEnvironment()
                .withProperty("spring.profiles.active", profile);

        return new ApplicationContextRunner(() -> {
            AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext();
            context.setEnvironment(environment);
            return context;
        }).withInitializer(new ConfigDataApplicationContextInitializer());
    }
}
