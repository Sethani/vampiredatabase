package nl.sol.vampiredatabase.api;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.name;
import static org.jooq.impl.DSL.table;

import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;
import nl.sol.vampiredatabase.auth.model.AuthenticatedUser;
import nl.sol.vampiredatabase.auth.service.PasswordService;
import nl.sol.vampiredatabase.event.model.EventWriteRequest;
import nl.sol.vampiredatabase.event.service.EventService;
import nl.sol.vampiredatabase.info.model.InfoWriteRequest;
import nl.sol.vampiredatabase.info.service.InfoService;
import nl.sol.vampiredatabase.person.model.PersonWriteRequest;
import nl.sol.vampiredatabase.person.service.PersonService;
import nl.sol.vampiredatabase.tag.model.TagWriteRequest;
import nl.sol.vampiredatabase.tag.service.TagService;
import nl.sol.vampiredatabase.testing.PostgresTestResource;
import org.jooq.DSLContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

@QuarkusTest
@QuarkusTestResource(PostgresTestResource.class)
class EventResourceTest {

  private final DSLContext dsl;
  private final PasswordService passwordService;
  private final EventService eventService;
  private final InfoService infoService;
  private final PersonService personService;
  private final TagService tagService;
  private final nl.sol.vampiredatabase.eventparticipant.service.EventParticipantService attendance;

  EventResourceTest(
      DSLContext dsl,
      PasswordService passwordService,
      EventService eventService,
      InfoService infoService,
      PersonService personService,
      TagService tagService,
      nl.sol.vampiredatabase.eventparticipant.service.EventParticipantService attendance) {
    this.dsl = dsl;
    this.passwordService = passwordService;
    this.eventService = eventService;
    this.infoService = infoService;
    this.personService = personService;
    this.tagService = tagService;
    this.attendance = attendance;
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
    dsl.deleteFrom(table(name("event"))).execute();
    dsl.deleteFrom(table(name("tag"))).execute();
    dsl.deleteFrom(table(name("translations_boon"))).execute();
    dsl.deleteFrom(table(name("translations_info"))).execute();
    dsl.deleteFrom(table(name("translations_tags"))).execute();
    dsl.deleteFrom(table(name("translations_category"))).execute();
    dsl.deleteFrom(table(name("translations_site_elements"))).execute();
    dsl.deleteFrom(table(name("user_permission"))).execute();
    dsl.deleteFrom(table(name("user_data_security"))).execute();
    dsl.deleteFrom(table(name("users"))).execute();
    dsl.deleteFrom(table(name("person"))).execute();
    dsl.deleteFrom(table(name("index_event"))).execute();
    dsl.deleteFrom(table(name("info"))).execute();
    dsl.deleteFrom(table(name("index_info"))).execute();
    dsl.deleteFrom(table(name("index_tag"))).execute();
    dsl.deleteFrom(table(name("index_category"))).execute();
    dsl.deleteFrom(table(name("index_data_security"))).execute();
    dsl.deleteFrom(table(name("index_language"))).execute();
    dsl.insertInto(table(name("index_language")))
        .columns(field(name("id")), field(name("name")))
        .values("EN", "English")
        .execute();
  }

  @Test
  void hostCanViewOwnKeeperSecuredEventButCannotEditWithoutKeeperPermission() {
    UUID keeperSecurityId = insertSecurityTag("Keeper");
    UUID domainId = insertDomainTag();
    UUID hostEntityId = insertPerson();
    UUID keeperUserId = UUID.randomUUID();
    insertUser(
        keeperUserId,
        "event-keeper",
        "secret123",
        null,
        Set.of("Keeper"),
        Set.of(keeperSecurityId));

    AuthenticatedUser keeperActor =
        new AuthenticatedUser(
            keeperUserId,
            "event-keeper",
            "event-keeper",
            "EN",
            null,
            "business",
            true,
            Set.of("Keeper"));
    UUID eventEntityId =
        eventService
            .create(
                keeperActor,
                new EventWriteRequest(
                    "Keeper Court",
                    "Domplein",
                    LocalDate.of(2026, 3, 25),
                    null,
                    null,
                    domainId,
                    hostEntityId,
                    "Hidden keeper event",
                    null,
                    null,
                    null,
                    keeperSecurityId,
                    false))
            .entityId();

    UUID hostViewerUserId = UUID.randomUUID();
    insertUser(hostViewerUserId, "host-viewer", "secret123", hostEntityId, Set.of(), Set.of());
    String accessToken = loginAndGetAccessToken("host-viewer", "secret123");

    given()
        .auth()
        .oauth2(accessToken)
        .accept(ContentType.JSON)
        .when()
        .get("/api/event/{id}", eventEntityId)
        .then()
        .statusCode(200)
        .body("event.entityId", equalTo(eventEntityId.toString()))
        .body("event.hostId", equalTo(hostEntityId.toString()));

    given()
        .auth()
        .oauth2(accessToken)
        .accept(ContentType.JSON)
        .when()
        .get("/api/event/host/{personId}", hostEntityId)
        .then()
        .statusCode(200)
        .body("$", hasSize(1))
        .body("[0].event.entityId", equalTo(eventEntityId.toString()))
        .body("[0].event.hostId", equalTo(hostEntityId.toString()));

    given()
        .auth()
        .oauth2(accessToken)
        .contentType(ContentType.JSON)
        .body(
            """
            {
              "name": "Changed Court",
              "eventDate": "2026-03-25",
              "domainId": "%s",
              "hostId": "%s",
              "indexDataSecurityId": "%s",
              "privacyInd": false
            }
            """
                .formatted(domainId, hostEntityId, keeperSecurityId))
        .when()
        .put("/api/event/{id}", eventEntityId)
        .then()
        .statusCode(403);
  }

  @Test
  void visibleEventsEndpointReturnsOnlyAccessibleEvents() {
    UUID keeperSecurityId = insertSecurityTag("Keeper");
    UUID domainId = insertDomainTag();
    UUID hostEntityId = insertPerson();
    UUID keeperUserId = UUID.randomUUID();
    insertUser(
        keeperUserId,
        "event-keeper",
        "secret123",
        null,
        Set.of("Keeper"),
        Set.of(keeperSecurityId));

    AuthenticatedUser keeperActor =
        new AuthenticatedUser(
            keeperUserId,
            "event-keeper",
            "event-keeper",
            "EN",
            null,
            "business",
            true,
            Set.of("Keeper"));
    UUID hiddenEventId =
        eventService
            .create(
                keeperActor,
                new EventWriteRequest(
                    "Keeper Court",
                    null,
                    LocalDate.of(2026, 3, 26),
                    null,
                    null,
                    domainId,
                    hostEntityId,
                    null,
                    null,
                    null,
                    null,
                    keeperSecurityId,
                    false))
            .entityId();
    UUID openEventId =
        eventService
            .create(
                keeperActor,
                new EventWriteRequest(
                    "Open Court",
                    null,
                    LocalDate.of(2026, 3, 27),
                    null,
                    null,
                    domainId,
                    hostEntityId,
                    null,
                    null,
                    null,
                    null,
                    null,
                    false))
            .entityId();

    UUID viewerUserId = UUID.randomUUID();
    insertUser(viewerUserId, "viewer", "secret123", null, Set.of(), Set.of());
    String accessToken = loginAndGetAccessToken("viewer", "secret123");

    given()
        .auth()
        .oauth2(accessToken)
        .accept(ContentType.JSON)
        .when()
        .get("/api/event")
        .then()
        .statusCode(200)
        .body("event.entityId", hasSize(1))
        .body("event.entityId[0]", equalTo(openEventId.toString()));
  }

  @Test
  void visibleEventsEndpointSupportsPagination() {
    UUID domainId = insertDomainTag();
    UUID hostEntityId = insertPerson();
    UUID keeperUserId = UUID.randomUUID();
    insertUser(keeperUserId, "event-keeper", "secret123", null, Set.of("Keeper"), Set.of());

    AuthenticatedUser keeperActor =
        new AuthenticatedUser(
            keeperUserId,
            "event-keeper",
            "event-keeper",
            "EN",
            null,
            "business",
            true,
            Set.of("Keeper"));
    UUID oldestEventId =
        eventService
            .create(
                keeperActor,
                new EventWriteRequest(
                    "Old Court",
                    null,
                    LocalDate.of(2026, 3, 24),
                    null,
                    null,
                    domainId,
                    hostEntityId,
                    null,
                    null,
                    null,
                    null,
                    null,
                    false))
            .entityId();
    UUID middleEventId =
        eventService
            .create(
                keeperActor,
                new EventWriteRequest(
                    "Middle Court",
                    null,
                    LocalDate.of(2026, 3, 25),
                    null,
                    null,
                    domainId,
                    hostEntityId,
                    null,
                    null,
                    null,
                    null,
                    null,
                    false))
            .entityId();
    UUID newestEventId =
        eventService
            .create(
                keeperActor,
                new EventWriteRequest(
                    "New Court",
                    null,
                    LocalDate.of(2026, 3, 26),
                    null,
                    null,
                    domainId,
                    hostEntityId,
                    null,
                    null,
                    null,
                    null,
                    null,
                    false))
            .entityId();

    UUID viewerUserId = UUID.randomUUID();
    insertUser(viewerUserId, "viewer", "secret123", null, Set.of(), Set.of());
    String accessToken = loginAndGetAccessToken("viewer", "secret123");

    given()
        .auth()
        .oauth2(accessToken)
        .accept(ContentType.JSON)
        .queryParam("page", 0)
        .queryParam("size", 2)
        .when()
        .get("/api/event")
        .then()
        .statusCode(200)
        .body("page", equalTo(0))
        .body("size", equalTo(2))
        .body("totalElements", equalTo(3))
        .body("totalPages", equalTo(2))
        .body("content", hasSize(2))
        .body("content[0].event.entityId", equalTo(newestEventId.toString()))
        .body("content[1].event.entityId", equalTo(middleEventId.toString()));

    given()
        .auth()
        .oauth2(accessToken)
        .accept(ContentType.JSON)
        .queryParam("page", 1)
        .queryParam("size", 2)
        .when()
        .get("/api/event")
        .then()
        .statusCode(200)
        .body("content", hasSize(1))
        .body("content[0].event.entityId", equalTo(oldestEventId.toString()));
  }

  @Test
  void keeperCanReplaceEventParticipants() {
    UUID nameInfoId = insertIndexInfo("First name");
    UUID domainId = insertDomainTag();
    UUID keeperUserId = UUID.randomUUID();
    insertUser(keeperUserId, "event-keeper", "secret123", null, Set.of("Keeper"), Set.of());

    AuthenticatedUser keeperActor =
        new AuthenticatedUser(
            keeperUserId,
            "event-keeper",
            "event-keeper",
            "EN",
            null,
            "business",
            true,
            Set.of("Keeper"));
    UUID hostEntityId =
        personService.create(keeperActor, new PersonWriteRequest(null, false)).entityId();
    UUID guestEntityId =
        personService.create(keeperActor, new PersonWriteRequest(null, false)).entityId();
    UUID eventEntityId =
        eventService
            .create(
                keeperActor,
                new EventWriteRequest(
                    "Keeper Court",
                    null,
                    LocalDate.of(2026, 3, 29),
                    null,
                    null,
                    domainId,
                    hostEntityId,
                    null,
                    null,
                    null,
                    null,
                    null,
                    false))
            .entityId();
    infoService.create(
        keeperActor, new InfoWriteRequest(nameInfoId, "Host Name", hostEntityId, null, false));
    infoService.create(
        keeperActor, new InfoWriteRequest(nameInfoId, "Guest Name", guestEntityId, null, false));

    String accessToken = loginAndGetAccessToken("event-keeper", "secret123");

    given()
        .auth()
        .oauth2(accessToken)
        .contentType(ContentType.JSON)
        .body(
            """
            {
              "participants": [
                {
                  "participantId": "%s",
                  "hospitalityGranted": true,
                  "hospitalityComment": "Granted for this gathering"
                }
              ]
            }
            """
                .formatted(guestEntityId))
        .when()
        .put("/api/event/{id}/participants", eventEntityId)
        .then()
        .statusCode(200)
        .body("$", hasSize(1))
        .body("[0].participant.entityId", notNullValue())
        .body("[0].participant.participantEntityId", equalTo(guestEntityId.toString()))
        .body("[0].participant.hospitalityGranted", equalTo(true))
        .body("[0].participant.hospitalityComment", equalTo("Granted for this gathering"))
        .body("[0].person.displayName", equalTo("Guest Name"));

    given()
        .auth()
        .oauth2(accessToken)
        .accept(ContentType.JSON)
        .when()
        .get("/api/event/{id}", eventEntityId)
        .then()
        .statusCode(200)
        .body("participants", hasSize(1))
        .body("host.displayName", equalTo("Host Name"))
        .body("participants[0].participant.participantEntityId", equalTo(guestEntityId.toString()))
        .body("participants[0].participant.hospitalityGranted", equalTo(true))
        .body(
            "participants[0].participant.hospitalityComment", equalTo("Granted for this gathering"))
        .body("participants[0].person.displayName", equalTo("Guest Name"));
  }

  @Test
  void keeperCanAddEventParticipantsFromDomainMembership() {
    UUID nameInfoId = insertIndexInfo("First name");
    UUID domainCategoryId = insertIndexCategory("domain");
    UUID citizenCategoryId = insertIndexCategory("citizen_status");
    UUID utrechtDomainId = insertIndexTag("utrecht", domainCategoryId, null);
    UUID citizenTagId = insertIndexTag("citizen", citizenCategoryId, domainCategoryId);
    UUID princeTagId = insertIndexTag("prince", citizenCategoryId, domainCategoryId);
    UUID keeperUserId = UUID.randomUUID();
    insertUser(keeperUserId, "domain-keeper", "secret123", null, Set.of("Keeper"), Set.of());

    AuthenticatedUser keeperActor =
        new AuthenticatedUser(
            keeperUserId,
            "domain-keeper",
            "domain-keeper",
            "EN",
            null,
            "business",
            true,
            Set.of("Keeper"));
    UUID hostEntityId =
        personService.create(keeperActor, new PersonWriteRequest(null, false)).entityId();
    UUID citizenEntityId =
        personService.create(keeperActor, new PersonWriteRequest(null, false)).entityId();
    UUID princeEntityId =
        personService.create(keeperActor, new PersonWriteRequest(null, false)).entityId();
    UUID outsiderEntityId =
        personService.create(keeperActor, new PersonWriteRequest(null, false)).entityId();
    UUID eventDomainId = insertDomainTag();
    UUID eventEntityId =
        eventService
            .create(
                keeperActor,
                new EventWriteRequest(
                    "Utrecht Court",
                    null,
                    LocalDate.of(2026, 3, 29),
                    null,
                    null,
                    eventDomainId,
                    hostEntityId,
                    null,
                    null,
                    null,
                    null,
                    null,
                    false))
            .entityId();

    infoService.create(
        keeperActor,
        new InfoWriteRequest(nameInfoId, "Citizen Name", citizenEntityId, null, false));
    infoService.create(
        keeperActor, new InfoWriteRequest(nameInfoId, "Prince Name", princeEntityId, null, false));
    infoService.create(
        keeperActor,
        new InfoWriteRequest(nameInfoId, "Outsider Name", outsiderEntityId, null, false));

    tagService.create(
        keeperActor,
        new TagWriteRequest(utrechtDomainId, citizenEntityId, null, null, null, null, false));
    tagService.create(
        keeperActor,
        new TagWriteRequest(princeTagId, princeEntityId, null, utrechtDomainId, null, null, false));
    tagService.create(
        keeperActor,
        new TagWriteRequest(citizenTagId, outsiderEntityId, null, null, null, null, false));

    String accessToken = loginAndGetAccessToken("domain-keeper", "secret123");

    given()
        .auth()
        .oauth2(accessToken)
        .accept(ContentType.JSON)
        .when()
        .post("/api/event/{id}/participants/domain/{domainId}", eventEntityId, utrechtDomainId)
        .then()
        .statusCode(200)
        .body("$", hasSize(2))
        .body("person.displayName", containsInAnyOrder("Citizen Name", "Prince Name"));
  }

  @Test
  void domainInclusionUsesCurrentLifecycleStateAndPreservesManualAttendance() {
    UUID domainCategory = insertIndexCategory("domain");
    UUID domain = insertIndexTag("utrecht", domainCategory, null);
    UUID citizen = insertIndexTag("citizen", insertIndexCategory("citizen_status"), domainCategory);
    UUID lifecycle = insertIndexCategory("Active");
    UUID died = insertIndexTag("died", lifecycle, null);
    UUID left = insertIndexTag("left", lifecycle, null);
    UUID inert = insertIndexTag("inert", lifecycle, null);
    UUID unrelatedDied = insertIndexTag("died", insertIndexCategory("unrelated"), null);
    UUID userId = UUID.randomUUID();
    insertUser(userId, "lifecycle-keeper", "secret123", null, Set.of("Keeper"), Set.of());
    AuthenticatedUser actor =
        new AuthenticatedUser(
            userId, "lifecycle-keeper", "Keeper", "EN", null, "business", true, Set.of("Keeper"));
    UUID eligible = createDomainPerson(actor, domain, true);
    // Duplicate direct/related memberships must yield only one new attendance row.
    tagService.create(
        actor, new TagWriteRequest(citizen, eligible, null, domain, null, null, false));
    createDomainPerson(actor, domain, false);
    UUID manual = createDomainPerson(actor, domain, true);
    tagService.create(actor, new TagWriteRequest(died, manual, null, null, null, null, false));
    for (UUID status : new UUID[] {died, left, inert}) {
      UUID excluded = createDomainPerson(actor, domain, true);
      tagService.create(
          actor, new TagWriteRequest(status, excluded, null, null, null, null, false));
    }
    UUID former = createDomainPerson(actor, domain, true);
    var oldStatus =
        tagService.create(actor, new TagWriteRequest(died, former, null, null, null, null, false));
    tagService.update(
        actor,
        oldStatus.entityId(),
        new TagWriteRequest(died, former, null, null, null, null, false, false));
    UUID inactive = createDomainPerson(actor, domain, true);
    tagService.create(
        actor, new TagWriteRequest(inert, inactive, null, null, null, null, false, false));
    UUID unrelated = createDomainPerson(actor, domain, true);
    tagService.create(
        actor, new TagWriteRequest(unrelatedDied, unrelated, null, null, null, null, false));
    UUID ownerId = UUID.randomUUID();
    insertUser(ownerId, "lifecycle-owner", "secret123", null, Set.of("Owner"), Set.of());
    AuthenticatedUser owner =
        new AuthenticatedUser(
            ownerId, "lifecycle-owner", "Owner", "EN", null, "business", true, Set.of("Owner"));
    UUID hiddenPrivateStatus = createDomainPerson(actor, domain, true);
    tagService.create(
        owner, new TagWriteRequest(died, hiddenPrivateStatus, null, null, null, null, true));
    UUID hiddenSecuredStatus = createDomainPerson(actor, domain, true);
    UUID security = insertSecurityTag("Secret lifecycle");
    tagService.create(
        owner, new TagWriteRequest(left, hiddenSecuredStatus, null, null, null, security, false));
    UUID hiddenDomain = personService.create(actor, new PersonWriteRequest(null, false)).entityId();
    tagService.create(
        owner, new TagWriteRequest(domain, hiddenDomain, null, null, null, null, true));
    UUID host = personService.create(actor, new PersonWriteRequest(null, false)).entityId();
    UUID event =
        eventService
            .create(
                actor,
                new EventWriteRequest(
                    "Lifecycle regression",
                    null,
                    LocalDate.of(2026, 12, 10),
                    null,
                    null,
                    insertDomainTag(),
                    host,
                    null,
                    null,
                    null,
                    null,
                    null,
                    false))
            .entityId();
    String token = loginAndGetAccessToken("lifecycle-keeper", "secret123");
    given()
        .auth()
        .oauth2(token)
        .contentType(ContentType.JSON)
        .body(
            new nl.sol.vampiredatabase.event.model.EventParticipantsWriteRequest(
                java.util.List.of(
                    new nl.sol.vampiredatabase.event.model.EventParticipantEntryWriteRequest(
                        manual, false, "Manually invited"))))
        .put("/api/event/{id}/participants", event)
        .then()
        .statusCode(200);
    for (int attempt = 0; attempt < 2; attempt++) {
      given()
          .auth()
          .oauth2(token)
          .post("/api/event/{id}/participants/domain/{domainId}", event, domain)
          .then()
          .statusCode(200)
          .body("$", hasSize(7))
          .body(
              "participant.participantEntityId",
              containsInAnyOrder(
                  eligible.toString(),
                  former.toString(),
                  inactive.toString(),
                  unrelated.toString(),
                  manual.toString(),
                  hiddenPrivateStatus.toString(),
                  hiddenSecuredStatus.toString()))
          .body(
              "find { it.participant.participantEntityId == '"
                  + manual
                  + "' }.participant.hospitalityGranted",
              equalTo(false))
          .body(
              "find { it.participant.participantEntityId == '"
                  + manual
                  + "' }.participant.hospitalityComment",
              equalTo("Manually invited"));
    }
    given()
        .auth()
        .oauth2(token)
        .get("/api/event/{id}", event)
        .then()
        .statusCode(200)
        .body("event.hostId", equalTo(host.toString()));
  }

  @Test
  void personAttendanceSharesRecordsWithEventEditorAndPreservesHostAndOtherGuests() {
    var f = attendanceFixture();
    String path = "/api/event/" + f.event() + "/attendance/" + f.person();
    given()
        .auth()
        .oauth2(f.token())
        .contentType(ContentType.JSON)
        .body(
            "{\"participants\":[{\"participantId\":\""
                + f.host()
                + "\",\"hospitalityGranted\":false}]}")
        .put("/api/event/{id}/participants", f.event())
        .then()
        .statusCode(200);
    for (int i = 0; i < 2; i++) {
      given()
          .auth()
          .oauth2(f.token())
          .contentType(ContentType.JSON)
          .body(
              "{\"attending\":true,\"hospitalityGranted\":true,\"hospitalityComment\":\"Welcome\"}")
          .put(path)
          .then()
          .statusCode(200)
          .body("participants", hasSize(2))
          .body("event.hostId", equalTo(f.host().toString()));
    }
    given()
        .auth()
        .oauth2(f.token())
        .get("/api/event/person/{id}", f.person())
        .then()
        .statusCode(200)
        .body("$", hasSize(1))
        .body("event.entityId", containsInAnyOrder(f.event().toString()));
    org.junit.jupiter.api.Assertions.assertEquals(1, attendanceVersions(f.person()));
    given()
        .auth()
        .oauth2(f.token())
        .contentType(ContentType.JSON)
        .body(
            "{\"attending\":true,\"hospitalityGranted\":false,\"hospitalityComment\":\"Updated\"}")
        .put(path)
        .then()
        .statusCode(200)
        .body("participants", hasSize(2))
        .body(
            "participants.find { it.participant.participantEntityId == '"
                + f.person()
                + "' }.participant.hospitalityComment",
            equalTo("Updated"));
    org.junit.jupiter.api.Assertions.assertEquals(2, attendanceVersions(f.person()));
    given()
        .auth()
        .oauth2(f.token())
        .get("/api/event/{id}/participants", f.event())
        .then()
        .statusCode(200)
        .body(
            "find { it.participant.participantEntityId == '"
                + f.person()
                + "' }.participant.hospitalityGranted",
            equalTo(false));
    given()
        .auth()
        .oauth2(f.token())
        .contentType(ContentType.JSON)
        .body(
            "{\"participants\":[{\"participantId\":\""
                + f.person()
                + "\",\"hospitalityGranted\":true,\"hospitalityComment\":\"Event editor\"}]}")
        .put("/api/event/{id}/participants", f.event())
        .then()
        .statusCode(200);
    given()
        .auth()
        .oauth2(f.token())
        .get("/api/event/person/{id}", f.person())
        .then()
        .statusCode(200)
        .body("[0].participants[0].participant.hospitalityComment", equalTo("Event editor"));
    given()
        .auth()
        .oauth2(f.token())
        .contentType(ContentType.JSON)
        .body("{\"attending\":false}")
        .put(path)
        .then()
        .statusCode(200)
        .body("participants", hasSize(0))
        .body("event.hostId", equalTo(f.host().toString()));
    given()
        .auth()
        .oauth2(f.token())
        .get("/api/event/person/{id}", f.person())
        .then()
        .statusCode(200)
        .body("$", hasSize(0));
    // Host-only events remain visible even after attendance is removed.
    given()
        .auth()
        .oauth2(f.token())
        .get("/api/event/person/{id}", f.host())
        .then()
        .statusCode(200)
        .body("$", hasSize(1));
  }

  @Test
  void attendanceRequiresEventEditPermissionAndVisiblePersonAndEvent() {
    var f = attendanceFixture();
    UUID readerId = UUID.randomUUID();
    insertUser(readerId, "attendance-reader", "secret123", null, Set.of("Read"), Set.of());
    UUID writerId = UUID.randomUUID();
    insertUser(writerId, "attendance-writer", "secret123", null, Set.of("Read", "Write"), Set.of());
    for (String user : new String[] {"attendance-reader", "attendance-writer"}) {
      given()
          .auth()
          .oauth2(loginAndGetAccessToken(user, "secret123"))
          .contentType(ContentType.JSON)
          .body("{\"attending\":true}")
          .put("/api/event/{id}/attendance/{person}", f.event(), f.person())
          .then()
          .statusCode(403);
    }
    UUID security = insertSecurityTag("Attendance secret");
    dsl.insertInto(table(name("user_data_security")))
        .columns(field(name("id")), field(name("user_id")), field(name("index_data_security_id")))
        .values(UUID.randomUUID(), f.actor().id(), security)
        .execute();
    UUID hidden =
        personService.create(f.actor(), new PersonWriteRequest(security, false)).entityId();
    dsl.deleteFrom(table(name("user_data_security")))
        .where(field(name("user_id"), UUID.class).eq(f.actor().id()))
        .execute();
    given()
        .auth()
        .oauth2(f.token())
        .get("/api/event/person/{id}", hidden)
        .then()
        .statusCode(org.hamcrest.Matchers.anyOf(equalTo(403), equalTo(404)));
    given()
        .auth()
        .oauth2(f.token())
        .contentType(ContentType.JSON)
        .body("{\"attending\":true}")
        .put("/api/event/{id}/attendance/{person}", f.event(), hidden)
        .then()
        .statusCode(org.hamcrest.Matchers.anyOf(equalTo(403), equalTo(404)));
    UUID privateEvent =
        eventService
            .create(
                f.actor(),
                new EventWriteRequest(
                    "Private attendance",
                    null,
                    LocalDate.of(2026, 12, 10),
                    null,
                    null,
                    null,
                    f.host(),
                    null,
                    null,
                    null,
                    null,
                    null,
                    true))
            .entityId();
    given()
        .auth()
        .oauth2(f.token())
        .contentType(ContentType.JSON)
        .body("{\"attending\":true}")
        .put("/api/event/{id}/attendance/{person}", privateEvent, f.person())
        .then()
        .statusCode(200);
    String reader = loginAndGetAccessToken("attendance-reader", "secret123");
    given()
        .auth()
        .oauth2(reader)
        .get("/api/event/person/{id}", f.person())
        .then()
        .statusCode(200)
        .body("$", hasSize(0));
    // Another Keeper still cannot modify a private event owned by somebody else.
    UUID otherId = UUID.randomUUID();
    insertUser(otherId, "attendance-other", "secret123", null, Set.of("Read", "Keeper"), Set.of());
    given()
        .auth()
        .oauth2(loginAndGetAccessToken("attendance-other", "secret123"))
        .contentType(ContentType.JSON)
        .body("{\"attending\":true}")
        .put("/api/event/{id}/attendance/{person}", privateEvent, f.person())
        .then()
        .statusCode(403);
    given()
        .auth()
        .oauth2(f.token())
        .contentType(ContentType.JSON)
        .body("{}")
        .put("/api/event/{id}/attendance/{person}", f.event(), f.person())
        .then()
        .statusCode(400);
    given()
        .auth()
        .oauth2(f.token())
        .contentType(ContentType.JSON)
        .body("null")
        .put("/api/event/{id}/attendance/{person}", f.event(), f.person())
        .then()
        .statusCode(400);
    given()
        .auth()
        .oauth2(f.token())
        .contentType(ContentType.JSON)
        .body("{\"attending\":true}")
        .put("/api/event/{id}/attendance/{person}", f.event(), UUID.randomUUID())
        .then()
        .statusCode(404);
  }

  @Test
  void concurrentAttendanceRegistrationDoesNotCreateDuplicateRecords() {
    var f = attendanceFixture();
    var calls =
        java.util.stream.IntStream.range(0, 3)
            .mapToObj(
                i ->
                    java.util.concurrent.CompletableFuture.supplyAsync(
                        () ->
                            given()
                                .auth()
                                .oauth2(f.token())
                                .contentType(ContentType.JSON)
                                .body("{\"attending\":true,\"hospitalityGranted\":true}")
                                .put("/api/event/{id}/attendance/{person}", f.event(), f.person())
                                .statusCode()))
            .toList();
    calls.forEach(call -> org.junit.jupiter.api.Assertions.assertEquals(200, call.join()));
    org.junit.jupiter.api.Assertions.assertEquals(1, attendanceVersions(f.person()));
    given()
        .auth()
        .oauth2(f.token())
        .get("/api/event/person/{id}", f.person())
        .then()
        .statusCode(200)
        .body("$", hasSize(1));
  }

  private int attendanceVersions(UUID person) {
    return dsl.fetchCount(
        dsl.selectFrom(table(name("event_participant")))
            .where(field(name("participant_entity_id"), UUID.class).eq(person)));
  }

  private AttendanceFixture attendanceFixture() {
    UUID userId = UUID.randomUUID();
    insertUser(userId, "attendance-keeper", "secret123", null, Set.of("Read", "Keeper"), Set.of());
    var actor =
        new AuthenticatedUser(
            userId,
            "attendance-keeper",
            "Keeper",
            "EN",
            null,
            "business",
            true,
            Set.of("Read", "Keeper"));
    UUID host = personService.create(actor, new PersonWriteRequest(null, false)).entityId();
    UUID person = personService.create(actor, new PersonWriteRequest(null, false)).entityId();
    UUID event =
        eventService
            .create(
                actor,
                new EventWriteRequest(
                    "Attendance regression",
                    null,
                    LocalDate.of(2026, 12, 10),
                    null,
                    null,
                    null,
                    host,
                    null,
                    null,
                    null,
                    null,
                    null,
                    false))
            .entityId();
    return new AttendanceFixture(
        actor, host, person, event, loginAndGetAccessToken("attendance-keeper", "secret123"));
  }

  private record AttendanceFixture(
      AuthenticatedUser actor, UUID host, UUID person, UUID event, String token) {}

  private UUID createDomainPerson(AuthenticatedUser actor, UUID domain, boolean current) {
    UUID person = personService.create(actor, new PersonWriteRequest(null, false)).entityId();
    tagService.create(
        actor, new TagWriteRequest(domain, person, null, null, null, null, false, current));
    return person;
  }

  private void insertUser(
      UUID userId,
      String username,
      String password,
      UUID personEntityId,
      Set<String> permissions,
      Set<UUID> dataSecurityIds) {
    dsl.insertInto(table(name("users")))
        .columns(
            field(name("id")),
            field(name("username")),
            field(name("display_name")),
            field(name("password_hash")),
            field(name("language_id")),
            field(name("person_entity_id")),
            field(name("active")))
        .values(
            userId, username, username, passwordService.hash(password), "EN", personEntityId, true)
        .execute();

    for (String permission : permissions) {
      UUID permissionId =
          dsl.select(field(name("id"), UUID.class))
              .from(table(name("index_user_permission")))
              .where(field(name("name")).eq(permission))
              .fetchOne(field(name("id"), UUID.class));
      if (permissionId == null) {
        permissionId = UUID.randomUUID();
        dsl.insertInto(table(name("index_user_permission")))
            .columns(field(name("id")), field(name("name")))
            .values(permissionId, permission)
            .execute();
      }

      dsl.insertInto(table(name("user_permission")))
          .columns(
              field(name("id")), field(name("user_id")), field(name("index_user_permission_id")))
          .values(UUID.randomUUID(), userId, permissionId)
          .execute();
    }

    for (UUID dataSecurityId : dataSecurityIds) {
      dsl.insertInto(table(name("user_data_security")))
          .columns(field(name("id")), field(name("user_id")), field(name("index_data_security_id")))
          .values(UUID.randomUUID(), userId, dataSecurityId)
          .execute();
    }
  }

  private UUID insertSecurityTag(String securityName) {
    UUID id = UUID.randomUUID();
    dsl.insertInto(table(name("index_data_security")))
        .columns(field(name("id")), field(name("name")))
        .values(id, securityName)
        .execute();
    return id;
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

  private UUID insertDomainTag() {
    UUID categoryId = insertIndexCategory("event_domain");
    return insertIndexTag("event_domain_tag", categoryId, null);
  }

  private UUID insertIndexInfo(String name) {
    UUID id = UUID.randomUUID();
    dsl.insertInto(table(name("index_info")))
        .columns(
            field(name("id")),
            field(name("name")),
            field(name("base_info")),
            field(name("view_order")))
        .values(id, name, true, 1)
        .execute();
    return id;
  }

  private UUID insertIndexCategory(String nameValue) {
    UUID id = UUID.randomUUID();
    dsl.insertInto(table(name("index_category")))
        .columns(field(name("id")), field(name("name")))
        .values(id, nameValue)
        .execute();
    return id;
  }

  private UUID insertIndexTag(String nameValue, UUID categoryId, UUID relatedCategoryId) {
    UUID id = UUID.randomUUID();
    dsl.insertInto(table(name("index_tag")))
        .columns(
            field(name("id")),
            field(name("name")),
            field(name("category_id")),
            field(name("related_category_id")))
        .values(id, nameValue, categoryId, relatedCategoryId)
        .execute();
    return id;
  }

  private String loginAndGetAccessToken(String username, String password) {
    return given()
        .contentType(ContentType.JSON)
        .body("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}")
        .when()
        .post("/api/auth/login")
        .then()
        .statusCode(200)
        .extract()
        .path("accessToken");
  }

  @Test
  void annualMatrixKeepsEmptyAndSameDayEventsAndCountsDistinctCurrentGuests() {
    var f = annualFixture();
    UUID person = personService.create(f.actor(), new PersonWriteRequest(null, false)).entityId();
    UUID duplicateName =
        personService.create(f.actor(), new PersonWriteRequest(null, false)).entityId();
    UUID firstName = insertIndexInfo("annual_name");
    infoService.create(f.actor(), new InfoWriteRequest(firstName, "Ada", person, null, false));
    infoService.create(
        f.actor(), new InfoWriteRequest(firstName, "Ada", duplicateName, null, false));
    UUID jan = annualEvent(f, "January", LocalDate.of(2026, 1, 1), null, false);
    UUID dec = annualEvent(f, "December A", LocalDate.of(2026, 12, 31), null, false);
    UUID sameDay = annualEvent(f, "December B", LocalDate.of(2026, 12, 31), null, false);
    UUID empty = annualEvent(f, "Empty", LocalDate.of(2026, 5, 1), null, false);
    UUID before = annualEvent(f, "Before", LocalDate.of(2025, 12, 31), null, false);
    UUID after = annualEvent(f, "After", LocalDate.of(2027, 1, 1), null, false);
    UUID removed = annualEvent(f, "Removed", LocalDate.of(2026, 3, 1), null, false);
    annualGuest(f, jan, person, "guest");
    annualGuest(f, jan, person, "guest");
    annualGuest(f, dec, person, "guest");
    annualGuest(f, sameDay, duplicateName, "guest");
    annualGuest(f, before, person, "guest");
    annualGuest(f, after, person, "guest");
    annualGuest(f, empty, person, "host");
    var historic = annualGuest(f, empty, person, "guest");
    attendance.delete(f.actor(), historic.entityId());
    eventService.delete(f.actor(), removed);
    int rowsBefore = dsl.fetchCount(table(name("event_participant")));
    int metadataBefore = dsl.fetchCount(table(name("metadata")));
    var result =
        annualGet(f.token(), f.domain(), 2026, 0, 1)
            .then()
            .statusCode(200)
            .body("events", hasSize(4))
            .body("events[0].entityId", equalTo(jan.toString()))
            .body("events[1].entityId", equalTo(empty.toString()))
            .body("events.findAll { it.eventDate == '2026-12-31' }", hasSize(2))
            .body("people.totalElements", equalTo(2))
            .body("people.totalPages", equalTo(2))
            .body("people.content[0].entityId", equalTo(person.toString()))
            .body("people.content[0].total", equalTo(2))
            .body("people.content[0].attendedEventIds", hasSize(2))
            .body("people.content[0].displayName", equalTo("Ada"));
    annualGet(f.token(), f.domain(), 2026, 1, 1)
        .then()
        .statusCode(200)
        .body("people.content[0].entityId", equalTo(duplicateName.toString()))
        .body("people.content[0].total", equalTo(1));
    org.junit.jupiter.api.Assertions.assertEquals(
        rowsBefore, dsl.fetchCount(table(name("event_participant"))));
    org.junit.jupiter.api.Assertions.assertEquals(
        metadataBefore, dsl.fetchCount(table(name("metadata"))));
  }

  @Test
  void annualMatrixFiltersSecuredPrivateAndInactivePeopleAndNamesBeforeTotalsAndCsv() {
    var f = annualFixture();
    UUID secured = insertSecurityTag("Annual restricted");
    dsl.insertInto(table(name("user_data_security")))
        .columns(field(name("id")), field(name("user_id")), field(name("index_data_security_id")))
        .values(UUID.randomUUID(), f.actor().id(), secured)
        .execute();
    UUID visible = personService.create(f.actor(), new PersonWriteRequest(null, false)).entityId();
    UUID privatePerson =
        personService.create(f.actor(), new PersonWriteRequest(null, true)).entityId();
    UUID securedPerson =
        personService.create(f.actor(), new PersonWriteRequest(secured, false)).entityId();
    UUID inactive = personService.create(f.actor(), new PersonWriteRequest(null, false)).entityId();
    UUID deletedOnly =
        personService.create(f.actor(), new PersonWriteRequest(null, false)).entityId();
    UUID event = annualEvent(f, "Public", LocalDate.of(2026, 2, 1), null, false);
    UUID secretEvent = annualEvent(f, "Secret event", LocalDate.of(2026, 3, 1), secured, false);
    UUID privateEvent = annualEvent(f, "Private event", LocalDate.of(2026, 4, 1), null, true);
    for (UUID p : java.util.List.of(visible, privatePerson, securedPerson, inactive))
      annualGuest(f, event, p, "guest");
    annualGuest(f, secretEvent, deletedOnly, "guest");
    annualGuest(f, privateEvent, visible, "guest");
    personService.delete(f.actor(), inactive);
    UUID name = insertIndexInfo("annual_private_name");
    infoService.create(
        f.actor(), new InfoWriteRequest(name, "DO_NOT_LEAK", visible, secured, false));
    UUID reader = UUID.randomUUID();
    insertUser(reader, "annual-reader", "secret123", null, Set.of("Read"), Set.of());
    String token = loginAndGetAccessToken("annual-reader", "secret123");
    annualGet(token, f.domain(), 2026, 0, 50)
        .then()
        .statusCode(200)
        .body("events", hasSize(1))
        .body("people.totalElements", equalTo(1))
        .body("people.content[0].entityId", equalTo(visible.toString()))
        .body("people.content[0].displayName", equalTo("Person"))
        .body("people.content[0].total", equalTo(1));
    String csv =
        given()
            .auth()
            .oauth2(token)
            .accept("text/csv")
            .queryParam("domainId", f.domain())
            .queryParam("year", 2026)
            .get("/api/event/attendance-overview/csv")
            .then()
            .statusCode(200)
            .contentType("text/csv")
            .extract()
            .asString();
    org.junit.jupiter.api.Assertions.assertFalse(csv.contains("DO_NOT_LEAK"));
    org.junit.jupiter.api.Assertions.assertFalse(csv.contains(secretEvent.toString()));
    org.junit.jupiter.api.Assertions.assertFalse(csv.contains(privatePerson.toString()));
    org.junit.jupiter.api.Assertions.assertFalse(csv.contains(securedPerson.toString()));
    org.junit.jupiter.api.Assertions.assertTrue(csv.contains(visible.toString()));
  }

  @Test
  void annualMatrixAndCsvRequireActiveAuthenticationValidateRangesAndHandleEmptyYears() {
    var f = annualFixture();
    given()
        .queryParam("domainId", f.domain())
        .get("/api/event/attendance-overview")
        .then()
        .statusCode(401);
    for (int year : new int[] {0, 9999})
      annualGet(f.token(), f.domain(), year, 0, 50).then().statusCode(400);
    annualGet(f.token(), f.domain(), 2026, 0, 101).then().statusCode(400);
    annualGet(f.token(), f.domain(), 2026, -1, 50).then().statusCode(400);
    given().auth().oauth2(f.token()).get("/api/event/attendance-overview").then().statusCode(400);
    annualGet(f.token(), f.domain(), 2026, 0, 50)
        .then()
        .statusCode(200)
        .body("events", hasSize(0))
        .body("people.totalElements", equalTo(0));
    dsl.update(table(name("users")))
        .set(field(name("active")), false)
        .where(field(name("id")).eq(f.actor().id()))
        .execute();
    annualGet(f.token(), f.domain(), 2026, 0, 50).then().statusCode(403);
    given()
        .auth()
        .oauth2(f.token())
        .accept("text/csv")
        .queryParam("domainId", f.domain())
        .get("/api/event/attendance-overview/csv")
        .then()
        .statusCode(403);
  }

  private AnnualFixture annualFixture() {
    UUID id = UUID.randomUUID();
    insertUser(id, "annual-keeper", "secret123", null, Set.of("Read", "Write", "Keeper"), Set.of());
    var actor =
        new AuthenticatedUser(
            id,
            "annual-keeper",
            "Annual keeper",
            "EN",
            null,
            "business",
            true,
            Set.of("Read", "Write", "Keeper"));
    return new AnnualFixture(
        actor, insertDomainTag(), loginAndGetAccessToken("annual-keeper", "secret123"));
  }

  @Test
  void annualCsvIncludesEveryPersonRatherThanOnlyTheCurrentPageAndKeepsEmptyColumns() {
    var f = annualFixture();
    UUID event = annualEvent(f, "Guest event", LocalDate.of(2026, 6, 1), null, false);
    UUID empty = annualEvent(f, "Empty event", LocalDate.of(2026, 7, 1), null, false);
    for (int i = 0; i < 51; i++) {
      UUID person = personService.create(f.actor(), new PersonWriteRequest(null, false)).entityId();
      annualGuest(f, event, person, "guest");
    }
    annualGet(f.token(), f.domain(), 2026, 0, 1)
        .then()
        .statusCode(200)
        .body("people.content", hasSize(1))
        .body("people.totalElements", equalTo(51));
    String csv =
        given()
            .auth()
            .oauth2(f.token())
            .accept("text/csv")
            .queryParam("domainId", f.domain())
            .queryParam("year", 2026)
            .get("/api/event/attendance-overview/csv")
            .then()
            .statusCode(200)
            .header("Cache-Control", equalTo("no-store"))
            .extract()
            .asString();
    org.junit.jupiter.api.Assertions.assertEquals(52L, csv.lines().count());
    org.junit.jupiter.api.Assertions.assertTrue(csv.contains(empty.toString()));
    org.junit.jupiter.api.Assertions.assertTrue(csv.contains(event.toString()));
  }

  private UUID annualEvent(
      AnnualFixture f, String label, LocalDate date, UUID security, boolean privacy) {
    return eventService
        .create(
            f.actor(),
            new EventWriteRequest(
                label,
                null,
                date,
                null,
                null,
                f.domain(),
                null,
                null,
                null,
                null,
                null,
                security,
                privacy))
        .entityId();
  }

  private nl.sol.vampiredatabase.eventparticipant.model.EventParticipantVersion annualGuest(
      AnnualFixture f, UUID event, UUID person, String status) {
    return attendance.create(
        f.actor(),
        new nl.sol.vampiredatabase.eventparticipant.model.EventParticipantWriteRequest(
            event, person, status, false, null));
  }

  private io.restassured.response.Response annualGet(
      String token, UUID domain, int year, int page, int size) {
    return given()
        .auth()
        .oauth2(token)
        .accept(ContentType.JSON)
        .queryParam("domainId", domain)
        .queryParam("year", year)
        .queryParam("page", page)
        .queryParam("size", size)
        .get("/api/event/attendance-overview");
  }

  private record AnnualFixture(AuthenticatedUser actor, UUID domain, String token) {}
}
