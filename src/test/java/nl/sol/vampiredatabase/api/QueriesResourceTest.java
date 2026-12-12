package nl.sol.vampiredatabase.api;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItems;
import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.name;
import static org.jooq.impl.DSL.table;

import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import java.util.Set;
import java.util.UUID;
import nl.sol.vampiredatabase.auth.model.AuthenticatedUser;
import nl.sol.vampiredatabase.auth.service.PasswordService;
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
class QueriesResourceTest {

  private UUID pointsIndexId;
  private UUID pointsSecurityId;

  private final DSLContext dsl;
  private final PasswordService passwordService;
  private final PersonService personService;
  private final InfoService infoService;
  private final TagService tagService;

  QueriesResourceTest(
      DSLContext dsl,
      PasswordService passwordService,
      PersonService personService,
      InfoService infoService,
      TagService tagService) {
    this.dsl = dsl;
    this.passwordService = passwordService;
    this.personService = personService;
    this.infoService = infoService;
    this.tagService = tagService;
  }

  @BeforeEach
  void setUp() {
    dsl.deleteFrom(table(name("user_person_search_layout_info"))).execute();
    dsl.deleteFrom(table(name("user_person_search_layout_tag_category"))).execute();
    dsl.deleteFrom(table(name("user_person_search_layout"))).execute();
    dsl.deleteFrom(table(name("translations_site_elements"))).execute();
    dsl.deleteFrom(table(name("site_elements"))).execute();
    dsl.deleteFrom(table(name("metadata"))).execute();
    dsl.deleteFrom(table(name("change_set"))).execute();
    dsl.deleteFrom(table(name("rollback_group_target"))).execute();
    dsl.deleteFrom(table(name("rollback_group"))).execute();
    dsl.deleteFrom(table(name("history_group"))).execute();
    dsl.deleteFrom(table(name("event_participant"))).execute();
    dsl.deleteFrom(table(name("info"))).execute();
    dsl.deleteFrom(table(name("tag"))).execute();
    dsl.deleteFrom(table(name("event"))).execute();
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
    dsl.deleteFrom(table(name("index_data_security"))).execute();
    dsl.deleteFrom(table(name("index_language"))).execute();

    // Search resolves the mandatory computed index added by V34, even without a points projection.
    pointsSecurityId = insertSecurityTag("Points security");
    pointsIndexId = UUID.randomUUID();
    dsl.insertInto(table(name("index_info")))
        .columns(
            field(name("id")),
            field(name("name")),
            field(name("index_data_security_id")),
            field(name("computed_kind")))
        .values(pointsIndexId, "Points", pointsSecurityId, "points")
        .execute();
  }

  @Test
  void computedPointsProjectionRequiresSecurityGrant() {
    insertLanguage("EN", "English");
    UUID userId = UUID.randomUUID();
    insertUser(userId, "points-reader", "secret123");
    AuthenticatedUser actor =
        new AuthenticatedUser(userId, "points-reader", "Points Reader", "EN", Set.of());
    PersonVersion person = personService.create(actor, new PersonWriteRequest(null, false));
    String token = loginAndGetAccessToken("points-reader", "secret123");
    String request =
        """
        {"projection":{"infoIndexIds":["%s"]}}
        """
            .formatted(pointsIndexId);

    given()
        .auth()
        .oauth2(token)
        .contentType(ContentType.JSON)
        .body(request)
        .when()
        .post("/api/queries/person/search")
        .then()
        .statusCode(200)
        .body("content.id[0]", equalTo(person.entityId().toString()))
        .body("content.infos[0].size()", equalTo(0));

    grantSecurityTag(userId, pointsSecurityId);

    given()
        .auth()
        .oauth2(token)
        .contentType(ContentType.JSON)
        .body(request)
        .when()
        .post("/api/queries/person/search")
        .then()
        .statusCode(200)
        .body("content.infos[0].size()", equalTo(1))
        .body("content.infos[0].indexId[0]", equalTo(pointsIndexId.toString()))
        .body("content.infos[0].value[0]", equalTo("0"));
  }

  @Test
  void anyDataSearchSplitsOnWhitespaceAndRequiresAllTokens() {
    insertLanguage("EN", "English");
    UUID userId = UUID.randomUUID();
    insertUser(userId, "search-user", "secret123");
    AuthenticatedUser actor =
        new AuthenticatedUser(userId, "search-user", "Search User", "EN", Set.of());

    UUID firstNameInfoId = insertIndexInfo("First name");
    UUID lastNameInfoId = insertIndexInfo("Last name");

    PersonVersion andreas = personService.create(actor, new PersonWriteRequest(null, false));
    PersonVersion other = personService.create(actor, new PersonWriteRequest(null, false));

    infoService.create(
        actor, new InfoWriteRequest(firstNameInfoId, "Andreas", andreas.entityId(), null, false));
    infoService.create(
        actor, new InfoWriteRequest(lastNameInfoId, "Backlund", andreas.entityId(), null, false));

    infoService.create(
        actor, new InfoWriteRequest(firstNameInfoId, "Andreas", other.entityId(), null, false));
    infoService.create(
        actor, new InfoWriteRequest(lastNameInfoId, "Vale", other.entityId(), null, false));

    String accessToken = loginAndGetAccessToken("search-user", "secret123");

    given()
        .auth()
        .oauth2(accessToken)
        .contentType(ContentType.JSON)
        .body(
            """
            {
              "filters": {
                "anyData": "Andreas Backlund"
              },
              "projection": {
                "infoIndexIds": ["%s", "%s"]
              }
            }
            """
                .formatted(firstNameInfoId, lastNameInfoId))
        .when()
        .post("/api/queries/person/search")
        .then()
        .statusCode(200)
        .body("content.id.size()", equalTo(1))
        .body("content.id[0]", equalTo(andreas.entityId().toString()));
  }

  @Test
  void anyDataSearchIncludesInfoFromPeopleConnectedThroughTags() {
    insertLanguage("EN", "English");
    UUID userId = UUID.randomUUID();
    insertUser(userId, "search-user", "secret123");
    AuthenticatedUser actor =
        new AuthenticatedUser(userId, "search-user", "Search User", "EN", Set.of());

    UUID nameInfoId = insertIndexInfo("Name");
    UUID domainCategoryId = insertCategory("Domain");
    UUID roleCategoryId = insertCategory("Role");
    UUID domainIndexId = insertIndexTag("Domain Utrecht", domainCategoryId);
    UUID citizenIndexId = insertIndexTag("Citizen to domain", roleCategoryId);

    PersonVersion domainPerson = personService.create(actor, new PersonWriteRequest(null, false));
    PersonVersion citizenPerson = personService.create(actor, new PersonWriteRequest(null, false));

    infoService.create(
        actor,
        new InfoWriteRequest(nameInfoId, "Domain Utrecht", domainPerson.entityId(), null, false));
    TagVersion domainTag =
        tagService.create(
            actor,
            new TagWriteRequest(
                domainIndexId, domainPerson.entityId(), null, null, null, null, false));
    tagService.create(
        actor,
        new TagWriteRequest(
            citizenIndexId,
            citizenPerson.entityId(),
            domainTag.entityId(),
            null,
            null,
            null,
            false));

    String accessToken = loginAndGetAccessToken("search-user", "secret123");

    given()
        .auth()
        .oauth2(accessToken)
        .contentType(ContentType.JSON)
        .body(
            """
            {
              "filters": {
                "anyData": "utrecht"
              },
              "projection": {
                "infoIndexIds": ["%s"],
                "tagCategoryIds": ["%s"]
              }
            }
            """
                .formatted(nameInfoId, domainCategoryId))
        .when()
        .post("/api/queries/person/search")
        .then()
        .statusCode(200)
        .body(
            "content.id",
            hasItems(domainPerson.entityId().toString(), citizenPerson.entityId().toString()))
        .body(
            "content.find { it.id == '%s' }.tags[0].indexId".formatted(citizenPerson.entityId()),
            equalTo(citizenIndexId.toString()))
        .body(
            "content.find { it.id == '%s' }.tags[0].categoryIds"
                .formatted(citizenPerson.entityId()),
            hasItems(domainCategoryId.toString(), roleCategoryId.toString()));
  }

  @Test
  void categorySearchMatchesDirectTagsAndReferencedTargetTags() {
    insertLanguage("EN", "English");
    UUID userId = UUID.randomUUID();
    insertUser(userId, "search-user", "secret123");
    AuthenticatedUser actor =
        new AuthenticatedUser(userId, "search-user", "Search User", "EN", Set.of());

    UUID domainCategoryId = insertCategory("Domain");
    UUID roleCategoryId = insertCategory("Role");
    UUID domainIndexId = insertIndexTag("Domain Utrecht", domainCategoryId);
    UUID citizenIndexId = insertIndexTag("Citizen to domain", roleCategoryId);

    PersonVersion domainPerson = personService.create(actor, new PersonWriteRequest(null, false));
    PersonVersion citizenPerson = personService.create(actor, new PersonWriteRequest(null, false));

    TagVersion domainTag =
        tagService.create(
            actor,
            new TagWriteRequest(
                domainIndexId, domainPerson.entityId(), null, null, null, null, false));
    tagService.create(
        actor,
        new TagWriteRequest(
            citizenIndexId,
            citizenPerson.entityId(),
            domainTag.entityId(),
            null,
            null,
            null,
            false));

    String accessToken = loginAndGetAccessToken("search-user", "secret123");

    given()
        .auth()
        .oauth2(accessToken)
        .contentType(ContentType.JSON)
        .body(
            """
            {
              "filters": {
                "tags": [
                  {
                    "categoryId": "%s"
                  }
                ]
              },
              "projection": {
                "tagCategoryIds": ["%s"]
              }
            }
            """
                .formatted(domainCategoryId, domainCategoryId))
        .when()
        .post("/api/queries/person/search")
        .then()
        .statusCode(200)
        .body(
            "content.id",
            hasItems(domainPerson.entityId().toString(), citizenPerson.entityId().toString()));
  }

  @Test
  void negatedInfoFilterExcludesMatchingPeople() {
    insertLanguage("EN", "English");
    UUID userId = UUID.randomUUID();
    insertUser(userId, "search-user", "secret123");
    AuthenticatedUser actor =
        new AuthenticatedUser(userId, "search-user", "Search User", "EN", Set.of());

    UUID firstNameInfoId = insertIndexInfo("First name");

    PersonVersion andreas = personService.create(actor, new PersonWriteRequest(null, false));
    PersonVersion alice = personService.create(actor, new PersonWriteRequest(null, false));

    infoService.create(
        actor, new InfoWriteRequest(firstNameInfoId, "Andreas", andreas.entityId(), null, false));
    infoService.create(
        actor, new InfoWriteRequest(firstNameInfoId, "Alice", alice.entityId(), null, false));

    String accessToken = loginAndGetAccessToken("search-user", "secret123");

    given()
        .auth()
        .oauth2(accessToken)
        .contentType(ContentType.JSON)
        .body(
            """
            {
              "filters": {
                "infos": [
                  {
                    "indexId": "%s",
                    "value": "andreas",
                    "negated": true
                  }
                ]
              },
              "projection": {
                "infoIndexIds": ["%s"]
              }
            }
            """
                .formatted(firstNameInfoId, firstNameInfoId))
        .when()
        .post("/api/queries/person/search")
        .then()
        .statusCode(200)
        .body("content.id", hasItems(alice.entityId().toString()))
        .body("content.id", org.hamcrest.Matchers.not(hasItems(andreas.entityId().toString())));
  }

  @Test
  void categoryAbsenceCombinesWithDomainFilterWithoutRevealingHiddenTags() {
    insertLanguage("EN", "English");
    UUID userId = UUID.randomUUID();
    insertUser(userId, "absence-search", "secret123");
    var actor = new AuthenticatedUser(userId, "absence-search", "Search", "EN", Set.of());
    UUID domainCategory = insertCategory("domain");
    UUID domain = insertIndexTag("utrecht", domainCategory);
    UUID activeCategory = insertCategory("Active");
    UUID died = insertIndexTag("died", activeCategory);
    UUID missing = personService.create(actor, new PersonWriteRequest(null, false)).entityId();
    UUID assigned = personService.create(actor, new PersonWriteRequest(null, false)).entityId();
    UUID hidden = personService.create(actor, new PersonWriteRequest(null, false)).entityId();
    personService.create(actor, new PersonWriteRequest(null, false)); // Outside the domain.
    for (UUID person : new UUID[] {missing, assigned, hidden}) {
      tagService.create(actor, new TagWriteRequest(domain, person, null, null, null, null, false));
    }
    tagService.create(actor, new TagWriteRequest(died, assigned, null, null, null, null, false));
    UUID security = insertSecurityTag("Hidden lifecycle");
    grantSecurityTag(userId, security);
    tagService.create(actor, new TagWriteRequest(died, hidden, null, null, null, security, false));
    dsl.deleteFrom(table(name("user_data_security")))
        .where(field(name("user_id"), UUID.class).eq(userId))
        .execute();
    String token = loginAndGetAccessToken("absence-search", "secret123");
    for (boolean negated : new boolean[] {true, false}) {
      given()
          .auth()
          .oauth2(token)
          .contentType(ContentType.JSON)
          .body(
              """
              {"filters":{"tags":[
                {"categoryId":"%s","indexId":"%s"},
                {"categoryId":"%s","indexId":null,"negated":%s}
              ]}}
              """
                  .formatted(domainCategory, domain, activeCategory, negated))
          .post("/api/queries/person/search")
          .then()
          .statusCode(200)
          .body(
              "content.id",
              negated
                  ? org.hamcrest.Matchers.containsInAnyOrder(missing.toString(), hidden.toString())
                  : org.hamcrest.Matchers.containsInAnyOrder(assigned.toString()));
    }
  }

  @Test
  void negatedTagFilterExcludesMatchingPeople() {
    insertLanguage("EN", "English");
    UUID userId = UUID.randomUUID();
    insertUser(userId, "search-user", "secret123");
    AuthenticatedUser actor =
        new AuthenticatedUser(userId, "search-user", "Search User", "EN", Set.of());

    UUID categoryId = insertCategory("Role");
    UUID keeperTagId = insertIndexTag("Keeper", categoryId);
    UUID harpyTagId = insertIndexTag("Harpy", categoryId);

    PersonVersion keeper = personService.create(actor, new PersonWriteRequest(null, false));
    PersonVersion harpy = personService.create(actor, new PersonWriteRequest(null, false));

    tagService.create(
        actor, new TagWriteRequest(keeperTagId, keeper.entityId(), null, null, null, null, false));
    tagService.create(
        actor, new TagWriteRequest(harpyTagId, harpy.entityId(), null, null, null, null, false));

    String accessToken = loginAndGetAccessToken("search-user", "secret123");

    given()
        .auth()
        .oauth2(accessToken)
        .contentType(ContentType.JSON)
        .body(
            """
            {
              "filters": {
                "tags": [
                  {
                    "categoryId": "%s",
                    "indexId": "%s",
                    "negated": true
                  }
                ]
              },
              "projection": {
                "tagCategoryIds": ["%s"]
              }
            }
            """
                .formatted(categoryId, keeperTagId, categoryId))
        .when()
        .post("/api/queries/person/search")
        .then()
        .statusCode(200)
        .body("content.id", hasItems(harpy.entityId().toString()))
        .body("content.id", org.hamcrest.Matchers.not(hasItems(keeper.entityId().toString())));
  }

  @Test
  void visiblePersonStillAppearsWhenItHasHiddenChildFields() {
    insertLanguage("EN", "English");
    UUID privateSecurityId = insertSecurityTag("Private");
    UUID firstNameInfoId = insertIndexInfo("First name");
    UUID emailInfoId = insertIndexInfo("Email address");

    UUID ownerId = UUID.randomUUID();
    insertUser(ownerId, "owner", "secret123");
    dsl.insertInto(table(name("user_data_security")))
        .columns(field(name("id")), field(name("user_id")), field(name("index_data_security_id")))
        .values(UUID.randomUUID(), ownerId, privateSecurityId)
        .execute();
    AuthenticatedUser owner = new AuthenticatedUser(ownerId, "owner", "Owner", "EN", Set.of());

    UUID viewerId = UUID.randomUUID();
    insertUser(viewerId, "viewer", "secret123");

    PersonVersion person = personService.create(owner, new PersonWriteRequest(null, false));
    infoService.create(
        owner, new InfoWriteRequest(firstNameInfoId, "Andreas", person.entityId(), null, false));
    infoService.create(
        owner,
        new InfoWriteRequest(
            emailInfoId, "secret@example.com", person.entityId(), privateSecurityId, false));

    String accessToken = loginAndGetAccessToken("viewer", "secret123");

    given()
        .auth()
        .oauth2(accessToken)
        .contentType(ContentType.JSON)
        .body(
            """
            {
              "projection": {
                "infoIndexIds": ["%s"]
              }
            }
            """
                .formatted(firstNameInfoId))
        .when()
        .post("/api/queries/person/search")
        .then()
        .statusCode(200)
        .body("content.id", hasItems(person.entityId().toString()))
        .body(
            "content.find { it.id == '%s' }.infos[0].value".formatted(person.entityId()),
            equalTo("Andreas"));
  }

  @Test
  void linkedUserCanStillFindOwnSecuredPerson() {
    insertLanguage("EN", "English");
    UUID privateSecurityId = insertSecurityTag("Private");
    UUID firstNameInfoId = insertIndexInfo("First name");

    UUID ownerId = UUID.randomUUID();
    insertUser(ownerId, "owner", "secret123");
    dsl.insertInto(table(name("user_data_security")))
        .columns(field(name("id")), field(name("user_id")), field(name("index_data_security_id")))
        .values(UUID.randomUUID(), ownerId, privateSecurityId)
        .execute();
    AuthenticatedUser owner = new AuthenticatedUser(ownerId, "owner", "Owner", "EN", Set.of());

    PersonVersion person =
        personService.create(owner, new PersonWriteRequest(privateSecurityId, false));
    infoService.create(
        owner,
        new InfoWriteRequest(
            firstNameInfoId, "Andreas", person.entityId(), privateSecurityId, false));

    UUID linkedUserId = UUID.randomUUID();
    insertUser(linkedUserId, "andreas", "secret123", person.entityId());

    String accessToken = loginAndGetAccessToken("andreas", "secret123");

    given()
        .auth()
        .oauth2(accessToken)
        .contentType(ContentType.JSON)
        .body(
            """
            {
              "projection": {
                "infoIndexIds": ["%s"]
              }
            }
            """
                .formatted(firstNameInfoId))
        .when()
        .post("/api/queries/person/search")
        .then()
        .statusCode(200)
        .body("content.id", hasItems(person.entityId().toString()))
        .body(
            "content.find { it.id == '%s' }.infos.size()".formatted(person.entityId()), equalTo(0));
  }

  @Test
  void visiblePersonStillAppearsWhenItHasHiddenTags() {
    insertLanguage("EN", "English");
    UUID privateSecurityId = insertSecurityTag("Private");
    UUID firstNameInfoId = insertIndexInfo("First name");
    UUID categoryId = insertCategory("Role");
    UUID visibleTagId = insertIndexTag("Visible Role", categoryId);
    UUID hiddenTagId = insertIndexTag("Hidden Role", categoryId);

    UUID ownerId = UUID.randomUUID();
    insertUser(ownerId, "owner", "secret123");
    dsl.insertInto(table(name("user_data_security")))
        .columns(field(name("id")), field(name("user_id")), field(name("index_data_security_id")))
        .values(UUID.randomUUID(), ownerId, privateSecurityId)
        .execute();
    AuthenticatedUser owner = new AuthenticatedUser(ownerId, "owner", "Owner", "EN", Set.of());

    UUID viewerId = UUID.randomUUID();
    insertUser(viewerId, "viewer", "secret123");

    PersonVersion person = personService.create(owner, new PersonWriteRequest(null, false));
    infoService.create(
        owner, new InfoWriteRequest(firstNameInfoId, "Andreas", person.entityId(), null, false));
    tagService.create(
        owner, new TagWriteRequest(visibleTagId, person.entityId(), null, null, null, null, false));
    tagService.create(
        owner,
        new TagWriteRequest(
            hiddenTagId, person.entityId(), null, null, null, privateSecurityId, false));

    String accessToken = loginAndGetAccessToken("viewer", "secret123");

    given()
        .auth()
        .oauth2(accessToken)
        .contentType(ContentType.JSON)
        .body(
            """
            {
              "projection": {
                "infoIndexIds": ["%s"],
                "tagCategoryIds": ["%s"]
              }
            }
            """
                .formatted(firstNameInfoId, categoryId))
        .when()
        .post("/api/queries/person/search")
        .then()
        .statusCode(200)
        .body("content.id", hasItems(person.entityId().toString()))
        .body(
            "content.find { it.id == '%s' }.infos[0].value".formatted(person.entityId()),
            equalTo("Andreas"));
  }

  private void insertUser(UUID userId, String username, String password) {
    insertUser(userId, username, password, null);
  }

  private void insertUser(UUID userId, String username, String password, UUID personEntityId) {
    dsl.insertInto(table(name("users")))
        .columns(
            field(name("id")),
            field(name("username")),
            field(name("display_name")),
            field(name("language_id")),
            field(name("password_hash")),
            field(name("person_entity_id")),
            field(name("active")))
        .values(
            userId, username, username, "EN", passwordService.hash(password), personEntityId, true)
        .execute();
  }

  private UUID insertIndexInfo(String name) {
    UUID id = UUID.randomUUID();
    dsl.insertInto(table(name("index_info")))
        .columns(field(name("id")), field(name("name")))
        .values(id, name)
        .execute();
    return id;
  }

  private UUID insertSecurityTag(String name) {
    UUID id = UUID.randomUUID();
    dsl.insertInto(table(name("index_data_security")))
        .columns(field(name("id")), field(name("name")))
        .values(id, name)
        .execute();
    return id;
  }

  private void grantSecurityTag(UUID userId, UUID securityId) {
    dsl.insertInto(table(name("user_data_security")))
        .columns(field(name("id")), field(name("user_id")), field(name("index_data_security_id")))
        .values(UUID.randomUUID(), userId, securityId)
        .execute();
  }

  private UUID insertCategory(String name) {
    UUID id = UUID.randomUUID();
    dsl.insertInto(table(name("index_category")))
        .columns(field(name("id")), field(name("name")))
        .values(id, name)
        .execute();
    return id;
  }

  private UUID insertIndexTag(String name, UUID categoryId) {
    UUID id = UUID.randomUUID();
    dsl.insertInto(table(name("index_tag")))
        .columns(field(name("id")), field(name("name")), field(name("category_id")))
        .values(id, name, categoryId)
        .execute();
    return id;
  }

  private void insertLanguage(String id, String name) {
    dsl.insertInto(table(name("index_language")))
        .columns(field(name("id")), field(name("name")))
        .values(id, name)
        .execute();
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
}
