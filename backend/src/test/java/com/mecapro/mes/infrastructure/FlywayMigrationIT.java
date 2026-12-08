package com.mecapro.mes.infrastructure;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;

class FlywayMigrationIT extends PostgresContainerBase {

    @Autowired
    private Flyway flyway;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void migratesAppSchemaAndRecordsV1ToV4() {
        Integer appSchemaCount = jdbcTemplate.queryForObject(
                "select count(*) from information_schema.schemata where schema_name = 'app'", Integer.class);
        Integer v1HistoryCount = jdbcTemplate.queryForObject(
                "select count(*) from public.flyway_schema_history where version = '1' and success", Integer.class);
        Integer v2HistoryCount = jdbcTemplate.queryForObject(
                "select count(*) from public.flyway_schema_history where version = '2' and success", Integer.class);
        Integer v3HistoryCount = jdbcTemplate.queryForObject(
                "select count(*) from public.flyway_schema_history where version = '3' and success", Integer.class);
        Integer v4HistoryCount = jdbcTemplate.queryForObject(
                "select count(*) from public.flyway_schema_history where version = '4' and success", Integer.class);
        Integer mesTableCount = jdbcTemplate.queryForObject(
                "select count(*) from information_schema.tables where table_schema = 'app' and table_type = 'BASE TABLE'",
                Integer.class);

        assertThat(appSchemaCount).isOne();
        assertThat(v1HistoryCount).isOne();
        assertThat(v2HistoryCount).isOne();
        assertThat(v3HistoryCount).isOne();
        assertThat(v4HistoryCount).isOne();
        assertThat(mesTableCount).isGreaterThanOrEqualTo(25);
        assertThat(flyway.migrate().migrationsExecuted).isZero();
    }
}
