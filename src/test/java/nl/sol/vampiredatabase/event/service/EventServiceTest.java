package nl.sol.vampiredatabase.event.service;

import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.name;
import static org.jooq.impl.DSL.table;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.UUID;
import nl.sol.vampiredatabase.auth.model.AuthenticatedUser;
import nl.sol.vampiredatabase.event.model.EventVersion;
import nl.sol.vampiredatabase.event.model.EventWriteRequest;
import nl.sol.vampiredatabase.testing.PostgresTestResource;
import org.jooq.DSLContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

@QuarkusTest
@QuarkusTestResource(PostgresTestResource.class)
class EventServiceTest {

  private static final OffsetDateTime OPEN_ENDED = OffsetDateTime.parse("9999-12-31T00:00:00Z");

  private final DSLContext dsl;
  private final EventService eventService;

  EventServiceTest(DSLContext dsl, EventService eventService) {
    this.dsl = dsl;
    this.eventService = eventService;
  }

  @BeforeEach
  void setUp() {
    dsl.deleteFrom(table(name("boon"))).execute();
    dsl.deleteFrom(table(name("metadata"))).execute();
    dsl.deleteFrom(table(name("info"))).execute();
    dsl.deleteFrom(table(name("tag"))).execute();
    dsl.deleteFrom(table(name("user_data_security"))).execute();
    dsl.deleteFrom(table(name("users"))).execute();
    dsl.deleteFrom(table(name("event_participant"))).execute();
    dsl.deleteFrom(table(name("event"))).execute();
    dsl.deleteFrom(table(name("person"))).execute();
    dsl.deleteFrom(table(name("index_language"))).execute();
    dsl.insertInto(table(name("index_language")))
        .columns(field(name("id")), field(name("name")))
        .values("EN", "English")
        .execute();
  }

  @Test
  void createUpdateDeleteAndHistoryWorkForEvent() throws InterruptedException {
    UUID securityTagId = insertSecurityTag("Private");
    UUID domainId = insertTagIndex("camarilla");
    UUID hostId = insertPerson();
    AuthenticatedUser actor = insertUser("keeper", Set.of(securityTagId), Set.of("Keeper"), null);
    OffsetDateTime start = OffsetDateTime.parse("2026-03-18T19:00:00Z");
    OffsetDateTime end = OffsetDateTime.parse("2026-03-18T22:00:00Z");

    EventVersion created =
        eventService.create(
            actor,
            new EventWriteRequest(
                "Elysium",
                "Domplein",
                LocalDate.of(2026, 3, 20),
                start,
                end,
                domainId,
                hostId,
                "Initial gathering",
                "https://example.com/en",
                null,
                "https://example.com/nl",
                securityTagId,
                true));
    OffsetDateTime afterCreate = OffsetDateTime.now();

    Thread.sleep(20);

    EventVersion updated =
        eventService.update(
            actor,
            created.entityId(),
            new EventWriteRequest(
                "Grand Elysium",
                "Domplein 2",
                LocalDate.of(2026, 3, 21),
                start.plusHours(1),
                end.plusHours(1),
                domainId,
                hostId,
                "Updated gathering",
                "https://example.com/en-2",
                "https://example.com/de",
                "https://example.com/nl-2",
                securityTagId,
                false));
    OffsetDateTime afterUpdate = OffsetDateTime.now();

    assertNotEquals(created.id(), updated.id());
    assertFalse(isCurrentEventVersion(created.id()));
    assertTrue(isCurrentEventVersion(updated.id()));
    EventVersion visibleAfterCreate =
        eventService.getVersionAt(actor, created.entityId(), afterCreate);
    EventVersion visibleAfterUpdate =
        eventService.getVersionAt(actor, created.entityId(), afterUpdate);
    assertEquals("Elysium", visibleAfterCreate.name());
    assertEquals("Grand Elysium", visibleAfterUpdate.name());
    assertEquals(actor.id(), visibleAfterCreate.lastEdit().userId());
    assertEquals(actor.username(), visibleAfterCreate.lastEdit().username());
    assertTrue(visibleAfterCreate.nextEdit().isPresent());
    assertTrue(visibleAfterCreate.isFirst());
    assertTrue(visibleAfterUpdate.nextEdit().isEmpty());
    assertFalse(visibleAfterUpdate.isFirst());
    assertEquals(
        2,
        eventService
            .listVersionsBetween(
                actor, created.entityId(), afterCreate.minusSeconds(1), afterUpdate.plusSeconds(1))
            .size());

    eventService.delete(actor, created.entityId());

    assertEquals(0, countActiveMetadata(updated.id()));
    assertThrows(
        NoSuchElementException.class, () -> eventService.getCurrent(actor, created.entityId()));
  }

  @Test
  void securityTagsAreCheckedForEvent() {
    UUID securityTagId = insertSecurityTag("Private");
    UUID domainId = insertTagIndex("camarilla");
    UUID hostId = insertPerson();
    AuthenticatedUser allowed =
        insertUser("allowed", Set.of(securityTagId), Set.of("Keeper"), null);
    AuthenticatedUser denied = insertUser("denied", Set.of(), Set.of("Keeper"), null);

    EventVersion created =
        eventService.create(
            allowed,
            new EventWriteRequest(
                "Secret Court",
                null,
                LocalDate.of(2026, 3, 22),
                null,
                null,
                domainId,
                hostId,
                null,
                null,
                null,
                null,
                securityTagId,
                false));

    assertThrows(
        SecurityException.class, () -> eventService.getCurrent(denied, created.entityId()));
    assertThrows(
        SecurityException.class,
        () ->
            eventService.update(
                denied,
                created.entityId(),
                new EventWriteRequest(
                    "Changed",
                    null,
                    LocalDate.of(2026, 3, 22),
                    null,
                    null,
                    domainId,
                    hostId,
                    null,
                    null,
                    null,
                    null,
                    securityTagId,
                    false)));
  }

  @Test
  void hostCanAlwaysSeeOwnEventsButCannotEditWithoutKeeper() {
    UUID securityTagId = insertSecurityTag("Keeper");
    UUID domainId = insertTagIndex("domain");
    UUID hostId = insertPerson();
    AuthenticatedUser keeper =
        insertUser("keeper_host", Set.of(securityTagId), Set.of("Keeper"), null);

    EventVersion created =
        eventService.create(
            keeper,
            new EventWriteRequest(
                "Hosted Event",
                null,
                LocalDate.of(2026, 3, 23),
                null,
                null,
                domainId,
                hostId,
                null,
                null,
                null,
                null,
                securityTagId,
                false));

    AuthenticatedUser hostViewer = insertUser("host_viewer", Set.of(), Set.of(), hostId);
    assertEquals(
        created.entityId(), eventService.getCurrent(hostViewer, created.entityId()).entityId());
    assertEquals(1, eventService.listByHost(hostViewer, hostId).size());
    assertThrows(
        SecurityException.class,
        () ->
            eventService.update(
                hostViewer,
                created.entityId(),
                new EventWriteRequest(
                    "Hosted Event Updated",
                    null,
                    LocalDate.of(2026, 3, 23),
                    null,
                    null,
                    domainId,
                    hostId,
                    null,
                    null,
                    null,
                    null,
                    securityTagId,
                    false)));
  }

  @Test
  void usersWithoutKeeperOrAdminCannotEditEvents() {
    UUID domainId = insertTagIndex("open_domain");
    UUID hostId = insertPerson();
    AuthenticatedUser actor = insertUser("plain_user", Set.of(), Set.of(), null);

    assertThrows(
        SecurityException.class,
        () ->
            eventService.create(
                actor,
                new EventWriteRequest(
                    "Open Event",
                    null,
                    LocalDate.of(2026, 3, 24),
                    null,
                    null,
                    domainId,
                    hostId,
                    null,
                    null,
                    null,
                    null,
                    null,
                    false)));
  }

  private UUID insertPerson() {
    UUID personId = UUID.randomUUID();
    dsl.insertInto(table(name("person")))
        .columns(
            field(name("id")),
            field(name("entity_id")),
            field(name("privacy_ind")),
            field(name("current_ind")))
        .values(personId, personId, false, true)
        .execute();
    return personId;
  }

  private AuthenticatedUser insertUser(
      String username, Set<UUID> grantedSecurityTags, Set<String> roles, UUID personEntityId) {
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
        userId, username, username, "EN", personEntityId, "business", true, roles);
  }

  private UUID insertSecurityTag(String securityName) {
    UUID id = UUID.randomUUID();
    dsl.insertInto(table(name("index_data_security")))
        .columns(field(name("id")), field(name("name")))
        .values(id, securityName + "_" + id)
        .execute();
    return id;
  }

  private UUID insertTagIndex(String tagName) {
    UUID categoryId = UUID.randomUUID();
    UUID tagId = UUID.randomUUID();
    dsl.insertInto(table(name("index_category")))
        .columns(field(name("id")), field(name("name")))
        .values(categoryId, "category_" + categoryId)
        .execute();
    dsl.insertInto(table(name("index_tag")))
        .columns(field(name("id")), field(name("name")), field(name("category_id")))
        .values(tagId, tagName + "_" + tagId, categoryId)
        .execute();
    return tagId;
  }

  private boolean isCurrentEventVersion(UUID versionId) {
    return Boolean.TRUE.equals(
        dsl.select(field(name("current_ind"), Boolean.class))
            .from(table(name("event")))
            .where(field(name("id"), UUID.class).eq(versionId))
            .fetchOne(field(name("current_ind"), Boolean.class)));
  }

  private int countActiveMetadata(UUID itemId) {
    return dsl.fetchCount(
        table(name("metadata")),
        field(name("item_type"))
            .eq("event")
            .and(field(name("item_id"), UUID.class).eq(itemId))
            .and(field(name("seen_until"), OffsetDateTime.class).eq(OPEN_ENDED)));
  }
}
