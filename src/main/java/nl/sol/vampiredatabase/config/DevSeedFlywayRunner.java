package nl.sol.vampiredatabase.config;

import io.quarkus.runtime.StartupEvent;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.inject.Inject;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import javax.sql.DataSource;
import nl.sol.vampiredatabase.auth.service.PasswordService;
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
  private final Optional<String> seededUsername;
  private final Optional<String> seededPassword;
  private final Optional<String> seededEmail;
  private final PasswordService passwordService;

  @Inject
  public DevSeedFlywayRunner(
      DataSource dataSource,
      PasswordService passwordService,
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
          int eventCount,
      @ConfigProperty(name = "dev.seeded.user") Optional<String> seededUsername,
      @ConfigProperty(name = "dev.seeded.password") Optional<String> seededPassword,
      @ConfigProperty(name = "dev.seeded.email") Optional<String> seededEmail) {
    this.dataSource = dataSource;
    this.passwordService = passwordService;
    this.migrateAtStart = migrateAtStart;
    this.location = location;
    this.table = table;
    this.personCount = personCount;
    this.boonCount = boonCount;
    this.eventCount = eventCount;
    this.seededUsername = seededUsername;
    this.seededPassword = seededPassword;
    this.seededEmail = seededEmail;
  }

  void onStart(@Observes StartupEvent event) {
    if (!migrateAtStart) {
      return;
    }

    String normalizedSeededUsername = seededUsername.map(String::trim).orElse("");
    String normalizedSeededPassword = seededPassword.orElse("");
    String normalizedSeededEmail = seededEmail.map(String::trim).orElse("");

    Map<String, String> placeholders = new HashMap<>();
    placeholders.put("person_count", Integer.toString(personCount));
    placeholders.put("boon_count", Integer.toString(boonCount));
    placeholders.put("event_count", Integer.toString(eventCount));
    placeholders.put("seeded_username", normalizedSeededUsername);
    placeholders.put("seeded_email", normalizedSeededEmail);
    placeholders.put(
        "seeded_password_hash",
        normalizedSeededUsername.isBlank() || normalizedSeededPassword.isBlank()
            ? ""
            : passwordService.hash(normalizedSeededPassword));

    Flyway.configure()
        .dataSource(dataSource)
        .locations(location)
        .table(table)
        .baselineOnMigrate(true)
        .baselineVersion(MigrationVersion.fromVersion("0"))
        .placeholders(placeholders)
        .validateMigrationNaming(true)
        .load()
        .migrate();
  }
}
