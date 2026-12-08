package nl.sol.vampiredatabase.eventparticipant.service;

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
import nl.sol.vampiredatabase.eventparticipant.model.EventParticipantVersion;
import nl.sol.vampiredatabase.eventparticipant.model.EventParticipantWriteRequest;
import nl.sol.vampiredatabase.testing.PostgresTestResource;
import org.jooq.DSLContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

@QuarkusTest
@QuarkusTestResource(PostgresTestResource.class)
class EventParticipantServiceTest {

  private static final OffsetDateTime OPEN_ENDED = OffsetDateTime.parse("9999-12-31T00:00:00Z");

  private final DSLContext dsl;
  private final EventParticipantService service;

  EventParticipantServiceTest(DSLContext dsl, EventParticipantService service) {
    this.dsl = dsl;
    this.service = service;
  }

  @BeforeEach
  void setUp() {
    dsl.deleteFrom(table(name("boon"))).execute();
    dsl.deleteFrom(table(name("metadata"))).execute();
    dsl.deleteFrom(table(name("info"))).execute();
    dsl.deleteFrom(table(name("tag"))).execute();
    dsl.deleteFrom(table(name("event_participant"))).execute();
    dsl.deleteFrom(table(name("event"))).execute();
    dsl.deleteFrom(table(name("user_data_security"))).execute();
    dsl.deleteFrom(table(name("users"))).execute();
    dsl.deleteFrom(table(name("person"))).execute();
    dsl.deleteFrom(table(name("index_language"))).execute();
    dsl.insertInto(table(name("index_language")))
        .columns(field(name("id")), field(name("name")))
        .values("EN", "English")
        .execute();
  }

  @Test
  void createUpdateDeleteAndHistoryWorkForEventParticipant() throws InterruptedException {
    AuthenticatedUser actor = insertUser("keeper");
    UUID eventEntityId = insertEvent();
    UUID participantEntityId = insertPerson();

    EventParticipantVersion created =
        service.create(
            actor,
            new EventParticipantWriteRequest(
                eventEntityId, participantEntityId, "maybe", true, "Granted for praxis"));
    OffsetDateTime afterCreate = OffsetDateTime.now();

    Thread.sleep(20);

    EventParticipantVersion updated =
        service.update(
            actor,
            created.entityId(),
            new EventParticipantWriteRequest(
                eventEntityId,
                participantEntityId,
                "yes",
                false,
                "Denied because of feeding rights"));
    OffsetDateTime afterUpdate = OffsetDateTime.now();

    assertNotEquals(created.id(), updated.id());
    assertFalse(isCurrentVersion(created.id()));
    assertTrue(isCurrentVersion(updated.id()));
    EventParticipantVersion visibleAfterCreate =
        service.getVersionAt(actor, created.entityId(), afterCreate);
    EventParticipantVersion visibleAfterUpdate =
        service.getVersionAt(actor, created.entityId(), afterUpdate);
    assertEquals("maybe", visibleAfterCreate.status());
    assertEquals("yes", visibleAfterUpdate.status());
    assertTrue(visibleAfterCreate.hospitalityGranted());
    assertEquals("Granted for praxis", visibleAfterCreate.hospitalityComment());
    assertFalse(visibleAfterUpdate.hospitalityGranted());
    assertEquals("Denied because of feeding rights", visibleAfterUpdate.hospitalityComment());
    assertEquals(actor.id(), visibleAfterCreate.lastEdit().userId());
    assertEquals(actor.username(), visibleAfterCreate.lastEdit().username());
    assertTrue(visibleAfterCreate.nextEdit().isPresent());
    assertTrue(visibleAfterCreate.isFirst());
    assertTrue(visibleAfterUpdate.nextEdit().isEmpty());
    assertFalse(visibleAfterUpdate.isFirst());
    assertEquals(
        2,
        service
            .listVersionsBetween(
                actor, created.entityId(), afterCreate.minusSeconds(1), afterUpdate.plusSeconds(1))
            .size());

    service.delete(actor, created.entityId());

    assertEquals(0, countActiveMetadata(updated.id()));
    assertThrows(NoSuchElementException.class, () -> service.getCurrent(actor, created.entityId()));
  }

  @Test
  void unchangedUpdateDoesNotCreateNewVersion() {
    AuthenticatedUser actor = insertUser("keeper");
    UUID eventEntityId = insertEvent();
    UUID participantEntityId = insertPerson();

    EventParticipantVersion created =
        service.create(
            actor,
            new EventParticipantWriteRequest(
                eventEntityId, participantEntityId, "maybe", false, null));

    EventParticipantVersion unchanged =
        service.update(
            actor,
            created.entityId(),
            new EventParticipantWriteRequest(
                eventEntityId, participantEntityId, "maybe", false, null));

    assertEquals(created.id(), unchanged.id());
    assertTrue(isCurrentVersion(created.id()));
    assertEquals(1, countVersions(created.entityId()));
    assertEquals(1, countActiveMetadata(created.id()));
  }

  private AuthenticatedUser insertUser(String username) {
    UUID userId = UUID.randomUUID();
    dsl.insertInto(table(name("users")))
        .columns(
            field(name("id")),
            field(name("username")),
            field(name("password_hash")),
            field(name("active")))
        .values(userId, username, "hashed", true)
        .execute();
    return new AuthenticatedUser(userId, username, username, "EN", Set.of("Admin"));
  }

  private UUID insertPerson() {
    UUID entityId = UUID.randomUUID();
    UUID versionId = UUID.randomUUID();
    dsl.insertInto(table(name("person")))
        .columns(
            field(name("id")),
            field(name("entity_id")),
            field(name("privacy_ind")),
            field(name("current_ind")))
        .values(versionId, entityId, false, true)
        .execute();
    return entityId;
  }

  private UUID insertEvent() {
    UUID entityId = UUID.randomUUID();
    UUID versionId = UUID.randomUUID();
    dsl.insertInto(table(name("event")))
        .columns(
            field(name("id")),
            field(name("entity_id")),
            field(name("name")),
            field(name("event_date")),
            field(name("privacy_ind")),
            field(name("current_ind")))
        .values(versionId, entityId, "Court", LocalDate.of(2026, 3, 25), false, true)
        .execute();
    return entityId;
  }

  private boolean isCurrentVersion(UUID versionId) {
    return Boolean.TRUE.equals(
        dsl.select(field(name("current_ind"), Boolean.class))
            .from(table(name("event_participant")))
            .where(field(name("id"), UUID.class).eq(versionId))
            .fetchOne(field(name("current_ind"), Boolean.class)));
  }

  private int countActiveMetadata(UUID itemId) {
    return dsl.fetchCount(
        table(name("metadata")),
        field(name("item_type"))
            .eq("event_participant")
            .and(field(name("item_id"), UUID.class).eq(itemId))
            .and(field(name("seen_until"), OffsetDateTime.class).eq(OPEN_ENDED)));
  }

  private int countVersions(UUID entityId) {
    return dsl.fetchCount(
        table(name("event_participant")), field(name("entity_id"), UUID.class).eq(entityId));
  }
}
