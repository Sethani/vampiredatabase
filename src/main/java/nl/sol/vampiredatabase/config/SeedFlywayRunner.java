package nl.sol.vampiredatabase.config;

import io.quarkus.runtime.StartupEvent;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.inject.Inject;
import javax.sql.DataSource;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationVersion;

@ApplicationScoped
public class SeedFlywayRunner {

  private final DataSource dataSource;
  private final boolean migrateAtStart;
  private final String location;
  private final String table;

  @Inject
  public SeedFlywayRunner(
      DataSource dataSource,
      @ConfigProperty(name = "app.flyway.seed.migrate-at-start", defaultValue = "true")
          boolean migrateAtStart,
      @ConfigProperty(name = "app.flyway.seed.location", defaultValue = "classpath:db/migration/seed")
          String location,
      @ConfigProperty(name = "app.flyway.seed.table", defaultValue = "flyway_seed_history")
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

    Flyway.configure()
        .dataSource(dataSource)
        .locations(location)
        .table(table)
        .baselineOnMigrate(true)
        .baselineVersion(MigrationVersion.fromVersion("0"))
        .validateMigrationNaming(true)
        .load()
        .migrate();
  }
}
