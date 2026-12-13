package nl.sol.vampiredatabase.config;

import io.quarkus.runtime.StartupEvent;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.inject.Inject;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import javax.sql.DataSource;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationVersion;

@ApplicationScoped
public class LegacyImportFlywayRunner {

  private final DataSource dataSource;
  private final boolean migrateAtStart;
  private final Optional<String> location;
  private final String table;

  @Inject
  public LegacyImportFlywayRunner(
      DataSource dataSource,
      @ConfigProperty(name = "app.flyway.legacy-import.migrate-at-start", defaultValue = "false")
          boolean migrateAtStart,
      @ConfigProperty(name = "app.flyway.legacy-import.location") Optional<String> location,
      @ConfigProperty(
              name = "app.flyway.legacy-import.table",
              defaultValue = "flyway_legacy_history")
          String table) {
    this.dataSource = dataSource;
    this.migrateAtStart = migrateAtStart;
    this.location = location;
    this.table = table;
  }

  void onStart(@Observes StartupEvent event) {
    if (!migrateAtStart) {
      return;
    }

    String externalLocation = externalLocation(location);
    Flyway.configure()
        .dataSource(dataSource)
        .locations(externalLocation)
        .failOnMissingLocations(true)
        .table(table)
        .baselineOnMigrate(true)
        .baselineVersion(MigrationVersion.fromVersion("0"))
        .validateMigrationNaming(true)
        .load()
        .migrate();
  }

  static String externalLocation(Optional<String> configured) {
    String location = configured.orElse("");
    if (!location.startsWith("filesystem:")
        || !Files.isDirectory(Path.of(location.substring("filesystem:".length())))
        || !Files.isReadable(Path.of(location.substring("filesystem:".length())))) {
      throw new IllegalStateException(
          "Legacy import requires an explicit readable filesystem migration directory");
    }
    Path directory = Path.of(location.substring("filesystem:".length()));
    for (String migration :
        new String[] {
          "V1__import_legacy_dump.sql", "V2__convert_legacy_private_security_to_privacy.sql"
        }) {
      if (!Files.isRegularFile(directory.resolve(migration))
          || !Files.isReadable(directory.resolve(migration))) {
        throw new IllegalStateException(
            "Legacy import requires the complete external migration chain");
      }
    }
    return location;
  }
}
