package nl.sol.vampiredatabase.api;

import static io.restassured.RestAssured.given;
import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.name;
import static org.jooq.impl.DSL.table;
import static org.junit.jupiter.api.Assertions.assertFalse;

import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import java.util.Set;
import java.util.UUID;
import nl.sol.vampiredatabase.auth.model.AuthenticatedUser;
import nl.sol.vampiredatabase.auth.service.PasswordService;
import nl.sol.vampiredatabase.tag.model.TagVersion;
import nl.sol.vampiredatabase.tag.model.TagWriteRequest;
import nl.sol.vampiredatabase.tag.service.TagService;
import nl.sol.vampiredatabase.testing.PostgresTestResource;
import org.jooq.DSLContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

@QuarkusTest
@QuarkusTestResource(PostgresTestResource.class)
class TagResourceTest {

  private final DSLContext dsl;
  private final PasswordService passwordService;
  private final TagService tagService;

  TagResourceTest(DSLContext dsl, PasswordService passwordService, TagService tagService) {
    this.dsl = dsl;
    this.passwordService = passwordService;
    this.tagService = tagService;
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
    dsl.deleteFrom(table(name("index_tag"))).execute();
    dsl.deleteFrom(table(name("index_category"))).execute();
    dsl.deleteFrom(table(name("index_info"))).execute();
    dsl.deleteFrom(table(name("index_data_security"))).execute();
    dsl.deleteFrom(table(name("index_language"))).execute();
  }

  @Test
  void deleteEndpointClosesTagVersion() {
    UUID securityTagId = insertSecurityTag("Private");
    UUID tagIndexId = insertIndexTag("camarilla", insertCategory("sect"));
    insertLanguage("EN", "English");
    UUID userId = UUID.randomUUID();
    insertUser(userId, "tag-delete-user", "secret123", Set.of(securityTagId));
    AuthenticatedUser actor =
        new AuthenticatedUser(userId, "tag-delete-user", "tag-delete-user", "EN", Set.of());
    UUID personVersionId = insertPerson();

    TagVersion created =
        tagService.create(
            actor,
            new TagWriteRequest(
                tagIndexId, personVersionId, null, null, null, securityTagId, false));

    String accessToken = loginAndGetAccessToken("tag-delete-user", "secret123");

    given()
        .auth()
        .oauth2(accessToken)
        .when()
        .delete("/api/tag/{id}", created.entityId())
        .then()
        .statusCode(204);

    assertFalse(isCurrentTagVersion(created.id()));
  }

  private void insertUser(
      UUID userId, String username, String password, Set<UUID> grantedSecurityTags) {
    dsl.insertInto(table(name("users")))
        .columns(
            field(name("id")),
            field(name("username")),
            field(name("display_name")),
            field(name("language_id")),
            field(name("password_hash")),
            field(name("active")))
        .values(userId, username, username, "EN", passwordService.hash(password), true)
        .execute();

    for (UUID grantedSecurityTag : grantedSecurityTags) {
      dsl.insertInto(table(name("user_data_security")))
          .columns(field(name("id")), field(name("user_id")), field(name("index_data_security_id")))
          .values(UUID.randomUUID(), userId, grantedSecurityTag)
          .execute();
    }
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
    return versionId;
  }

  private UUID insertSecurityTag(String name) {
    UUID id = UUID.randomUUID();
    dsl.insertInto(table(name("index_data_security")))
        .columns(field(name("id")), field(name("name")))
        .values(id, name)
        .execute();
    return id;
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

  private boolean isCurrentTagVersion(UUID versionId) {
    return Boolean.TRUE.equals(
        dsl.select(field(name("current_ind"), Boolean.class))
            .from(table(name("tag")))
            .where(field(name("id"), UUID.class).eq(versionId))
            .fetchOne(field(name("current_ind"), Boolean.class)));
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
