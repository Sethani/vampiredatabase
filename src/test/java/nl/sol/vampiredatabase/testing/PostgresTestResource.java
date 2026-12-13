package nl.sol.vampiredatabase.testing;

import io.quarkus.test.common.QuarkusTestResourceLifecycleManager;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.stream.Stream;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

public class PostgresTestResource implements QuarkusTestResourceLifecycleManager {

  private static Path activeBadgeDirectory;

  private PostgreSQLContainer<?> postgres;
  private Path badgeDirectory;
  private Path keyDirectory;

  @Override
  public Map<String, String> start() {
    try {
      badgeDirectory = Files.createTempDirectory("vampiredatabase-test-badges");
      activeBadgeDirectory = badgeDirectory;
      keyDirectory = Files.createTempDirectory("vampiredatabase-test-keys");
      TestKeyPair.write(keyDirectory);
    } catch (Exception exception) {
      throw new IllegalStateException("Failed to create test badge directory", exception);
    }

    postgres =
        new PostgreSQLContainer<>(DockerImageName.parse("postgres:18-alpine"))
            .withDatabaseName("vampiredatabase_test")
            .withUsername("vampire")
            .withPassword("vampire");
    postgres.start();

    return Map.of(
        "quarkus.datasource.jdbc.url", postgres.getJdbcUrl(),
        "quarkus.datasource.username", postgres.getUsername(),
        "quarkus.datasource.password", postgres.getPassword(),
        "quarkus.flyway.migrate-at-start", "true",
        "app.badges.directory", badgeDirectory.toString(),
        "mp.jwt.verify.publickey.location", "file:" + keyDirectory.resolve("publicKey.pem"),
        "smallrye.jwt.sign.key.location", "file:" + keyDirectory.resolve("privateKey.pem"));
  }

  @Override
  public void stop() {
    if (postgres != null) {
      postgres.stop();
    }
    if (badgeDirectory != null) {
      try (Stream<Path> paths = Files.walk(badgeDirectory)) {
        paths.sorted(java.util.Comparator.reverseOrder()).forEach(this::deleteQuietly);
      } catch (IOException ignored) {
      }
    }
    activeBadgeDirectory = null;
    if (keyDirectory != null) {
      try (Stream<Path> paths = Files.walk(keyDirectory)) {
        paths.sorted(java.util.Comparator.reverseOrder()).forEach(this::deleteQuietly);
      } catch (IOException ignored) {
      }
    }
  }

  private void deleteQuietly(Path path) {
    try {
      Files.deleteIfExists(path);
    } catch (IOException ignored) {
    }
  }

  public static Path activeBadgeDirectory() {
    return activeBadgeDirectory;
  }
}
