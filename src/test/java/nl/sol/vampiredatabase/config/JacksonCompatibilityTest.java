package nl.sol.vampiredatabase.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.validation.Validator;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import nl.sol.vampiredatabase.auth.repository.UserRepository;
import nl.sol.vampiredatabase.auth.service.PasswordService;
import nl.sol.vampiredatabase.event.model.EventAttendanceWriteRequest;
import nl.sol.vampiredatabase.event.model.EventWriteRequest;
import nl.sol.vampiredatabase.generated.model.AnnualAttendancePerson;
import nl.sol.vampiredatabase.testing.PostgresTestResource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@QuarkusTest
@QuarkusTestResource(PostgresTestResource.class)
class JacksonCompatibilityTest {
  private final ObjectMapper mapper;
  private final UserRepository users;
  private final PasswordService passwords;
  private final Validator validator;

  JacksonCompatibilityTest(
      ObjectMapper mapper, UserRepository users, PasswordService passwords, Validator validator) {
    this.mapper = mapper;
    this.users = users;
    this.passwords = passwords;
    this.validator = validator;
  }

  @TempDir Path directory;

  @Test
  void generatedAttendanceModelRetainsOrderedUniqueUuidArray() {
    UUID person = UUID.randomUUID();
    UUID first = UUID.randomUUID();
    UUID second = UUID.randomUUID();
    String json =
        """
        {"entityId":"%s","displayName":"Synthetic guest","total":2,
         "attendedEventIds":["%s","%s","%s"]}
        """
            .formatted(person, first, second, first);
    var value = mapper.readValue(json, AnnualAttendancePerson.class);
    assertEquals(person, value.getEntityId());
    assertInstanceOf(LinkedHashSet.class, value.getAttendedEventIds());
    assertEquals(List.of(first, second), List.copyOf(value.getAttendedEventIds()));
    var encoded = mapper.readTree(mapper.writeValueAsString(value));
    assertEquals(person.toString(), encoded.get("entityId").asText());
    assertEquals(2, encoded.get("attendedEventIds").size());
    assertEquals(first.toString(), encoded.get("attendedEventIds").get(0).asText());
  }

  @Test
  void eventRecordRetainsIsoDatesNullableFieldsAndBoolean() {
    String json =
        """
        {"name":"Synthetic gathering","eventDate":"2031-03-01",
         "startTime":"2031-03-01T19:30:00Z","endTime":null,"privacyInd":true}
        """;
    var event = mapper.readValue(json, EventWriteRequest.class);
    assertEquals(LocalDate.of(2031, 3, 1), event.eventDate());
    assertEquals(OffsetDateTime.parse("2031-03-01T19:30:00Z"), event.startTime());
    assertEquals(null, event.endTime());
    assertTrue(event.privacyInd());
    var encoded = mapper.readTree(mapper.writeValueAsString(event));
    assertEquals("2031-03-01", encoded.get("eventDate").asText());
    assertTrue(encoded.get("startTime").isTextual());
    assertEquals(
        event, mapper.readValue(mapper.writeValueAsString(event), EventWriteRequest.class));
  }

  @Test
  void optionalBooleanDefaultsDoNotWeakenRequiredAttendanceValidation() {
    var omitted = mapper.readValue("{\"attending\":true}", EventAttendanceWriteRequest.class);
    assertTrue(omitted.attending());
    assertFalse(omitted.hospitalityGranted());
    assertTrue(validator.validate(omitted).isEmpty());
    var explicitNull =
        mapper.readValue(
            "{\"attending\":true,\"hospitalityGranted\":null}", EventAttendanceWriteRequest.class);
    assertFalse(explicitNull.hospitalityGranted());
    for (String json : List.of("{}", "{\"attending\":null}")) {
      var missing = mapper.readValue(json, EventAttendanceWriteRequest.class);
      assertTrue(
          validator.validate(missing).stream()
              .anyMatch(v -> v.getPropertyPath().toString().equals("attending")));
    }
  }

  @Test
  void sampleUserBootstrapCreatesAndReplacesSyntheticCredentials() throws Exception {
    String username = "synthetic-jackson-" + UUID.randomUUID();
    Path file = directory.resolve("user.json");
    String fixture =
        """
        {"username":"%s","password":"%s","email":"fixture@example.invalid",
         "rights":"None","data-security":[]}
        """;
    Files.writeString(file, fixture.formatted(username, "synthetic-first"));
    var runner =
        new SampleUserSeedRunner(true, Optional.of(directory.toString()), mapper, users, passwords);
    runner.onStart(null);
    var user = users.findByUsername(username).orElseThrow();
    assertEquals("fixture@example.invalid", user.email());
    assertTrue(
        passwords.matches("synthetic-first", users.findPasswordHashById(user.id()).orElseThrow()));
    assertTrue(users.findPermissionNamesByUserId(user.id()).isEmpty());
    assertTrue(users.findDataSecurityIdsByUserId(user.id()).isEmpty());
    Files.writeString(file, fixture.formatted(username, "synthetic-replacement"));
    runner.onStart(null);
    assertEquals(user.id(), users.findByUsername(username).orElseThrow().id());
    String verifier = users.findPasswordHashById(user.id()).orElseThrow();
    assertTrue(passwords.matches("synthetic-replacement", verifier));
    assertFalse(passwords.matches("synthetic-first", verifier));
  }

  @Test
  void malformedSampleUserRetainsContextualBootstrapFailure() throws Exception {
    Path file = directory.resolve("malformed.json");
    Files.writeString(file, "{invalid json");
    var runner =
        new SampleUserSeedRunner(true, Optional.of(directory.toString()), mapper, users, passwords);
    var error = assertThrows(IllegalStateException.class, () -> runner.onStart(null));
    assertTrue(error.getMessage().contains("Could not parse sample user file"));
    assertInstanceOf(JacksonException.class, error.getCause());
  }
}
