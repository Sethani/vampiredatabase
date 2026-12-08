package nl.sol.vampiredatabase.api;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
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
import nl.sol.vampiredatabase.note.model.NoteWriteRequest;
import nl.sol.vampiredatabase.note.service.NoteService;
import nl.sol.vampiredatabase.person.model.PersonWriteRequest;
import nl.sol.vampiredatabase.person.service.PersonService;
import nl.sol.vampiredatabase.testing.PostgresTestResource;
import org.jooq.DSLContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

@QuarkusTest
@QuarkusTestResource(PostgresTestResource.class)
class ReferencesResourceTest {

  private final DSLContext dsl;
  private final PasswordService passwordService;
  private final NoteService noteService;
  private final PersonService personService;
  private final InfoService infoService;

  ReferencesResourceTest(
      DSLContext dsl,
      PasswordService passwordService,
      NoteService noteService,
      PersonService personService,
      InfoService infoService) {
    this.dsl = dsl;
    this.passwordService = passwordService;
    this.noteService = noteService;
    this.personService = personService;
    this.infoService = infoService;
  }

  @BeforeEach
  void setUp() {
    dsl.deleteFrom(table(name("note"))).execute();
    dsl.deleteFrom(table(name("metadata"))).where(field(name("item_type")).eq("note")).execute();
    dsl.deleteFrom(table(name("info"))).execute();
    dsl.deleteFrom(table(name("translations_tags"))).execute();
    dsl.deleteFrom(table(name("index_tag"))).where(field(name("name")).like("ref_tag_%")).execute();
    dsl.deleteFrom(table(name("translations_category"))).execute();
    dsl.deleteFrom(table(name("index_category")))
        .where(field(name("name")).like("ref_cat_%"))
        .execute();
    dsl.deleteFrom(table(name("translations_info"))).execute();
    dsl.deleteFrom(table(name("user_data_security"))).execute();
    dsl.deleteFrom(table(name("users"))).execute();
    dsl.deleteFrom(table(name("index_language"))).where(field(name("id")).eq("EN")).execute();
    dsl.deleteFrom(table(name("index_info")))
        .where(field(name("name")).like("ref_test_%"))
        .execute();

    dsl.insertInto(table(name("index_language")))
        .columns(field(name("id")), field(name("name")))
        .values("EN", "English")
        .execute();
  }

  @Test
  void infoTypesAreFilteredByIndexSecurity() {
    UUID privateTagId = ensureSecurityTag("Private");
    UUID userId = UUID.randomUUID();

    dsl.insertInto(table(name("users")))
        .columns(
            field(name("id")),
            field(name("username")),
            field(name("display_name")),
            field(name("language_id")),
            field(name("password_hash")),
            field(name("active")))
        .values(userId, "ref-user", "Ref User", "EN", passwordService.hash("secret123"), true)
        .execute();

    dsl.insertInto(table(name("user_data_security")))
        .columns(field(name("id")), field(name("user_id")), field(name("index_data_security_id")))
        .values(UUID.randomUUID(), userId, privateTagId)
        .execute();

    dsl.insertInto(table(name("index_info")))
        .columns(field(name("id")), field(name("name")), field(name("index_data_security_id")))
        .values(UUID.randomUUID(), "ref_test_private", privateTagId)
        .execute();

    dsl.insertInto(table(name("index_info")))
        .columns(field(name("id")), field(name("name")), field(name("index_data_security_id")))
        .values(UUID.randomUUID(), "ref_test_open", null)
        .execute();

    String accessToken = loginAndGetAccessToken("ref-user", "secret123");

    given()
        .auth()
        .oauth2(accessToken)
        .accept(ContentType.JSON)
        .when()
        .get("/api/references/info-types")
        .then()
        .statusCode(200)
        .body("$", not(empty()))
        .body("findAll { it.displayName == 'ref_test_private' }.size()", equalTo(1))
        .body("findAll { it.displayName == 'ref_test_open' }.size()", equalTo(1));
  }

  @Test
  void unauthorizedUserCannotSeeRestrictedInfoTypes() {
    UUID privateTagId = ensureSecurityTag("Private");
    UUID userId = UUID.randomUUID();

    dsl.insertInto(table(name("users")))
        .columns(
            field(name("id")),
            field(name("username")),
            field(name("display_name")),
            field(name("language_id")),
            field(name("password_hash")),
            field(name("active")))
        .values(userId, "plain-user", "Plain User", "EN", passwordService.hash("secret123"), true)
        .execute();

    dsl.insertInto(table(name("index_info")))
        .columns(field(name("id")), field(name("name")), field(name("index_data_security_id")))
        .values(UUID.randomUUID(), "ref_test_private_only", privateTagId)
        .execute();

    dsl.insertInto(table(name("index_info")))
        .columns(field(name("id")), field(name("name")), field(name("index_data_security_id")))
        .values(UUID.randomUUID(), "ref_test_open_only", null)
        .execute();

    String accessToken = loginAndGetAccessToken("plain-user", "secret123");

    given()
        .auth()
        .oauth2(accessToken)
        .accept(ContentType.JSON)
        .when()
        .get("/api/references/info-types")
        .then()
        .statusCode(200)
        .body("findAll { it.displayName == 'ref_test_private_only' }.size()", equalTo(0))
        .body("findAll { it.displayName == 'ref_test_open_only' }.size()", equalTo(1));
  }

  @Test
  void tagEndpointReturnsTranslatedDisplayNameAndCurrentNotes() {
    UUID userId = UUID.randomUUID();
    UUID categoryId = UUID.randomUUID();
    UUID tagId = UUID.randomUUID();

    dsl.insertInto(table(name("users")))
        .columns(
            field(name("id")),
            field(name("username")),
            field(name("display_name")),
            field(name("language_id")),
            field(name("password_hash")),
            field(name("active")))
        .values(userId, "tag-user", "Tag User", "EN", passwordService.hash("secret123"), true)
        .execute();

    dsl.insertInto(table(name("index_category")))
        .columns(field(name("id")), field(name("name")))
        .values(categoryId, "ref_cat_domain")
        .execute();

    dsl.insertInto(table(name("translations_category")))
        .columns(
            field(name("text_id")),
            field(name("index_id")),
            field(name("language_id")),
            field(name("input")))
        .values(UUID.randomUUID(), categoryId, "EN", "Domain")
        .execute();

    dsl.insertInto(table(name("index_tag")))
        .columns(field(name("id")), field(name("name")), field(name("category_id")))
        .values(tagId, "ref_tag_utrecht", categoryId)
        .execute();

    dsl.insertInto(table(name("translations_tags")))
        .columns(
            field(name("text_id")),
            field(name("index_id")),
            field(name("language_id")),
            field(name("input")))
        .values(UUID.randomUUID(), tagId, "EN", "Domain Utrecht")
        .execute();

    noteService.create(
        new AuthenticatedUser(
            userId, "tag-user", "Tag User", "EN", null, "business", true, Set.of()),
        new NoteWriteRequest("index_tag", tagId, "The city domain.", null, false));

    String accessToken = loginAndGetAccessToken("tag-user", "secret123");

    given()
        .auth()
        .oauth2(accessToken)
        .accept(ContentType.JSON)
        .when()
        .get("/api/references/tags/{id}", tagId)
        .then()
        .statusCode(200)
        .body("displayName", equalTo("Domain Utrecht"))
        .body("notes", hasSize(1))
        .body("notes[0].value", equalTo("The city domain."))
        .body("notes[0].privacyInd", equalTo(false));
  }

  @Test
  void tagEndpointIncludesPrivacyIndicatorOnPrivateNotes() {
    UUID privateSecurityId = ensureSecurityTag("Private");
    UUID userId = UUID.randomUUID();
    UUID categoryId = UUID.randomUUID();
    UUID tagId = UUID.randomUUID();

    dsl.insertInto(table(name("users")))
        .columns(
            field(name("id")),
            field(name("username")),
            field(name("display_name")),
            field(name("language_id")),
            field(name("password_hash")),
            field(name("active")))
        .values(
            userId,
            "tag-private-user",
            "Tag Private User",
            "EN",
            passwordService.hash("secret123"),
            true)
        .execute();

    dsl.insertInto(table(name("user_data_security")))
        .columns(field(name("id")), field(name("user_id")), field(name("index_data_security_id")))
        .values(UUID.randomUUID(), userId, privateSecurityId)
        .execute();

    dsl.insertInto(table(name("index_category")))
        .columns(field(name("id")), field(name("name")))
        .values(categoryId, "ref_cat_private_domain")
        .execute();

    dsl.insertInto(table(name("translations_category")))
        .columns(
            field(name("text_id")),
            field(name("index_id")),
            field(name("language_id")),
            field(name("input")))
        .values(UUID.randomUUID(), categoryId, "EN", "Private Domain")
        .execute();

    dsl.insertInto(table(name("index_tag")))
        .columns(field(name("id")), field(name("name")), field(name("category_id")))
        .values(tagId, "ref_tag_private_utrecht", categoryId)
        .execute();

    dsl.insertInto(table(name("translations_tags")))
        .columns(
            field(name("text_id")),
            field(name("index_id")),
            field(name("language_id")),
            field(name("input")))
        .values(UUID.randomUUID(), tagId, "EN", "Private Utrecht")
        .execute();

    noteService.create(
        new AuthenticatedUser(
            userId, "tag-private-user", "Tag Private User", "EN", null, "business", true, Set.of()),
        new NoteWriteRequest(
            "index_tag", tagId, "Private city domain note.", privateSecurityId, true));

    String accessToken = loginAndGetAccessToken("tag-private-user", "secret123");

    given()
        .auth()
        .oauth2(accessToken)
        .accept(ContentType.JSON)
        .when()
        .get("/api/references/tags/{id}", tagId)
        .then()
        .statusCode(200)
        .body("notes", hasSize(1))
        .body("notes[0].value", equalTo("Private city domain note."))
        .body("notes[0].privacyInd", equalTo(true));
  }

  @Test
  void inactiveUserCannotAccessReferenceEndpoints() {
    UUID userId = UUID.randomUUID();

    dsl.insertInto(table(name("users")))
        .columns(
            field(name("id")),
            field(name("username")),
            field(name("display_name")),
            field(name("language_id")),
            field(name("password_hash")),
            field(name("active")))
        .values(
            userId,
            "inactive-user",
            "Inactive User",
            "EN",
            passwordService.hash("secret123"),
            false)
        .execute();

    String accessToken = loginAndGetAccessToken("inactive-user", "secret123");

    given()
        .auth()
        .oauth2(accessToken)
        .accept(ContentType.JSON)
        .when()
        .get("/api/references/info-types")
        .then()
        .statusCode(403);
  }

  @Test
  void peopleReferenceSearchReturnsVisibleDisplayNames() {
    UUID userId = UUID.randomUUID();
    UUID firstNameInfoId = UUID.randomUUID();
    UUID lastNameInfoId = UUID.randomUUID();

    dsl.insertInto(table(name("users")))
        .columns(
            field(name("id")),
            field(name("username")),
            field(name("display_name")),
            field(name("language_id")),
            field(name("password_hash")),
            field(name("active")))
        .values(
            userId,
            "person-ref-user",
            "Person Ref User",
            "EN",
            passwordService.hash("secret123"),
            true)
        .execute();

    dsl.insertInto(table(name("index_info")))
        .columns(
            field(name("id")),
            field(name("name")),
            field(name("view_order")),
            field(name("base_info")))
        .values(firstNameInfoId, "ref_test_first_name", 0, true)
        .values(lastNameInfoId, "ref_test_last_name", 1, true)
        .execute();

    AuthenticatedUser actor =
        new AuthenticatedUser(
            userId,
            "person-ref-user",
            "Person Ref User",
            "EN",
            null,
            "business",
            true,
            Set.of("Write"));
    var andreas = personService.create(actor, new PersonWriteRequest(null, false));
    var helena = personService.create(actor, new PersonWriteRequest(null, false));
    infoService.create(
        actor, new InfoWriteRequest(firstNameInfoId, "Andreas", andreas.entityId(), null, false));
    infoService.create(
        actor, new InfoWriteRequest(lastNameInfoId, "Backlund", andreas.entityId(), null, false));
    infoService.create(
        actor, new InfoWriteRequest(firstNameInfoId, "Helena", helena.entityId(), null, false));
    infoService.create(
        actor, new InfoWriteRequest(lastNameInfoId, "Vale", helena.entityId(), null, false));

    String accessToken = loginAndGetAccessToken("person-ref-user", "secret123");

    given()
        .auth()
        .oauth2(accessToken)
        .accept(ContentType.JSON)
        .queryParam("query", "Andreas Backlund")
        .when()
        .get("/api/references/people")
        .then()
        .statusCode(200)
        .body("$", hasSize(1))
        .body("[0].id", equalTo(andreas.entityId().toString()))
        .body("[0].displayName", equalTo("Andreas Backlund"));
  }

  @Test
  void tagDefinitionsExposeRelationMetadata() {
    UUID userId = UUID.randomUUID();
    UUID categoryId = UUID.randomUUID();
    UUID relatedCategoryId = UUID.randomUUID();
    UUID tagId = UUID.randomUUID();

    dsl.insertInto(table(name("users")))
        .columns(
            field(name("id")),
            field(name("username")),
            field(name("display_name")),
            field(name("language_id")),
            field(name("password_hash")),
            field(name("active")))
        .values(
            userId, "tag-def-user", "Tag Def User", "EN", passwordService.hash("secret123"), true)
        .execute();

    dsl.insertInto(table(name("index_category")))
        .columns(field(name("id")), field(name("name")))
        .values(categoryId, "ref_cat_role")
        .values(relatedCategoryId, "ref_cat_domain")
        .execute();

    dsl.insertInto(table(name("translations_category")))
        .columns(
            field(name("text_id")),
            field(name("index_id")),
            field(name("language_id")),
            field(name("input")))
        .values(UUID.randomUUID(), categoryId, "EN", "Role")
        .values(UUID.randomUUID(), relatedCategoryId, "EN", "Domain")
        .execute();

    dsl.insertInto(table(name("index_tag")))
        .columns(
            field(name("id")),
            field(name("name")),
            field(name("related_category_id")),
            field(name("category_id")))
        .values(tagId, "ref_tag_sheriff", relatedCategoryId, categoryId)
        .execute();

    dsl.insertInto(table(name("translations_tags")))
        .columns(
            field(name("text_id")),
            field(name("index_id")),
            field(name("language_id")),
            field(name("input")))
        .values(UUID.randomUUID(), tagId, "EN", "Sheriff")
        .execute();

    String accessToken = loginAndGetAccessToken("tag-def-user", "secret123");

    given()
        .auth()
        .oauth2(accessToken)
        .accept(ContentType.JSON)
        .when()
        .get("/api/references/tag-definitions")
        .then()
        .statusCode(200)
        .body("find { it.id == '%s' }.displayName".formatted(tagId), equalTo("Sheriff"))
        .body(
            "find { it.id == '%s' }.relatedCategoryId".formatted(tagId),
            equalTo(relatedCategoryId.toString()));
  }

  @Test
  void dataSecurityReferencesOnlyExposeGrantedTagsForRegularUsers() {
    UUID keeperSecurityId = ensureSecurityTag("Keeper");
    UUID privateSecurityId = ensureSecurityTag("Private");
    UUID userId = UUID.randomUUID();

    dsl.insertInto(table(name("users")))
        .columns(
            field(name("id")),
            field(name("username")),
            field(name("display_name")),
            field(name("language_id")),
            field(name("password_hash")),
            field(name("active")))
        .values(
            userId,
            "security-ref-user",
            "Security Ref User",
            "EN",
            passwordService.hash("secret123"),
            true)
        .execute();

    dsl.insertInto(table(name("user_data_security")))
        .columns(field(name("id")), field(name("user_id")), field(name("index_data_security_id")))
        .values(UUID.randomUUID(), userId, keeperSecurityId)
        .execute();

    String accessToken = loginAndGetAccessToken("security-ref-user", "secret123");

    given()
        .auth()
        .oauth2(accessToken)
        .accept(ContentType.JSON)
        .when()
        .get("/api/references/data-security")
        .then()
        .statusCode(200)
        .body("displayName", hasItem("Keeper"))
        .body("findAll { it.id == '%s' }.size()".formatted(privateSecurityId), equalTo(0));
  }

  @Test
  void eventTemplatesAreExposedAsReferences() {
    UUID userId = UUID.randomUUID();
    UUID eventTemplateId = UUID.randomUUID();

    dsl.insertInto(table(name("users")))
        .columns(
            field(name("id")),
            field(name("username")),
            field(name("display_name")),
            field(name("language_id")),
            field(name("password_hash")),
            field(name("active")))
        .values(
            userId,
            "event-ref-user",
            "Event Ref User",
            "EN",
            passwordService.hash("secret123"),
            true)
        .execute();

    dsl.insertInto(table(name("index_event")))
        .columns(field(name("id")), field(name("name")), field(name("xp")))
        .values(eventTemplateId, "Ref Court", 1)
        .execute();

    String accessToken = loginAndGetAccessToken("event-ref-user", "secret123");

    given()
        .auth()
        .oauth2(accessToken)
        .accept(ContentType.JSON)
        .when()
        .get("/api/references/event-templates")
        .then()
        .statusCode(200)
        .body(
            "find { it.id == '%s' }.displayName".formatted(eventTemplateId), equalTo("Ref Court"));
  }

  private UUID ensureSecurityTag(String name) {
    UUID existing =
        dsl.select(field(name("id"), UUID.class))
            .from(table(name("index_data_security")))
            .where(field(name("name")).eq(name))
            .fetchOne(field(name("id"), UUID.class));
    if (existing != null) {
      return existing;
    }

    UUID createdId = UUID.randomUUID();
    dsl.insertInto(table(name("index_data_security")))
        .columns(field(name("id")), field(name("name")))
        .values(createdId, name)
        .execute();
    return dsl.select(field(name("id"), UUID.class))
        .from(table(name("index_data_security")))
        .where(field(name("name")).eq(name))
        .fetchSingle(field(name("id"), UUID.class));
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
