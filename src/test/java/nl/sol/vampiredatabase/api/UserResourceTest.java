package nl.sol.vampiredatabase.api;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.notNullValue;
import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.name;
import static org.jooq.impl.DSL.table;
import static org.junit.jupiter.api.Assertions.assertFalse;

import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import java.util.UUID;
import nl.sol.vampiredatabase.auth.service.PasswordService;
import nl.sol.vampiredatabase.testing.PostgresTestResource;
import org.jooq.DSLContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

@QuarkusTest
@QuarkusTestResource(PostgresTestResource.class)
class UserResourceTest {

  private final DSLContext dsl;
  private final PasswordService passwordService;

  UserResourceTest(DSLContext dsl, PasswordService passwordService) {
    this.dsl = dsl;
    this.passwordService = passwordService;
  }

  @BeforeEach
  void setUp() {
    dsl.deleteFrom(table(name("boon"))).execute();
    dsl.deleteFrom(table(name("metadata"))).execute();
    dsl.deleteFrom(table(name("change_set"))).execute();
    dsl.deleteFrom(table(name("rollback_group_target"))).execute();
    dsl.deleteFrom(table(name("rollback_group"))).execute();
    dsl.deleteFrom(table(name("history_group"))).execute();
    dsl.deleteFrom(table(name("refresh_tokens"))).execute();
    dsl.deleteFrom(table(name("user_permission"))).execute();
    dsl.deleteFrom(table(name("user_data_security"))).execute();
    dsl.deleteFrom(table(name("users"))).execute();
    dsl.deleteFrom(table(name("person"))).execute();
    dsl.deleteFrom(table(name("index_user_permission"))).where(field(name("name")).eq("Admin")).execute();
    dsl.deleteFrom(table(name("index_user_permission"))).where(field(name("name")).eq("Read")).execute();
    dsl.deleteFrom(table(name("index_language"))).where(field(name("id")).in("EN", "FR")).execute();

    insertLanguage("EN", "English");
    insertLanguage("FR", "Francais");
  }

  @Test
  void firstRegistrationBootstrapsAnActiveAdminAccount() {
    given()
        .contentType(ContentType.JSON)
        .body(
            """
            {
              "username": "new_user",
              "password": "secret123",
              "displayName": "New User",
              "email": "new@example.com",
              "languageId": "FR",
              "escapeWebsite": "example.org",
              "stylesheet": "warm"
            }
            """)
        .when()
        .post("/api/users")
        .then()
        .statusCode(201)
        .body("id", notNullValue())
        .body("username", equalTo("new_user"))
        .body("displayName", equalTo("New User"))
        .body("email", equalTo("new@example.com"))
        .body("languageId", equalTo("FR"))
        .body("escapeWebsite", equalTo("example.org"))
        .body("stylesheet", equalTo("warm"))
        .body("active", equalTo(true));

    given()
        .contentType(ContentType.JSON)
        .body("{\"username\":\"new_user\",\"password\":\"secret123\"}")
        .when()
        .post("/api/auth/login")
        .then()
        .statusCode(200)
        .body("user.username", equalTo("new_user"))
        .body("user.active", equalTo(true))
        .body("user.permissions", hasItems("Admin"));
  }

  @Test
  void inactiveUserCanUseSelfServiceEndpoints() {
    registerUser("bootstrap_admin", "secret123");
    String userId = registerUser("self_user", "secret123");
    String accessToken = loginAndGetAccessToken("self_user", "secret123");

    given()
        .auth()
        .oauth2(accessToken)
        .when()
        .get("/api/users/{id}", userId)
        .then()
        .statusCode(200)
        .body("username", equalTo("self_user"))
        .body("active", equalTo(false))
        .body("languageId", equalTo("EN"))
        .body("escapeWebsite", equalTo("www.domain-utrecht.nl"))
        .body("stylesheet", equalTo("business"));

    given()
        .auth()
        .oauth2(accessToken)
        .contentType(ContentType.JSON)
        .body(
            """
            {
              "username": "self_user_renamed",
              "password": "new_secret123",
              "displayName": "Self Renamed",
              "email": "self@example.com",
              "languageId": "FR",
              "escapeWebsite": "updated.example",
              "stylesheet": "warm"
            }
            """)
        .when()
        .put("/api/users/{id}", userId)
        .then()
        .statusCode(200)
        .body("username", equalTo("self_user_renamed"))
        .body("displayName", equalTo("Self Renamed"))
        .body("email", equalTo("self@example.com"))
        .body("languageId", equalTo("FR"))
        .body("escapeWebsite", equalTo("updated.example"))
        .body("stylesheet", equalTo("warm"));

    given()
        .contentType(ContentType.JSON)
        .body("{\"username\":\"self_user\",\"password\":\"secret123\"}")
        .when()
        .post("/api/auth/login")
        .then()
        .statusCode(401);

    String updatedAccessToken = loginAndGetAccessToken("self_user_renamed", "new_secret123");

    given()
        .auth()
        .oauth2(updatedAccessToken)
        .when()
        .delete("/api/users/{id}", userId)
        .then()
        .statusCode(204);

    assertFalse(
        dsl.fetchExists(
            table(name("users")), field(name("id"), UUID.class).eq(UUID.fromString(userId))));
  }

  @Test
  void onlyAdminCanManageAnotherUsersAccount() {
    registerUser("bootstrap_admin", "secret123");
    UUID targetUserId = UUID.fromString(registerUser("target_user", "secret123"));
    UUID otherUserId = insertUser("other_user", "secret123", null);

    String otherAccessToken = loginAndGetAccessToken("other_user", "secret123");
    String adminAccessToken = loginAndGetAccessToken("bootstrap_admin", "secret123");

    given()
        .auth()
        .oauth2(otherAccessToken)
        .when()
        .get("/api/users/{id}", targetUserId)
        .then()
        .statusCode(403);

    given()
        .auth()
        .oauth2(adminAccessToken)
        .when()
        .get("/api/users/{id}", targetUserId)
        .then()
        .statusCode(200)
        .body("id", equalTo(targetUserId.toString()))
        .body("username", equalTo("target_user"));

    given()
        .auth()
        .oauth2(adminAccessToken)
        .when()
        .delete("/api/users/{id}", otherUserId)
        .then()
        .statusCode(204);
  }

  @Test
  void adminCanAssignPersonPermissionsDataSecurityAndActivation() {
    String adminUserId = registerUser("bootstrap_admin", "secret123");
    String pendingUserId = registerUser("pending_user", "secret123");
    String adminAccessToken = loginAndGetAccessToken("bootstrap_admin", "secret123");
    UUID personEntityId = insertCurrentPerson();
    UUID privateSecurityId = ensureSecurityTag("Private");
    insertPermission("Read");

    given()
        .auth()
        .oauth2(adminAccessToken)
        .when()
        .get("/api/admin/users/{id}/access", pendingUserId)
        .then()
        .statusCode(200)
        .body("user.id", equalTo(pendingUserId))
        .body("user.active", equalTo(false))
        .body("permissions.size()", equalTo(0))
        .body("dataSecurityIds.size()", equalTo(0));

    given()
        .auth()
        .oauth2(adminAccessToken)
        .contentType(ContentType.JSON)
        .body(
            """
            {
              "personEntityId": "%s",
              "active": true,
              "permissions": ["Admin", "Read"],
              "dataSecurityIds": ["%s"]
            }
            """
                .formatted(personEntityId, privateSecurityId))
        .when()
        .put("/api/admin/users/{id}/access", pendingUserId)
        .then()
        .statusCode(200)
        .body("user.id", equalTo(pendingUserId))
        .body("user.personEntityId", equalTo(personEntityId.toString()))
        .body("user.active", equalTo(true))
        .body("permissions", hasItems("Admin", "Read"))
        .body("dataSecurityIds", hasItems(privateSecurityId.toString()));

    given()
        .contentType(ContentType.JSON)
        .body("{\"username\":\"pending_user\",\"password\":\"secret123\"}")
        .when()
        .post("/api/auth/login")
        .then()
        .statusCode(200)
        .body("user.id", equalTo(pendingUserId))
        .body("user.personEntityId", equalTo(personEntityId.toString()))
        .body("user.active", equalTo(true))
        .body("user.permissions", hasItems("Admin", "Read"));
  }

  private UUID insertUser(String username, String password, String permissionName) {
    UUID userId = UUID.randomUUID();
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

    if (permissionName != null) {
      UUID permissionId = UUID.randomUUID();
      dsl.insertInto(table(name("index_user_permission")))
          .columns(field(name("id")), field(name("name")))
          .values(permissionId, permissionName)
          .execute();
      dsl.insertInto(table(name("user_permission")))
          .columns(field(name("id")), field(name("user_id")), field(name("index_user_permission_id")))
          .values(UUID.randomUUID(), userId, permissionId)
          .execute();
    }

    return userId;
  }

  private String registerUser(String username, String password) {
    return given()
        .contentType(ContentType.JSON)
        .body(
            """
            {
              "username": "%s",
              "password": "%s",
              "displayName": "%s"
            }
            """
                .formatted(username, password, username))
        .when()
        .post("/api/users")
        .then()
        .statusCode(201)
        .extract()
        .path("id");
  }

  private void insertLanguage(String languageId, String displayName) {
    dsl.insertInto(table(name("index_language")))
        .columns(field(name("id")), field(name("name")))
        .values(languageId, displayName)
        .execute();
  }

  private void insertPermission(String permissionName) {
    dsl.insertInto(table(name("index_user_permission")))
        .columns(field(name("id")), field(name("name")))
        .values(UUID.randomUUID(), permissionName)
        .execute();
  }

  private UUID insertCurrentPerson() {
    UUID versionId = UUID.randomUUID();
    UUID entityId = UUID.randomUUID();
    dsl.insertInto(table(name("person")))
        .columns(field(name("id")), field(name("entity_id")), field(name("current_ind")))
        .values(versionId, entityId, true)
        .execute();
    return entityId;
  }

  private UUID ensureSecurityTag(String securityName) {
    UUID existing =
        dsl.select(field(name("id"), UUID.class))
            .from(table(name("index_data_security")))
            .where(field(name("name")).eq(securityName))
            .fetchOne(field(name("id"), UUID.class));
    if (existing != null) {
      return existing;
    }

    UUID createdId = UUID.randomUUID();
    dsl.insertInto(table(name("index_data_security")))
        .columns(field(name("id")), field(name("name")))
        .values(createdId, securityName)
        .execute();
    return dsl.select(field(name("id"), UUID.class))
        .from(table(name("index_data_security")))
        .where(field(name("name")).eq(securityName))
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
