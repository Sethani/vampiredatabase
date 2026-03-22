package nl.sol.vampiredatabase.api;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.empty;
import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.name;
import static org.jooq.impl.DSL.table;

import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import java.util.List;
import java.util.UUID;
import nl.sol.vampiredatabase.auth.service.PasswordService;
import nl.sol.vampiredatabase.testing.PostgresTestResource;
import org.jooq.DSLContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

@QuarkusTest
@QuarkusTestResource(PostgresTestResource.class)
class ReferencesResourceTest {

  private final DSLContext dsl;
  private final PasswordService passwordService;

  ReferencesResourceTest(DSLContext dsl, PasswordService passwordService) {
    this.dsl = dsl;
    this.passwordService = passwordService;
  }

  @BeforeEach
  void setUp() {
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
        .values(userId, "inactive-user", "Inactive User", "EN", passwordService.hash("secret123"), false)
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
