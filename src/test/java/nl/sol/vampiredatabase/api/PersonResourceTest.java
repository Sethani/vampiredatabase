package nl.sol.vampiredatabase.api;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.name;
import static org.jooq.impl.DSL.table;

import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Set;
import java.util.UUID;
import nl.sol.vampiredatabase.auth.model.AuthenticatedUser;
import nl.sol.vampiredatabase.auth.service.PasswordService;
import nl.sol.vampiredatabase.boon.model.BoonWriteRequest;
import nl.sol.vampiredatabase.boon.service.BoonService;
import nl.sol.vampiredatabase.event.model.EventWriteRequest;
import nl.sol.vampiredatabase.event.service.EventService;
import nl.sol.vampiredatabase.eventparticipant.model.EventParticipantVersion;
import nl.sol.vampiredatabase.eventparticipant.model.EventParticipantWriteRequest;
import nl.sol.vampiredatabase.eventparticipant.service.EventParticipantService;
import nl.sol.vampiredatabase.info.model.InfoWriteRequest;
import nl.sol.vampiredatabase.info.service.InfoService;
import nl.sol.vampiredatabase.person.model.PersonVersion;
import nl.sol.vampiredatabase.person.model.PersonWriteRequest;
import nl.sol.vampiredatabase.person.service.PersonService;
import nl.sol.vampiredatabase.tag.model.TagVersion;
import nl.sol.vampiredatabase.tag.model.TagWriteRequest;
import nl.sol.vampiredatabase.tag.service.TagService;
import nl.sol.vampiredatabase.testing.PostgresTestResource;
import org.jooq.DSLContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

@QuarkusTest
@QuarkusTestResource(PostgresTestResource.class)
class PersonResourceTest {

  private final DSLContext dsl;
  private final PasswordService passwordService;
  private final PersonService personService;
  private final BoonService boonService;
  private final EventService eventService;
  private final EventParticipantService eventParticipantService;
  private final InfoService infoService;
  private final TagService tagService;

  PersonResourceTest(
      DSLContext dsl,
      PasswordService passwordService,
      PersonService personService,
      BoonService boonService,
      EventService eventService,
      EventParticipantService eventParticipantService,
      InfoService infoService,
      TagService tagService) {
    this.dsl = dsl;
    this.passwordService = passwordService;
    this.personService = personService;
    this.boonService = boonService;
    this.eventService = eventService;
    this.eventParticipantService = eventParticipantService;
    this.infoService = infoService;
    this.tagService = tagService;
  }

  @BeforeEach
  void setUp() {
    dsl.deleteFrom(table(name("metadata"))).execute();
    dsl.deleteFrom(table(name("change_set"))).execute();
    dsl.deleteFrom(table(name("rollback_group_target"))).execute();
    dsl.deleteFrom(table(name("rollback_group"))).execute();
    dsl.deleteFrom(table(name("history_group"))).execute();
    dsl.deleteFrom(table(name("boon"))).execute();
    dsl.deleteFrom(table(name("info"))).execute();
    dsl.deleteFrom(table(name("tag"))).execute();
    dsl.deleteFrom(table(name("event_participant"))).execute();
    dsl.deleteFrom(table(name("event"))).execute();
    dsl.deleteFrom(table(name("index_boon"))).execute();
    dsl.deleteFrom(table(name("index_event"))).execute();
    dsl.deleteFrom(table(name("translations_boon"))).execute();
    dsl.deleteFrom(table(name("refresh_tokens"))).execute();
    dsl.deleteFrom(table(name("user_permission"))).execute();
    dsl.deleteFrom(table(name("user_data_security"))).execute();
    dsl.deleteFrom(table(name("users"))).execute();
    dsl.deleteFrom(table(name("person"))).execute();
    dsl.deleteFrom(table(name("index_tag"))).execute();
    dsl.deleteFrom(table(name("index_category"))).execute();
    dsl.deleteFrom(table(name("index_info"))).execute();
    dsl.deleteFrom(table(name("index_language"))).execute();
  }

  @Test
  void getPersonReturnsRecursivePersonPayload() {
    insertLanguage("EN", "English");
    UUID userId = UUID.randomUUID();
    insertUser(userId, "person-user", "secret123");
    AuthenticatedUser actor =
        new AuthenticatedUser(userId, "person-user", "Person User", "EN", Set.of());

    UUID nameInfoId = insertIndexInfo("First name", true);
    UUID domainCategoryId = insertCategory("Domain");
    UUID roleCategoryId = insertCategory("Role");
    UUID domainIndexId = insertIndexTag("Utrecht", domainCategoryId);
    UUID sheriffIndexId = insertIndexTag("Sheriff", roleCategoryId);

    PersonVersion domainPerson = personService.create(actor, new PersonWriteRequest(null, false));
    PersonVersion sheriffPerson = personService.create(actor, new PersonWriteRequest(null, false));

    infoService.create(
        actor, new InfoWriteRequest(nameInfoId, "Andreas", sheriffPerson.entityId(), null, false));
    TagVersion domainTag =
        tagService.create(
            actor,
            new TagWriteRequest(
                domainIndexId, domainPerson.entityId(), null, null, null, null, false));
    tagService.create(
        actor,
        new TagWriteRequest(
            sheriffIndexId,
            sheriffPerson.entityId(),
            domainTag.entityId(),
            null,
            null,
            null,
            false));

    String accessToken = loginAndGetAccessToken("person-user", "secret123");

    given()
        .auth()
        .oauth2(accessToken)
        .queryParam("recursionDepth", 1)
        .when()
        .get("/api/person/{id}", sheriffPerson.entityId())
        .then()
        .statusCode(200)
        .body("id", equalTo(sheriffPerson.entityId().toString()))
        .body("displayName", equalTo("Andreas"))
        .body("level", equalTo(1))
        .body("infos", hasSize(1))
        .body("infos[0].indexId", equalTo(nameInfoId.toString()))
        .body("infos[0].value", equalTo("Andreas"))
        .body("tags", hasSize(1))
        .body("tags[0].name", equalTo("Sheriff"))
        .body("tags[0].target.type", equalTo("person"))
        .body("tags[0].target.person.id", equalTo(domainPerson.entityId().toString()));
  }

  @Test
  void writeUserCanCreatePersonAggregate() {
    insertLanguage("EN", "English");
    UUID userId = UUID.randomUUID();
    insertUser(userId, "writer", "secret123");
    grantPermission(userId, "Write");

    UUID firstNameInfoId = insertIndexInfo("First name", true, 0);
    UUID lastNameInfoId = insertIndexInfo("Last name", true, 1);
    UUID domainCategoryId = insertCategory("Domain");
    UUID roleCategoryId = insertCategory("Role");
    UUID domainIndexId = insertIndexTag("Utrecht", domainCategoryId);
    UUID sheriffIndexId = insertIndexTag("Sheriff", roleCategoryId, null, domainCategoryId);

    String accessToken = loginAndGetAccessToken("writer", "secret123");

    given()
        .auth()
        .oauth2(accessToken)
        .contentType(ContentType.JSON)
        .body(
            """
            {
              "infos": [
                {"indexId": "%s", "value": "Andreas"},
                {"indexId": "%s", "value": "Backlund"}
              ],
              "tags": [
                {"indexId": "%s"},
                {"indexId": "%s", "relatedIndexTagId": "%s"}
              ]
            }
            """
                .formatted(
                    firstNameInfoId, lastNameInfoId, domainIndexId, sheriffIndexId, domainIndexId))
        .when()
        .post("/api/person")
        .then()
        .statusCode(201)
        .body("displayName", equalTo("Andreas Backlund"))
        .body("infos", hasSize(2))
        .body("tags", hasSize(2))
        .body("tags.name", hasItem("Sheriff"));
  }

  @Test
  void createPersonCanMarkInfoAndTagAsFormer() {
    insertLanguage("EN", "English");
    UUID userId = UUID.randomUUID();
    insertUser(userId, "writer-former", "secret123");
    grantPermission(userId, "Write");

    UUID firstNameInfoId = insertIndexInfo("First name", true, 0);
    UUID domainCategoryId = insertCategory("Domain");
    UUID domainIndexId = insertIndexTag("Utrecht", domainCategoryId);

    String accessToken = loginAndGetAccessToken("writer-former", "secret123");

    given()
        .auth()
        .oauth2(accessToken)
        .contentType(ContentType.JSON)
        .body(
            """
            {
              "infos": [
                {"indexId": "%s", "value": "Andreas", "currentInd": false}
              ],
              "tags": [
                {"indexId": "%s", "currentInd": false}
              ]
            }
            """
                .formatted(firstNameInfoId, domainIndexId))
        .when()
        .post("/api/person")
        .then()
        .statusCode(201)
        .body("infos[0].currentInd", equalTo(false))
        .body("tags[0].currentInd", equalTo(false))
        .body("tags[0].name", equalTo("Former Utrecht"));
  }

  @Test
  void replacePersonUpdatesInfosAndTags() {
    insertLanguage("EN", "English");
    UUID userId = UUID.randomUUID();
    insertUser(userId, "editor", "secret123");
    grantPermission(userId, "Write");

    AuthenticatedUser actor =
        new AuthenticatedUser(
            userId, "editor", "Editor", "EN", null, "business", true, Set.of("Write"));

    UUID firstNameInfoId = insertIndexInfo("First name", true, 0);
    UUID lastNameInfoId = insertIndexInfo("Last name", true, 1);
    UUID domainCategoryId = insertCategory("Domain");
    UUID domainIndexId = insertIndexTag("Utrecht", domainCategoryId);

    PersonVersion person = personService.create(actor, new PersonWriteRequest(null, false));
    var firstName =
        infoService.create(
            actor,
            new InfoWriteRequest(firstNameInfoId, "Andreas", person.entityId(), null, false));
    var lastName =
        infoService.create(
            actor,
            new InfoWriteRequest(lastNameInfoId, "Backlund", person.entityId(), null, false));
    var domainTag =
        tagService.create(
            actor,
            new TagWriteRequest(domainIndexId, person.entityId(), null, null, null, null, false));

    String accessToken = loginAndGetAccessToken("editor", "secret123");

    given()
        .auth()
        .oauth2(accessToken)
        .contentType(ContentType.JSON)
        .body(
            """
            {
              "infos": [
                {"id": "%s", "indexId": "%s", "value": "Andreas"},
                {"id": "%s", "indexId": "%s", "value": "Vale"}
              ],
              "tags": []
            }
            """
                .formatted(
                    firstName.entityId(), firstNameInfoId, lastName.entityId(), lastNameInfoId))
        .when()
        .put("/api/person/{id}", person.entityId())
        .then()
        .statusCode(200)
        .body("displayName", equalTo("Andreas Vale"))
        .body("infos", hasSize(2))
        .body("tags", hasSize(0));

    given()
        .auth()
        .oauth2(accessToken)
        .when()
        .get("/api/person/{id}", person.entityId())
        .then()
        .statusCode(200)
        .body("displayName", equalTo("Andreas Vale"))
        .body("tags", hasSize(0));
  }

  @Test
  void deletePersonClosesOwnedRowsAndDependentTags() {
    insertLanguage("EN", "English");
    UUID userId = UUID.randomUUID();
    insertUser(userId, "remover", "secret123");
    grantPermission(userId, "Write");
    grantPermission(userId, "Keeper");

    AuthenticatedUser actor =
        new AuthenticatedUser(
            userId, "remover", "Remover", "EN", null, "business", true, Set.of("Write", "Keeper"));

    UUID firstNameInfoId = insertIndexInfo("First name", true, 0);
    UUID domainCategoryId = insertCategory("Domain");
    UUID roleCategoryId = insertCategory("Role");
    UUID domainIndexId = insertIndexTag("Utrecht", domainCategoryId);
    UUID sheriffIndexId = insertIndexTag("Sheriff", roleCategoryId, domainIndexId, null);
    UUID boonTypeId = insertIndexBoon("Major Boon", (short) 3);

    PersonVersion removedPerson = personService.create(actor, new PersonWriteRequest(null, false));
    PersonVersion dependentPerson =
        personService.create(actor, new PersonWriteRequest(null, false));

    var firstName =
        infoService.create(
            actor,
            new InfoWriteRequest(
                firstNameInfoId, "Andreas", removedPerson.entityId(), null, false));
    TagVersion domainTag =
        tagService.create(
            actor,
            new TagWriteRequest(
                domainIndexId, removedPerson.entityId(), null, null, null, null, false));
    TagVersion dependentTag =
        tagService.create(
            actor,
            new TagWriteRequest(
                sheriffIndexId,
                dependentPerson.entityId(),
                domainTag.entityId(),
                null,
                null,
                null,
                false));
    var boon =
        boonService.create(
            actor,
            new BoonWriteRequest(
                removedPerson.entityId(),
                dependentPerson.entityId(),
                boonTypeId,
                OffsetDateTime.parse("2026-03-20T12:00:00Z"),
                null,
                null,
                false));
    UUID eventDomainId = insertDomainTag();
    UUID eventEntityId =
        eventService
            .create(
                actor,
                new EventWriteRequest(
                    "Court",
                    null,
                    LocalDate.of(2026, 3, 29),
                    null,
                    null,
                    eventDomainId,
                    dependentPerson.entityId(),
                    null,
                    null,
                    null,
                    null,
                    null,
                    false))
            .entityId();
    EventParticipantVersion attendance =
        eventParticipantService.create(
            actor,
            new EventParticipantWriteRequest(
                eventEntityId, removedPerson.entityId(), "guest", false, null));

    String accessToken = loginAndGetAccessToken("remover", "secret123");

    given()
        .auth()
        .oauth2(accessToken)
        .when()
        .delete("/api/person/{id}", removedPerson.entityId())
        .then()
        .statusCode(204);

    given()
        .auth()
        .oauth2(accessToken)
        .when()
        .get("/api/person/{id}", removedPerson.entityId())
        .then()
        .statusCode(404);

    org.junit.jupiter.api.Assertions.assertFalse(
        dsl.fetchExists(
            table(name("person")),
            field(name("entity_id"))
                .eq(removedPerson.entityId())
                .and(field(name("current_ind")).eq(true))));
    org.junit.jupiter.api.Assertions.assertFalse(
        dsl.fetchExists(
            table(name("info")),
            field(name("entity_id"))
                .eq(firstName.entityId())
                .and(field(name("current_ind")).eq(true))));
    org.junit.jupiter.api.Assertions.assertFalse(
        dsl.fetchExists(
            table(name("tag")),
            field(name("entity_id"))
                .eq(domainTag.entityId())
                .and(field(name("current_ind")).eq(true))));
    org.junit.jupiter.api.Assertions.assertFalse(
        dsl.fetchExists(
            table(name("tag")),
            field(name("entity_id"))
                .eq(dependentTag.entityId())
                .and(field(name("current_ind")).eq(true))));
    org.junit.jupiter.api.Assertions.assertFalse(
        dsl.fetchExists(
            table(name("boon")),
            field(name("entity_id")).eq(boon.entityId()).and(field(name("current_ind")).eq(true))));
    org.junit.jupiter.api.Assertions.assertFalse(
        dsl.fetchExists(
            table(name("event_participant")),
            field(name("entity_id"))
                .eq(attendance.entityId())
                .and(field(name("current_ind")).eq(true))));
  }

  @Test
  void createPersonRequiresWritePermission() {
    insertLanguage("EN", "English");
    UUID userId = UUID.randomUUID();
    insertUser(userId, "reader", "secret123");
    UUID firstNameInfoId = insertIndexInfo("First name", true);

    String accessToken = loginAndGetAccessToken("reader", "secret123");

    given()
        .auth()
        .oauth2(accessToken)
        .contentType(ContentType.JSON)
        .body(
            """
            {
              "infos": [
                {"indexId": "%s", "value": "Denied"}
              ],
              "tags": []
            }
            """
                .formatted(firstNameInfoId))
        .when()
        .post("/api/person")
        .then()
        .statusCode(403);
  }

  @Test
  void writeUserCanAssignSecurityAndPrivacyToPersonAndFields() {
    insertLanguage("EN", "English");
    UUID userId = UUID.randomUUID();
    insertUser(userId, "secured-writer", "secret123");
    grantPermission(userId, "Write");
    UUID keeperSecurityId = insertSecurityTag("Keeper");
    grantDataSecurity(userId, keeperSecurityId);

    UUID firstNameInfoId = insertIndexInfo("First name", true, 0);
    UUID domainCategoryId = insertCategory("Domain");
    UUID domainIndexId = insertIndexTag("Utrecht", domainCategoryId);

    String accessToken = loginAndGetAccessToken("secured-writer", "secret123");

    given()
        .auth()
        .oauth2(accessToken)
        .contentType(ContentType.JSON)
        .body(
            """
            {
              "indexDataSecurityId": "%s",
              "privacyInd": true,
              "infos": [
                {
                  "indexId": "%s",
                  "value": "Andreas",
                  "indexDataSecurityId": "%s",
                  "privacyInd": true
                }
              ],
              "tags": [
                {
                  "indexId": "%s",
                  "indexDataSecurityId": "%s",
                  "privacyInd": true
                }
              ]
            }
            """
                .formatted(
                    keeperSecurityId,
                    firstNameInfoId,
                    keeperSecurityId,
                    domainIndexId,
                    keeperSecurityId))
        .when()
        .post("/api/person")
        .then()
        .statusCode(201)
        .body("indexDataSecurityId", equalTo(keeperSecurityId.toString()))
        .body("privacyInd", equalTo(true))
        .body("infos[0].indexDataSecurityId", equalTo(keeperSecurityId.toString()))
        .body("infos[0].privacyInd", equalTo(true))
        .body("tags[0].indexDataSecurityId", equalTo(keeperSecurityId.toString()))
        .body("tags[0].privacyInd", equalTo(true));
  }

  private void insertUser(UUID userId, String username, String password) {
    dsl.insertInto(table(name("users")))
        .columns(
            field(name("id")),
            field(name("username")),
            field(name("display_name")),
            field(name("password_hash")),
            field(name("language_id")),
            field(name("active")))
        .values(userId, username, username, passwordService.hash(password), "EN", true)
        .execute();
  }

  private void insertLanguage(String id, String nameValue) {
    dsl.insertInto(table(name("index_language")))
        .columns(field(name("id")), field(name("name")))
        .values(id, nameValue)
        .execute();
  }

  private UUID insertIndexInfo(String nameValue, boolean baseInfo) {
    return insertIndexInfo(nameValue, baseInfo, 0);
  }

  private UUID insertIndexInfo(String nameValue, boolean baseInfo, int viewOrder) {
    UUID id = UUID.randomUUID();
    dsl.insertInto(table(name("index_info")))
        .columns(
            field(name("id")),
            field(name("name")),
            field(name("index_data_security_id")),
            field(name("view_order")),
            field(name("base_info")))
        .values(id, nameValue, null, viewOrder, baseInfo)
        .execute();
    return id;
  }

  private UUID insertCategory(String nameValue) {
    UUID id = UUID.randomUUID();
    dsl.insertInto(table(name("index_category")))
        .columns(
            field(name("id")),
            field(name("name")),
            field(name("index_data_security_id")),
            field(name("view_order")))
        .values(id, nameValue, null, 0)
        .execute();
    return id;
  }

  private UUID insertIndexTag(String nameValue, UUID categoryId) {
    return insertIndexTag(nameValue, categoryId, null, null);
  }

  private UUID insertIndexTag(
      String nameValue, UUID categoryId, UUID relatedIndexTagId, UUID relatedCategoryId) {
    UUID id = UUID.randomUUID();
    dsl.insertInto(table(name("index_tag")))
        .columns(
            field(name("id")),
            field(name("name")),
            field(name("related_index_tag_id")),
            field(name("related_category_id")),
            field(name("category_id")),
            field(name("rank_points")),
            field(name("view_order")))
        .values(id, nameValue, relatedIndexTagId, relatedCategoryId, categoryId, 0, 0)
        .execute();
    return id;
  }

  private void grantPermission(UUID userId, String permissionName) {
    UUID permissionId =
        dsl.select(field(name("id"), UUID.class))
            .from(table(name("index_user_permission")))
            .where(field(name("name")).eq(permissionName))
            .fetchOne(field(name("id"), UUID.class));

    if (permissionId == null) {
      permissionId = UUID.randomUUID();
      dsl.insertInto(table(name("index_user_permission")))
          .columns(field(name("id")), field(name("name")))
          .values(permissionId, permissionName)
          .execute();
    }

    dsl.insertInto(table(name("user_permission")))
        .columns(field(name("id")), field(name("user_id")), field(name("index_user_permission_id")))
        .values(UUID.randomUUID(), userId, permissionId)
        .execute();
  }

  private UUID insertSecurityTag(String securityName) {
    UUID existingId =
        dsl.select(field(name("id"), UUID.class))
            .from(table(name("index_data_security")))
            .where(field(name("name")).eq(securityName))
            .fetchOne(field(name("id"), UUID.class));
    if (existingId != null) {
      return existingId;
    }

    UUID id = UUID.randomUUID();
    dsl.insertInto(table(name("index_data_security")))
        .columns(field(name("id")), field(name("name")))
        .values(id, securityName)
        .execute();
    return id;
  }

  private UUID insertIndexBoon(String nameValue, short size) {
    UUID id = UUID.randomUUID();
    dsl.insertInto(table(name("index_boon")))
        .columns(field(name("id")), field(name("name")), field(name("size")))
        .values(id, nameValue, size)
        .execute();
    return id;
  }

  private UUID insertDomainTag() {
    UUID categoryId = insertCategory("Event Domain");
    return insertIndexTag("event_domain_tag", categoryId);
  }

  private void grantDataSecurity(UUID userId, UUID securityId) {
    dsl.insertInto(table(name("user_data_security")))
        .columns(field(name("id")), field(name("user_id")), field(name("index_data_security_id")))
        .values(UUID.randomUUID(), userId, securityId)
        .execute();
  }

  private String loginAndGetAccessToken(String username, String password) {
    return given()
        .contentType(ContentType.JSON)
        .body(
            """
            {
              "username": "%s",
              "password": "%s"
            }
            """
                .formatted(username, password))
        .when()
        .post("/api/auth/login")
        .then()
        .statusCode(200)
        .extract()
        .path("accessToken");
  }
}
