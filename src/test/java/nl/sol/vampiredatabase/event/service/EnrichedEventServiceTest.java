package nl.sol.vampiredatabase.event.service;

import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.name;
import static org.jooq.impl.DSL.table;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Set;
import java.util.UUID;
import nl.sol.vampiredatabase.auth.model.AuthenticatedUser;
import nl.sol.vampiredatabase.event.model.EnrichedEvent;
import nl.sol.vampiredatabase.event.model.EventWriteRequest;
import nl.sol.vampiredatabase.eventparticipant.model.EventParticipantVersion;
import nl.sol.vampiredatabase.eventparticipant.model.EventParticipantWriteRequest;
import nl.sol.vampiredatabase.eventparticipant.service.EventParticipantService;
import nl.sol.vampiredatabase.person.model.PersonVersion;
import nl.sol.vampiredatabase.person.model.PersonWriteRequest;
import nl.sol.vampiredatabase.person.service.PersonService;
import nl.sol.vampiredatabase.testing.PostgresTestResource;
import org.jooq.DSLContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

@QuarkusTest
@QuarkusTestResource(PostgresTestResource.class)
class EnrichedEventServiceTest {

  private final DSLContext dsl;
  private final PersonService personService;
  private final EventService eventService;
  private final EventParticipantService eventParticipantService;
  private final EnrichedEventService enrichedEventService;

  EnrichedEventServiceTest(
      DSLContext dsl,
      PersonService personService,
      EventService eventService,
      EventParticipantService eventParticipantService,
      EnrichedEventService enrichedEventService) {
    this.dsl = dsl;
    this.personService = personService;
    this.eventService = eventService;
    this.eventParticipantService = eventParticipantService;
    this.enrichedEventService = enrichedEventService;
  }

  @BeforeEach
  void setUp() {
    dsl.deleteFrom(table(name("boon"))).execute();
    dsl.deleteFrom(table(name("metadata"))).execute();
    dsl.deleteFrom(table(name("change_set"))).execute();
    dsl.deleteFrom(table(name("rollback_group_target"))).execute();
    dsl.deleteFrom(table(name("rollback_group"))).execute();
    dsl.deleteFrom(table(name("history_group"))).execute();
    dsl.deleteFrom(table(name("event_participant"))).execute();
    dsl.deleteFrom(table(name("info"))).execute();
    dsl.deleteFrom(table(name("tag"))).execute();
    dsl.deleteFrom(table(name("event"))).execute();
    dsl.deleteFrom(table(name("user_data_security"))).execute();
    dsl.deleteFrom(table(name("users"))).execute();
    dsl.deleteFrom(table(name("note"))).execute();
    dsl.deleteFrom(table(name("person"))).execute();
    dsl.deleteFrom(table(name("index_tag"))).execute();
    dsl.deleteFrom(table(name("index_category"))).execute();
    dsl.deleteFrom(table(name("index_info"))).execute();
    dsl.deleteFrom(table(name("index_data_security"))).execute();
    dsl.deleteFrom(table(name("index_language"))).execute();
    dsl.insertInto(table(name("index_language")))
        .columns(field(name("id")), field(name("name")))
        .values("EN", "English")
        .execute();
  }

  @Test
  void enrichedEventTracksAggregateHistoryAcrossEventAndParticipants() throws InterruptedException {
    UUID securityTagId = insertSecurityTag("Private");
    UUID domainId = insertTagIndex("camarilla");
    AuthenticatedUser actor = insertUser("keeper", Set.of(securityTagId), Set.of("Admin"));
    PersonVersion host = personService.create(actor, new PersonWriteRequest(securityTagId, false));
    PersonVersion participant =
        personService.create(actor, new PersonWriteRequest(securityTagId, false));
    OffsetDateTime start = OffsetDateTime.parse("2026-03-18T19:00:00Z");
    OffsetDateTime end = OffsetDateTime.parse("2026-03-18T22:00:00Z");

    var event =
        eventService.create(
            actor,
            new EventWriteRequest(
                "Elysium",
                "Domplein",
                LocalDate.of(2026, 3, 20),
                start,
                end,
                domainId,
                host.entityId(),
                "Initial gathering",
                null,
                null,
                null,
                securityTagId,
                false));
    OffsetDateTime afterEventCreate = OffsetDateTime.now();

    Thread.sleep(20);

    EventParticipantVersion createdParticipant =
        eventParticipantService.create(
            actor,
            new EventParticipantWriteRequest(
                event.entityId(), participant.entityId(), "maybe", true, "Approved"));
    OffsetDateTime afterParticipantCreate = OffsetDateTime.now();

    Thread.sleep(20);

    EventParticipantVersion updatedParticipant =
        eventParticipantService.update(
            actor,
            createdParticipant.entityId(),
            new EventParticipantWriteRequest(
                event.entityId(), participant.entityId(), "yes", false, "Denied later"));

    EnrichedEvent eventOnly =
        enrichedEventService.getVersionAt(actor, event.entityId(), afterEventCreate);
    EnrichedEvent withParticipant =
        enrichedEventService.getVersionAt(actor, event.entityId(), afterParticipantCreate);
    EnrichedEvent current = enrichedEventService.getCurrent(actor, event.entityId());

    assertTrue(eventOnly.participants().isEmpty());
    assertEquals(event.lastEdit().editedAt(), eventOnly.lastEdit().editedAt());
    assertTrue(eventOnly.host().isPresent());
    assertEquals(host.entityId(), eventOnly.host().orElseThrow().entityId());
    assertTrue(eventOnly.domain().isPresent());
    assertEquals(domainId, eventOnly.domain().orElseThrow().id());

    assertEquals(1, withParticipant.participants().size());
    assertEquals("maybe", withParticipant.participants().getFirst().participant().status());
    assertTrue(withParticipant.participants().getFirst().participant().hospitalityGranted());
    assertEquals(
        "Approved", withParticipant.participants().getFirst().participant().hospitalityComment());
    assertTrue(withParticipant.participants().getFirst().person().isPresent());
    assertEquals(
        participant.entityId(),
        withParticipant.participants().getFirst().person().orElseThrow().entityId());
    assertTrue(withParticipant.participants().getFirst().wasEditedInLastRevision());
    assertEquals(createdParticipant.lastEdit().editedAt(), withParticipant.lastEdit().editedAt());
    assertTrue(withParticipant.nextEdit().isPresent());
    assertFalse(withParticipant.isFirst());

    assertEquals(1, current.participants().size());
    assertEquals("yes", current.participants().getFirst().participant().status());
    assertFalse(current.participants().getFirst().participant().hospitalityGranted());
    assertEquals(
        "Denied later", current.participants().getFirst().participant().hospitalityComment());
    assertTrue(current.participants().getFirst().wasEditedInLastRevision());
    assertEquals(updatedParticipant.lastEdit().editedAt(), current.lastEdit().editedAt());
    assertTrue(current.nextEdit().isEmpty());
    assertFalse(current.isFirst());

    assertEquals(
        3,
        enrichedEventService
            .listVersionsBetween(
                actor,
                event.entityId(),
                afterEventCreate.minusSeconds(1),
                OffsetDateTime.now().plusSeconds(1))
            .size());
  }

  private AuthenticatedUser insertUser(
      String username, Set<UUID> grantedSecurityTags, Set<String> roles) {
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

    return new AuthenticatedUser(userId, username, username, "EN", roles);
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
}
