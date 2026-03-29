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
public class DevSeedFlywayRunner {

  private final DataSource dataSource;
  private final boolean migrateAtStart;
  private final String location;
  private final String table;
  private final int personCount;
  private final int boonCount;
  private final int eventCount;

  @Inject
  public DevSeedFlywayRunner(
      DataSource dataSource,
      @ConfigProperty(name = "app.flyway.dev-seed.migrate-at-start", defaultValue = "false")
          boolean migrateAtStart,
      @ConfigProperty(
              name = "app.flyway.dev-seed.location",
              defaultValue = "classpath:db/migration/dev-seed")
          String location,
      @ConfigProperty(name = "app.flyway.dev-seed.table", defaultValue = "flyway_dev_seed_history")
          String table,
      @ConfigProperty(name = "app.flyway.dev-seed.person-count", defaultValue = "40")
          int personCount,
      @ConfigProperty(name = "app.flyway.dev-seed.boon-count", defaultValue = "14")
          int boonCount,
      @ConfigProperty(name = "app.flyway.dev-seed.event-count", defaultValue = "16")
          int eventCount) {
    this.dataSource = dataSource;
    this.migrateAtStart = migrateAtStart;
    this.location = location;
    this.table = table;
    this.personCount = personCount;
    this.boonCount = boonCount;
    this.eventCount = eventCount;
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
        .placeholders(
            java.util.Map.of(
                "person_count", Integer.toString(personCount),
                "boon_count", Integer.toString(boonCount),
                "event_count", Integer.toString(eventCount)))
        .validateMigrationNaming(true)
        .load()
        .migrate();
  }
}
