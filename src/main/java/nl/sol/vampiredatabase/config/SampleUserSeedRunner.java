package nl.sol.vampiredatabase.config;

import io.quarkus.runtime.StartupEvent;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.inject.Inject;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;
import nl.sol.vampiredatabase.auth.model.UserProfile;
import nl.sol.vampiredatabase.auth.model.UserUpsertCommand;
import nl.sol.vampiredatabase.auth.repository.UserRepository;
import nl.sol.vampiredatabase.auth.service.PasswordService;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@ApplicationScoped
public class SampleUserSeedRunner {

  private static final Logger LOG = Logger.getLogger(SampleUserSeedRunner.class);

  private static final String DEFAULT_LANGUAGE_ID = "EN";
  private static final String DEFAULT_ESCAPE_WEBSITE = "www.domain-utrecht.nl";
  private static final String DEFAULT_STYLESHEET = "business";

  private final boolean enabled;
  private final String folder;
  private final ObjectMapper objectMapper;
  private final UserRepository userRepository;
  private final PasswordService passwordService;

  @Inject
  public SampleUserSeedRunner(
      @ConfigProperty(name = "app.sample-users.enabled", defaultValue = "false") boolean enabled,
      @ConfigProperty(name = "app.sample-users.folder") Optional<String> folder,
      ObjectMapper objectMapper,
      UserRepository userRepository,
      PasswordService passwordService) {
    this.enabled = enabled;
    this.folder = folder.orElse("");
    this.objectMapper = objectMapper;
    this.userRepository = userRepository;
    this.passwordService = passwordService;
  }

  void onStart(@Observes StartupEvent event) {
    if (!enabled) {
      return;
    }

    Path directory = resolveDirectory(folder);
    Set<String> allPermissions = new LinkedHashSet<>(userRepository.findAllPermissionNames());
    Map<String, UUID> dataSecurityByName = userRepository.findAllDataSecurityByName();

    try (Stream<Path> files = Files.list(directory)) {
      java.util.List<Path> userFiles =
          files
              .filter(
                  path ->
                      Files.isRegularFile(path)
                          && path.getFileName()
                              .toString()
                              .toLowerCase(Locale.ROOT)
                              .endsWith(".json"))
              .sorted()
              .toList();
      LOG.infov("Sample user bootstrap enabled. Folder: {0}. Files: {1}", directory, userFiles);
      userFiles.forEach(path -> seedUser(path, allPermissions, dataSecurityByName));
    } catch (IOException exception) {
      throw new IllegalStateException("Could not read sample user folder: " + directory, exception);
    }
  }

  private void seedUser(
      Path path, Set<String> allPermissions, Map<String, UUID> dataSecurityByName) {
    JsonNode root = readJson(path);
    String username = requireText(root, "username", path);
    String password = requireText(root, "password", path);
    String email = optionalText(root, "email");
    Set<String> permissions =
        parseNamedSelection(root.get("rights"), "rights", path, allPermissions);
    Set<UUID> dataSecurityIds =
        parseUuidSelection(root.get("data-security"), "data-security", path, dataSecurityByName);

    UserProfile existing = userRepository.findByUsername(username).orElse(null);
    UserProfile target =
        existing == null
            ? userRepository.insert(
                new UserUpsertCommand(
                    username,
                    passwordService.hash(password),
                    username,
                    email,
                    DEFAULT_LANGUAGE_ID,
                    null,
                    DEFAULT_ESCAPE_WEBSITE,
                    DEFAULT_STYLESHEET,
                    true))
            : userRepository.update(
                existing.id(),
                new UserUpsertCommand(
                    existing.username(),
                    passwordService.hash(password),
                    username,
                    email,
                    existing.languageId(),
                    existing.personEntityId(),
                    existing.escapeWebsite(),
                    existing.stylesheet(),
                    true));

    userRepository.replacePermissions(target.id(), permissions);
    userRepository.replaceDataSecurityIds(target.id(), dataSecurityIds);
    LOG.infov("Sample user applied from {0}: {1}", path.getFileName(), username);
  }

  private JsonNode readJson(Path path) {
    try {
      return objectMapper.readTree(path.toFile());
    } catch (JacksonException exception) {
      throw new IllegalStateException("Could not parse sample user file: " + path, exception);
    }
  }

  private Path resolveDirectory(String configuredFolder) {
    String trimmed = configuredFolder == null ? "" : configuredFolder.trim();
    if (trimmed.isBlank()) {
      throw new IllegalStateException("Sample user seeding is enabled but no folder is configured");
    }

    Path directory = Path.of(trimmed);
    if (!Files.isDirectory(directory)) {
      throw new IllegalStateException("Sample user folder does not exist: " + directory);
    }
    return directory;
  }

  private String requireText(JsonNode root, String fieldName, Path path) {
    String value = optionalText(root, fieldName);
    if (value == null || value.isBlank()) {
      throw new IllegalStateException("Missing required field '" + fieldName + "' in " + path);
    }
    return value;
  }

  private String optionalText(JsonNode root, String fieldName) {
    if (root == null) {
      return null;
    }
    JsonNode node = root.get(fieldName);
    if (node == null || node.isNull()) {
      return null;
    }
    String value = node.asText("").trim();
    return value.isEmpty() ? null : value;
  }

  private Set<String> parseNamedSelection(
      JsonNode node, String fieldName, Path path, Set<String> allKnownValues) {
    Set<String> values = parseStringSelection(node, fieldName, path, allKnownValues);
    if (!allKnownValues.containsAll(values)) {
      Set<String> unknown = new LinkedHashSet<>(values);
      unknown.removeAll(allKnownValues);
      throw new IllegalStateException("Unknown " + fieldName + " in " + path + ": " + unknown);
    }
    return values;
  }

  private Set<UUID> parseUuidSelection(
      JsonNode node, String fieldName, Path path, Map<String, UUID> knownValuesByName) {
    Set<String> names = parseStringSelection(node, fieldName, path, knownValuesByName.keySet());
    LinkedHashSet<UUID> values = new LinkedHashSet<>();
    for (String name : names) {
      UUID id = knownValuesByName.get(name);
      if (id == null) {
        throw new IllegalStateException("Unknown " + fieldName + " in " + path + ": " + name);
      }
      values.add(id);
    }
    return values;
  }

  private Set<String> parseStringSelection(
      JsonNode node, String fieldName, Path path, Set<String> allKnownValues) {
    if (node == null || node.isNull()) {
      return Set.of();
    }

    if (node.isTextual()) {
      String value = node.asText("").trim();
      if (value.isEmpty() || "None".equalsIgnoreCase(value)) {
        return Set.of();
      }
      if ("All".equalsIgnoreCase(value)) {
        return new LinkedHashSet<>(allKnownValues);
      }
      throw new IllegalStateException(
          "Expected 'All', 'None', or an array for '" + fieldName + "' in " + path);
    }

    if (!node.isArray()) {
      throw new IllegalStateException(
          "Expected 'All', 'None', or an array for '" + fieldName + "' in " + path);
    }

    LinkedHashSet<String> values = new LinkedHashSet<>();
    node.forEach(
        item -> {
          if (!item.isTextual()) {
            throw new IllegalStateException(
                "Expected text values in '" + fieldName + "' array in " + path);
          }
          String value = item.asText("").trim();
          if (!value.isEmpty()) {
            values.add(value);
          }
        });
    return values;
  }
}
