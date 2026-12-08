package nl.sol.vampiredatabase.person.service;

import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.name;
import static org.jooq.impl.DSL.table;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import java.time.OffsetDateTime;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.UUID;
import nl.sol.vampiredatabase.auth.model.AuthenticatedUser;
import nl.sol.vampiredatabase.person.model.PersonVersion;
import nl.sol.vampiredatabase.person.model.PersonWriteRequest;
import nl.sol.vampiredatabase.testing.PostgresTestResource;
import org.jooq.DSLContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

@QuarkusTest
@QuarkusTestResource(PostgresTestResource.class)
class PersonServiceTest {

  private static final OffsetDateTime OPEN_ENDED = OffsetDateTime.parse("9999-12-31T00:00:00Z");

  private final DSLContext dsl;
  private final PersonService personService;

  PersonServiceTest(DSLContext dsl, PersonService personService) {
    this.dsl = dsl;
    this.personService = personService;
  }

  @BeforeEach
  void setUp() {
    dsl.deleteFrom(table(name("metadata"))).execute();
    dsl.deleteFrom(table(name("event_participant"))).execute();
    dsl.deleteFrom(table(name("info"))).execute();
    dsl.deleteFrom(table(name("tag"))).execute();
    dsl.deleteFrom(table(name("event"))).execute();
    dsl.deleteFrom(table(name("user_data_security"))).execute();
    dsl.deleteFrom(table(name("users"))).execute();
    dsl.deleteFrom(table(name("person"))).execute();
    // Other test classes rebuild the lookup tables; do not rely on Flyway seed leftovers.
    dsl.insertInto(table(name("index_data_security")))
        .columns(field(name("name")))
        .values("Private")
        .onConflict(field(name("name")))
        .doNothing()
        .execute();
  }

  @Test
  void createUpdateAndDeleteUseMetadataVersioning() {
    UUID securityTagId = lookupSecurityTag("Private");
    AuthenticatedUser actor = insertUser("keeper", Set.of("Admin"), Set.of(), Set.of(securityTagId));

    PersonVersion created =
        personService.create(actor, new PersonWriteRequest(securityTagId, true));

    assertNotNull(created.id());
    assertNotNull(created.entityId());
    assertTrue(created.currentInd());
    assertEquals(1, countActiveMetadata(created.id()));

    PersonVersion updated =
        personService.update(actor, created.entityId(), new PersonWriteRequest(securityTagId, false));

    assertEquals(created.entityId(), updated.entityId());
    assertNotEquals(created.id(), updated.id());
    assertFalse(isCurrentPersonVersion(created.id()));
    assertTrue(isCurrentPersonVersion(updated.id()));
    assertEquals(0, countActiveMetadata(created.id()));
    assertEquals(1, countActiveMetadata(updated.id()));
    assertEquals(actor.id(), deletedByFor(created.id()));

    personService.delete(actor, updated.entityId());

    assertFalse(isCurrentPersonVersion(updated.id()));
    assertEquals(0, countActiveMetadata(updated.id()));
    assertThrows(NoSuchElementException.class, () -> personService.getCurrent(actor, updated.entityId()));
  }

  @Test
  void securityTagsAreCheckedOnReadAndWrite() {
    UUID securityTagId = lookupSecurityTag("Private");
    AuthenticatedUser allowed = insertUser("allowed", Set.of(), Set.of(), Set.of(securityTagId));
    AuthenticatedUser denied = insertUser("denied", Set.of(), Set.of(), Set.of());

    PersonVersion created =
        personService.create(allowed, new PersonWriteRequest(securityTagId, false));

    assertThrows(
        SecurityException.class,
        () -> personService.getCurrent(denied, created.entityId()));
    assertThrows(
        SecurityException.class,
        () ->
            personService.update(
                denied, created.entityId(), new PersonWriteRequest(securityTagId, false)));
  }

  @Test
  void privateVersionsAreOnlyVisibleToTheirCreator() {
    UUID securityTagId = lookupSecurityTag("Private");
    AuthenticatedUser owner = insertUser("owner", Set.of(), Set.of(), Set.of(securityTagId));
    AuthenticatedUser other = insertUser("other", Set.of("Admin"), Set.of(), Set.of(securityTagId));

    PersonVersion created =
        personService.create(owner, new PersonWriteRequest(securityTagId, true));

    assertEquals(owner.id(), created.lastEdit().userId());
    assertEquals(created.id(), personService.getCurrent(owner, created.entityId()).id());
    assertThrows(NoSuchElementException.class, () -> personService.getCurrent(other, created.entityId()));
    assertThrows(
        NoSuchElementException.class,
        () -> personService.getVersionAt(other, created.entityId(), OffsetDateTime.now()));
    assertTrue(
        personService
            .listVersionsBetween(
                other,
                created.entityId(),
                OffsetDateTime.now().minusMinutes(1),
                OffsetDateTime.now().plusMinutes(1))
            .isEmpty());
  }

  @Test
  void adminWithoutSecurityGrantCannotWritePerson() {
    UUID securityTagId = lookupSecurityTag("Private");
    AuthenticatedUser actor = insertUser("ungranted-admin", Set.of("Admin"), Set.of(), Set.of());

    assertThrows(
        SecurityException.class,
        () -> personService.create(actor, new PersonWriteRequest(securityTagId, false)));
  }

  @Test
  void adminCanTimeTravelAcrossMetadataWindows() throws InterruptedException {
    UUID securityTagId = lookupSecurityTag("Private");
    AuthenticatedUser actor =
        insertUser("historian", Set.of("Admin"), Set.of(), Set.of(securityTagId));

    PersonVersion created =
        personService.create(actor, new PersonWriteRequest(securityTagId, false));
    OffsetDateTime afterCreate = OffsetDateTime.now();

    Thread.sleep(20);

    PersonVersion updated =
        personService.update(actor, created.entityId(), new PersonWriteRequest(securityTagId, true));
    OffsetDateTime afterUpdate = OffsetDateTime.now();

    PersonVersion visibleAfterCreate =
        personService.getVersionAt(actor, created.entityId(), afterCreate);
    PersonVersion visibleAfterUpdate =
        personService.getVersionAt(actor, created.entityId(), afterUpdate);

    assertEquals(created.id(), visibleAfterCreate.id());
    assertEquals(updated.id(), visibleAfterUpdate.id());
    assertEquals(actor.id(), visibleAfterCreate.lastEdit().userId());
    assertEquals(actor.username(), visibleAfterCreate.lastEdit().username());
    assertNotNull(visibleAfterCreate.lastEdit().editedAt());
    assertTrue(visibleAfterCreate.nextEdit().isPresent());
    assertEquals(actor.id(), visibleAfterCreate.nextEdit().orElseThrow().userId());
    assertTrue(visibleAfterCreate.isFirst());
    assertTrue(visibleAfterUpdate.nextEdit().isEmpty());
    assertFalse(visibleAfterUpdate.isFirst());
    assertEquals(
        2,
        personService
            .listVersionsBetween(
                actor,
                created.entityId(),
                afterCreate.minusSeconds(1),
                afterUpdate.plusSeconds(1))
            .size());
  }

  private AuthenticatedUser insertUser(
      String username,
      Set<String> roles,
      Set<String> permissions,
      Set<UUID> grantedSecurityTags) {
    UUID userId = UUID.randomUUID();

    dsl.insertInto(table(name("users")))
        .columns(
            field(name("id")),
            field(name("username")),
            field(name("password_hash")),
            field(name("active")))
        .values(userId, username, "hashed", true)
        .execute();

    for (UUID grantedSecurityTag : grantedSecurityTags) {
      dsl.insertInto(table(name("user_data_security")))
          .columns(field(name("id")), field(name("user_id")), field(name("index_data_security_id")))
          .values(UUID.randomUUID(), userId, grantedSecurityTag)
          .execute();
    }

    return new AuthenticatedUser(
        userId,
        username,
        username,
        "EN",
        permissions.isEmpty() ? roles : permissions);
  }

  private UUID lookupSecurityTag(String name) {
    return dsl.select(field(name("id"), UUID.class))
        .from(table(name("index_data_security")))
        .where(field(name("name")).eq(name))
        .fetchSingle(field(name("id"), UUID.class));
  }

  private int countActiveMetadata(UUID itemId) {
    return dsl.fetchCount(
        table(name("metadata")),
        field(name("item_type"))
            .eq("person")
            .and(field(name("item_id"), UUID.class).eq(itemId))
            .and(field(name("seen_until"), OffsetDateTime.class).eq(OPEN_ENDED)));
  }

  private boolean isCurrentPersonVersion(UUID versionId) {
    return Boolean.TRUE.equals(
        dsl.select(field(name("current_ind"), Boolean.class))
            .from(table(name("person")))
            .where(field(name("id"), UUID.class).eq(versionId))
            .fetchOne(field(name("current_ind"), Boolean.class)));
  }

  private UUID deletedByFor(UUID itemId) {
    return dsl.select(field(name("deleted_by"), UUID.class))
        .from(table(name("metadata")))
        .where(field(name("item_type")).eq("person"))
        .and(field(name("item_id"), UUID.class).eq(itemId))
        .orderBy(field(name("seen_until"), OffsetDateTime.class).desc())
        .fetchOne(field(name("deleted_by"), UUID.class));
  }
}
