package com.mecapro.mes.db;

import com.mecapro.mes.infrastructure.PostgresContainerBase;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.output.MigrateResult;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.postgresql.util.PSQLException;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Fase 8 — V7 to V8 Multi-Company Migration & Trigger Removal IT")
class Phase8V7ToV8MigrationIT extends PostgresContainerBase {

    private static final String MIGRATION_DB_NAME = "v7_to_v8_migration_test";
    private String migrationDbUrl;

    @BeforeEach
    void setUpDatabase() throws Exception {
        migrationDbUrl = String.format("jdbc:postgresql://%s:%d/%s",
                POSTGRES.getHost(), POSTGRES.getMappedPort(5432), MIGRATION_DB_NAME);

        try (Connection adminConn = DriverManager.getConnection(
                POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
             Statement stmt = adminConn.createStatement()) {
            stmt.execute("DROP DATABASE IF EXISTS " + MIGRATION_DB_NAME + " WITH (FORCE)");
            stmt.execute("CREATE DATABASE " + MIGRATION_DB_NAME);
        }
    }

    @AfterEach
    void tearDownDatabase() throws Exception {
        try (Connection adminConn = DriverManager.getConnection(
                POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
             Statement stmt = adminConn.createStatement()) {
            stmt.execute("DROP DATABASE IF EXISTS " + MIGRATION_DB_NAME + " WITH (FORCE)");
        }
    }

    @Test
    @DisplayName("Migrates historical multi-company WorkOrders from V7 to V8 with deterministic Items and no trigger")
    void testV7ToV8MultiCompanyMigration() throws Exception {
        // 1. Run Flyway migration up to version 7
        Flyway flywayV7 = Flyway.configure()
                .dataSource(migrationDbUrl, POSTGRES.getUsername(), POSTGRES.getPassword())
                .locations("classpath:db/migration")
                .target("7")
                .load();

        MigrateResult resultV7 = flywayV7.migrate();
        assertThat(resultV7.success).isTrue();

        // 2. Insert historical pre-V8 multi-company data into V7 schema (no item_id column in work_orders)
        UUID companyAId = UUID.fromString("00000000-0000-0000-0000-000000000001");
        String companyACode = "CMP-MECA-01";
        UUID plantAId = UUID.randomUUID();
        UUID userAId = UUID.randomUUID();
        UUID woA1Id = UUID.randomUUID();
        UUID woA2Id = UUID.randomUUID();

        UUID companyBId = UUID.randomUUID();
        String companyBCode = "CMP-ACME";
        UUID plantBId = UUID.randomUUID();
        UUID userBId = UUID.randomUUID();
        UUID woB1Id = UUID.randomUUID();

        Timestamp now = Timestamp.from(Instant.now());

        try (Connection conn = DriverManager.getConnection(migrationDbUrl, POSTGRES.getUsername(), POSTGRES.getPassword())) {
            // Company A setup
            try (PreparedStatement stmt = conn.prepareStatement(
                    "INSERT INTO app.companies (id, code, name, active, created_at, updated_at) VALUES (?, ?, ?, true, ?, ?)")) {
                stmt.setObject(1, companyAId);
                stmt.setString(2, companyACode);
                stmt.setString(3, "Meca-PRO Demo");
                stmt.setTimestamp(4, now);
                stmt.setTimestamp(5, now);
                stmt.executeUpdate();

                stmt.setObject(1, companyBId);
                stmt.setString(2, companyBCode);
                stmt.setString(3, "ACME Corp");
                stmt.setTimestamp(4, now);
                stmt.setTimestamp(5, now);
                stmt.executeUpdate();
            }

            // Plants
            try (PreparedStatement stmt = conn.prepareStatement(
                    "INSERT INTO app.plants (id, company_id, code, name, status, created_at, updated_at) VALUES (?, ?, ?, ?, 'ACTIVA', ?, ?)")) {
                stmt.setObject(1, plantAId);
                stmt.setObject(2, companyAId);
                stmt.setString(3, "PLANT-A");
                stmt.setString(4, "Plant A");
                stmt.setTimestamp(5, now);
                stmt.setTimestamp(6, now);
                stmt.executeUpdate();

                stmt.setObject(1, plantBId);
                stmt.setObject(2, companyBId);
                stmt.setString(3, "PLANT-B");
                stmt.setString(4, "Plant B");
                stmt.setTimestamp(5, now);
                stmt.setTimestamp(6, now);
                stmt.executeUpdate();
            }

            // Users
            try (PreparedStatement stmt = conn.prepareStatement(
                    "INSERT INTO app.users (id, company_id, username, password_hash, status, created_at, updated_at) VALUES (?, ?, ?, 'hash', 'ACTIVE', ?, ?)")) {
                stmt.setObject(1, userAId);
                stmt.setObject(2, companyAId);
                stmt.setString(3, "user.a");
                stmt.setTimestamp(4, now);
                stmt.setTimestamp(5, now);
                stmt.executeUpdate();

                stmt.setObject(1, userBId);
                stmt.setObject(2, companyBId);
                stmt.setString(3, "user.b");
                stmt.setTimestamp(4, now);
                stmt.setTimestamp(5, now);
                stmt.executeUpdate();
            }

            // Historical WorkOrders (V7 schema - without item_id column)
            try (PreparedStatement stmt = conn.prepareStatement(
                    "INSERT INTO app.work_orders (" +
                            "id, company_id, plant_id, code, origin, description, " +
                            "requested_qty, unit_of_measure, created_by, status, created_at, updated_at, version" +
                            ") VALUES (?, ?, ?, ?, 'INTERNAL', 'OT Histórica', 10.000, 'UND', ?, 'DRAFT', ?, ?, 0)")) {
                // WO A1
                stmt.setObject(1, woA1Id);
                stmt.setObject(2, companyAId);
                stmt.setObject(3, plantAId);
                stmt.setString(4, "OT-HIST-A-001");
                stmt.setObject(5, userAId);
                stmt.setTimestamp(6, now);
                stmt.setTimestamp(7, now);
                stmt.executeUpdate();

                // WO A2
                stmt.setObject(1, woA2Id);
                stmt.setObject(2, companyAId);
                stmt.setObject(3, plantAId);
                stmt.setString(4, "OT-HIST-A-002");
                stmt.setObject(5, userAId);
                stmt.setTimestamp(6, now);
                stmt.setTimestamp(7, now);
                stmt.executeUpdate();

                // WO B1
                stmt.setObject(1, woB1Id);
                stmt.setObject(2, companyBId);
                stmt.setObject(3, plantBId);
                stmt.setString(4, "OT-HIST-B-001");
                stmt.setObject(5, userBId);
                stmt.setTimestamp(6, now);
                stmt.setTimestamp(7, now);
                stmt.executeUpdate();
            }
        }

        // 3. Execute Flyway migration up to version 8 (warehouse schema + multi-company backfill)
        Flyway flywayV8 = Flyway.configure()
                .dataSource(migrationDbUrl, POSTGRES.getUsername(), POSTGRES.getPassword())
                .locations("classpath:db/migration")
                .target("8")
                .load();

        MigrateResult resultV8 = flywayV8.migrate();
        assertThat(resultV8.success).isTrue();
        assertThat(resultV8.migrationsExecuted).isGreaterThanOrEqualTo(1);

        // 4. Verify post-migration state
        try (Connection conn = DriverManager.getConnection(migrationDbUrl, POSTGRES.getUsername(), POSTGRES.getPassword())) {
            // Verify NO work order has item_id IS NULL
            try (Statement stmt = conn.createStatement();
                 ResultSet rs = stmt.executeQuery("SELECT count(*) FROM app.work_orders WHERE item_id IS NULL")) {
                assertThat(rs.next()).isTrue();
                assertThat(rs.getInt(1)).isZero();
            }

            // Verify Company A WorkOrders received DEMO item
            UUID expectedItemAId = UUID.fromString("00000000-0000-0000-0000-000000000001");
            try (PreparedStatement stmt = conn.prepareStatement(
                    "SELECT item_id FROM app.work_orders WHERE company_id = ?")) {
                stmt.setObject(1, companyAId);
                try (ResultSet rs = stmt.executeQuery()) {
                    while (rs.next()) {
                        UUID actualItemId = rs.getObject(1, UUID.class);
                        assertThat(actualItemId).isEqualTo(expectedItemAId);
                    }
                }
            }

            // Verify Item A properties in app.items
            try (PreparedStatement stmt = conn.prepareStatement(
                    "SELECT company_id, code, item_type FROM app.items WHERE id = ?")) {
                stmt.setObject(1, expectedItemAId);
                try (ResultSet rs = stmt.executeQuery()) {
                    assertThat(rs.next()).isTrue();
                    assertThat(rs.getObject("company_id", UUID.class)).isEqualTo(companyAId);
                    assertThat(rs.getString("code")).isEqualTo("ITEM-DEMO-001");
                    assertThat(rs.getString("item_type")).isEqualTo("FINISHED_GOOD");
                }
            }

            // Verify Company B WorkOrder received deterministic Item B
            UUID actualItemBId;
            try (PreparedStatement stmt = conn.prepareStatement(
                    "SELECT item_id FROM app.work_orders WHERE id = ?")) {
                stmt.setObject(1, woB1Id);
                try (ResultSet rs = stmt.executeQuery()) {
                    assertThat(rs.next()).isTrue();
                    actualItemBId = rs.getObject(1, UUID.class);
                    assertThat(actualItemBId).isNotNull();
                    assertThat(actualItemBId).isNotEqualTo(expectedItemAId);
                }
            }

            // Verify Item B belongs to Company B and has deterministically generated code
            try (PreparedStatement stmt = conn.prepareStatement(
                    "SELECT company_id, code, item_type FROM app.items WHERE id = ?")) {
                stmt.setObject(1, actualItemBId);
                try (ResultSet rs = stmt.executeQuery()) {
                    assertThat(rs.next()).isTrue();
                    assertThat(rs.getObject("company_id", UUID.class)).isEqualTo(companyBId);
                    assertThat(rs.getString("code")).startsWith("ITEM-BF-");
                    assertThat(rs.getString("item_type")).isEqualTo("FINISHED_GOOD");
                }
            }

            // 5. Verify trigger removal: no auto-item trigger exists in the database
            try (PreparedStatement stmt = conn.prepareStatement(
                    "SELECT count(*) FROM information_schema.triggers WHERE trigger_name = 'trg_work_orders_ensure_item'")) {
                try (ResultSet rs = stmt.executeQuery()) {
                    assertThat(rs.next()).isTrue();
                    assertThat(rs.getInt(1)).isZero();
                }
            }

            try (PreparedStatement stmt = conn.prepareStatement(
                    "SELECT count(*) FROM pg_proc WHERE proname = 'fn_work_orders_ensure_item'")) {
                try (ResultSet rs = stmt.executeQuery()) {
                    assertThat(rs.next()).isTrue();
                    assertThat(rs.getInt(1)).isZero();
                }
            }

            // 6. Negative insert verification on V8 schema:
            // a) Insert without item_id must fail (NOT NULL constraint)
            UUID newWoWithoutItemId = UUID.randomUUID();
            try (PreparedStatement stmt = conn.prepareStatement(
                    "INSERT INTO app.work_orders (" +
                            "id, company_id, plant_id, code, origin, description, " +
                            "requested_qty, unit_of_measure, created_by, status, created_at, updated_at, version" +
                            ") VALUES (?, ?, ?, 'OT-NO-ITEM', 'INTERNAL', 'Desc', 1.000, 'UND', ?, 'DRAFT', ?, ?, 0)")) {
                stmt.setObject(1, newWoWithoutItemId);
                stmt.setObject(2, companyAId);
                stmt.setObject(3, plantAId);
                stmt.setObject(4, userAId);
                stmt.setTimestamp(5, now);
                stmt.setTimestamp(6, now);

                assertThatThrownBy(stmt::executeUpdate)
                        .isInstanceOf(PSQLException.class)
                        .hasMessageContaining("null value in column \"item_id\"");
            }

            // b) Insert with non-existent item_id must fail (FK violation)
            UUID nonExistentItemId = UUID.randomUUID();
            UUID newWoWithBadItemId = UUID.randomUUID();
            try (PreparedStatement stmt = conn.prepareStatement(
                    "INSERT INTO app.work_orders (" +
                            "id, company_id, plant_id, item_id, code, origin, description, " +
                            "requested_qty, unit_of_measure, created_by, status, created_at, updated_at, version" +
                            ") VALUES (?, ?, ?, ?, 'OT-BAD-ITEM', 'INTERNAL', 'Desc', 1.000, 'UND', ?, 'DRAFT', ?, ?, 0)")) {
                stmt.setObject(1, newWoWithBadItemId);
                stmt.setObject(2, companyAId);
                stmt.setObject(3, plantAId);
                stmt.setObject(4, nonExistentItemId);
                stmt.setObject(5, userAId);
                stmt.setTimestamp(6, now);
                stmt.setTimestamp(7, now);

                assertThatThrownBy(stmt::executeUpdate)
                        .isInstanceOf(PSQLException.class)
                        .hasMessageContaining("fk_work_orders_item");
            }
        }
    }
}
