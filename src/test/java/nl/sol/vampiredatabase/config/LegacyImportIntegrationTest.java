package nl.sol.vampiredatabase.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import javax.sql.DataSource;
import nl.sol.vampiredatabase.testing.PostgresTestResource;
import org.flywaydb.core.api.FlywayException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

@QuarkusTest
@QuarkusTestResource(PostgresTestResource.class)
class LegacyImportIntegrationTest {
  private final DataSource dataSource;

  LegacyImportIntegrationTest(DataSource dataSource) {
    this.dataSource = dataSource;
  }

  @TempDir Path directory;

  @Test
  void externalChainUsesSeparateHistoryAndValidatesAppliedChecksums() throws Exception {
    Path first = directory.resolve("V1__import_legacy_dump.sql");
    Files.writeString(first, "CREATE TABLE synthetic_legacy_marker (value TEXT NOT NULL);");
    Files.writeString(
        directory.resolve("V2__convert_legacy_private_security_to_privacy.sql"),
        "INSERT INTO synthetic_legacy_marker VALUES ('invented fixture');");
    var runner =
        new LegacyImportFlywayRunner(
            dataSource,
            true,
            Optional.of("filesystem:" + directory),
            "flyway_synthetic_import_history");
    long schemaMigrations = count("flyway_schema_history");
    runner.onStart(null);
    runner.onStart(null);
    assertEquals(1, count("synthetic_legacy_marker"));
    assertEquals(3, count("flyway_synthetic_import_history")); // baseline zero + two migrations
    assertEquals(schemaMigrations, count("flyway_schema_history"));
    Files.writeString(first, "CREATE TABLE synthetic_legacy_marker (value TEXT);");
    assertThrows(FlywayException.class, () -> runner.onStart(null));
  }

  private long count(String table) throws Exception {
    try (var connection = dataSource.getConnection();
        var statement = connection.createStatement();
        var rows = statement.executeQuery("SELECT count(*) FROM " + table)) {
      rows.next();
      return rows.getLong(1);
    }
  }
}
