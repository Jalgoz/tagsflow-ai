package com.tagsflow.backend;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = {
    "spring.flyway.locations=classpath:db/compat-migration",
    "spring.jpa.hibernate.ddl-auto=none"
})
@Testcontainers
class Postgres18FlywayCompatIT {

    private static final String POSTGRES_IMAGE = "postgres:18.3-alpine";
    private static final int EXPECTED_POSTGRES_MAJOR = 18;
    private static final Path MAIN_MIGRATION_DIR = Path.of("src", "main", "resources", "db", "migration");

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer(POSTGRES_IMAGE);

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @Test
    void runsFlywayAgainstPostgres18RollsBackTransactionsAndKeepsMainMigrationsEmpty() throws IOException {
        Integer majorVersion = jdbcTemplate.queryForObject(
            "SELECT current_setting('server_version_num')::int / 10000",
            Integer.class
        );
        assertThat(majorVersion).isEqualTo(EXPECTED_POSTGRES_MAJOR);

        List<Map<String, Object>> historyRows = jdbcTemplate.queryForList(
            "SELECT script, success FROM flyway_schema_history WHERE version = '1'"
        );
        assertThat(historyRows).hasSize(1);
        assertThat(historyRows.get(0).get("script")).isEqualTo("V1__compat_probe.sql");
        assertThat(historyRows.get(0).get("success")).isEqualTo(Boolean.TRUE);

        UUID probeId = UUID.randomUUID();
        transactionTemplate.executeWithoutResult(status -> {
            jdbcTemplate.update(
                "INSERT INTO compat_probe_entries (id, label) VALUES (?, ?)",
                probeId,
                "ephemeral-compat-probe"
            );
            Integer inTxCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM compat_probe_entries WHERE id = ?",
                Integer.class,
                probeId
            );
            assertThat(inTxCount).isEqualTo(1);
            status.setRollbackOnly();
        });

        Integer postRollbackCount = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM compat_probe_entries WHERE id = ?",
            Integer.class,
            probeId
        );
        assertThat(postRollbackCount).isZero();

        if (Files.exists(MAIN_MIGRATION_DIR)) {
            try (Stream<Path> migrationFiles = Files.walk(MAIN_MIGRATION_DIR)) {
                List<Path> sqlFiles = migrationFiles
                    .filter(Files::isRegularFile)
                    .filter(path -> path.toString().endsWith(".sql"))
                    .toList();
                assertThat(sqlFiles).isEmpty();
            }
        }
    }
}
