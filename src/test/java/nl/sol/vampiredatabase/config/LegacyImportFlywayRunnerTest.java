package nl.sol.vampiredatabase.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LegacyImportFlywayRunnerTest {
  @TempDir Path directory;

  @Test
  void refusesImplicitOrMissingImportLocations() throws Exception {
    // A normal deployed database does not need the removed import resources.
    new LegacyImportFlywayRunner(null, false, Optional.empty(), "unused").onStart(null);
    assertThrows(
        IllegalStateException.class,
        () -> LegacyImportFlywayRunner.externalLocation(Optional.empty()));
    assertThrows(
        IllegalStateException.class,
        () ->
            LegacyImportFlywayRunner.externalLocation(Optional.of("classpath:db/migration/seed")));
    assertThrows(
        IllegalStateException.class,
        () ->
            LegacyImportFlywayRunner.externalLocation(
                Optional.of("filesystem:" + directory.resolve("missing"))));
    String external = "filesystem:" + directory;
    assertThrows(
        IllegalStateException.class,
        () -> LegacyImportFlywayRunner.externalLocation(Optional.of(external)));
    Files.writeString(directory.resolve("V1__import_legacy_dump.sql"), "-- synthetic");
    Files.writeString(
        directory.resolve("V2__convert_legacy_private_security_to_privacy.sql"), "-- synthetic");
    assertEquals(external, LegacyImportFlywayRunner.externalLocation(Optional.of(external)));
  }
}
