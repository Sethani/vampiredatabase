package nl.sol.vampiredatabase.api;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.notNullValue;
import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.name;
import static org.jooq.impl.DSL.table;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import java.time.OffsetDateTime;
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
    dsl.deleteFrom(table(name("translations_site_elements"))).execute();
    dsl.deleteFrom(table(name("translations_boon"))).execute();
    dsl.deleteFrom(table(name("translations_tags"))).execute();
    dsl.deleteFrom(table(name("translations_category"))).execute();
    dsl.deleteFrom(table(name("translations_info"))).execute();
    dsl.deleteFrom(table(name("index_user_permission")))
        .where(field(name("name")).eq("Admin"))
        .execute();
    dsl.deleteFrom(table(name("index_user_permission")))
        .where(field(name("name")).eq("Read"))
        .execute();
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
              "password": "Secret123!",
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
        .body("{\"username\":\"new_user\",\"password\":\"Secret123!\"}")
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
    registerUser("bootstrap_admin", "Secret123!");
    String userId = registerUser("self_user", "Secret123!");
    String accessToken = loginAndGetAccessToken("self_user", "Secret123!");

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
              "oldPassword": "Secret123!",
              "password": "New_secret123!",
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
        .body("{\"username\":\"self_user\",\"password\":\"Secret123!\"}")
        .when()
        .post("/api/auth/login")
        .then()
        .statusCode(401);

    String updatedAccessToken = loginAndGetAccessToken("self_user_renamed", "New_secret123!");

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
    registerUser("bootstrap_admin", "Secret123!");
    UUID targetUserId = UUID.fromString(registerUser("target_user", "Secret123!"));
    UUID otherUserId = insertUser("other_user", "Secret123!", null);

    String otherAccessToken = loginAndGetAccessToken("other_user", "Secret123!");
    String adminAccessToken = loginAndGetAccessToken("bootstrap_admin", "Secret123!");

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
    String adminUserId = registerUser("bootstrap_admin", "Secret123!");
    String pendingUserId = registerUser("pending_user", "Secret123!");
    String adminAccessToken = loginAndGetAccessToken("bootstrap_admin", "Secret123!");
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
        .body("{\"username\":\"pending_user\",\"password\":\"Secret123!\"}")
        .when()
        .post("/api/auth/login")
        .then()
        .statusCode(200)
        .body("user.id", equalTo(pendingUserId))
        .body("user.personEntityId", equalTo(personEntityId.toString()))
        .body("user.active", equalTo(true))
        .body("user.permissions", hasItems("Admin", "Read"));
  }

  @Test
  void adminCanResetUserPasswordAndRevokeRefreshTokens() {
    registerUser("bootstrap_admin", "Secret123!");
    String targetUserId = registerUser("target_user", "Secret123!");
    String adminAccessToken = loginAndGetAccessToken("bootstrap_admin", "Secret123!");
    UUID refreshTokenId = UUID.randomUUID();

    dsl.insertInto(table(name("refresh_tokens")))
        .columns(
            field(name("id")),
            field(name("user_id")),
            field(name("token_hash")),
            field(name("expires_at")))
        .values(
            refreshTokenId,
            UUID.fromString(targetUserId),
            "hash-" + refreshTokenId,
            OffsetDateTime.now().plusDays(1))
        .execute();

    String temporaryPassword =
        given()
            .auth()
            .oauth2(adminAccessToken)
            .contentType(ContentType.JSON)
            .body("{\"generatePassword\":true,\"revokeSessions\":true}")
            .when()
            .post("/api/admin/users/{id}/password-reset", targetUserId)
            .then()
            .statusCode(200)
            .body("temporaryPassword", notNullValue())
            .body("user.id", equalTo(targetUserId))
            .body("revokedRefreshTokenCount", equalTo(1))
            .extract()
            .path("temporaryPassword");

    given()
        .contentType(ContentType.JSON)
        .body("{\"username\":\"target_user\",\"password\":\"Secret123!\"}")
        .when()
        .post("/api/auth/login")
        .then()
        .statusCode(401);

    given()
        .contentType(ContentType.JSON)
        .body("{\"username\":\"target_user\",\"password\":\"" + temporaryPassword + "\"}")
        .when()
        .post("/api/auth/login")
        .then()
        .statusCode(200)
        .body("user.username", equalTo("target_user"));

    assertNotNull(
        dsl.select(field(name("revoked_at"), OffsetDateTime.class))
            .from(table(name("refresh_tokens")))
            .where(field(name("id"), UUID.class).eq(refreshTokenId))
            .fetchOne(field(name("revoked_at"), OffsetDateTime.class)));
  }

  @Test
  void adminCanSetSpecificTemporaryPasswordWithoutRevokingSessions() {
    registerUser("bootstrap_admin", "Secret123!");
    String targetUserId = registerUser("target_user", "Secret123!");
    String adminAccessToken = loginAndGetAccessToken("bootstrap_admin", "Secret123!");

    given()
        .auth()
        .oauth2(adminAccessToken)
        .contentType(ContentType.JSON)
        .body(
            """
            {
              "generatePassword": false,
              "password": "Manual123!",
              "revokeSessions": false
            }
            """)
        .when()
        .post("/api/admin/users/{id}/password-reset", targetUserId)
        .then()
        .statusCode(200)
        .body("temporaryPassword", equalTo("Manual123!"))
        .body("revokedRefreshTokenCount", equalTo(0));

    given()
        .contentType(ContentType.JSON)
        .body("{\"username\":\"target_user\",\"password\":\"Manual123!\"}")
        .when()
        .post("/api/auth/login")
        .then()
        .statusCode(200);
  }

  @Test
  void nonAdminCannotResetAnotherUsersPassword() {
    registerUser("bootstrap_admin", "Secret123!");
    String targetUserId = registerUser("target_user", "Secret123!");
    UUID plainUserId = insertUser("plain_user", "Secret123!", null);
    String plainAccessToken = loginAndGetAccessToken("plain_user", "Secret123!");

    given()
        .auth()
        .oauth2(plainAccessToken)
        .contentType(ContentType.JSON)
        .body("{\"generatePassword\":true}")
        .when()
        .post("/api/admin/users/{id}/password-reset", targetUserId)
        .then()
        .statusCode(403);

    org.junit.jupiter.api.Assertions.assertTrue(
        dsl.fetchExists(table(name("users")), field(name("id"), UUID.class).eq(plainUserId)));
  }

  @Test
  void ownerCanTransferOwnerRoleToAnotherUser() {
    String ownerUserId = registerUser("bootstrap_admin", "Secret123!");
    String targetUserId = registerUser("target_user", "Secret123!");
    insertPermission("Owner");
    String adminAccessToken = loginAndGetAccessToken("bootstrap_admin", "Secret123!");
    UUID ownerPermissionId =
        dsl.select(field(name("id"), UUID.class))
            .from(table(name("index_user_permission")))
            .where(field(name("name")).eq("Owner"))
            .fetchOne(field(name("id"), UUID.class));

    dsl.insertInto(table(name("user_permission")))
        .columns(field(name("id")), field(name("user_id")), field(name("index_user_permission_id")))
        .values(UUID.randomUUID(), UUID.fromString(ownerUserId), ownerPermissionId)
        .execute();

    given()
        .auth()
        .oauth2(adminAccessToken)
        .contentType(ContentType.JSON)
        .body(
            """
            {
              "active": false,
              "permissions": ["Owner"],
              "dataSecurityIds": []
            }
            """)
        .when()
        .put("/api/admin/users/{id}/access", targetUserId)
        .then()
        .statusCode(200)
        .body("permissions", hasItems("Owner"));

    given()
        .auth()
        .oauth2(adminAccessToken)
        .when()
        .get("/api/admin/users/{id}/access", ownerUserId)
        .then()
        .statusCode(200)
        .body("permissions.size()", equalTo(1))
        .body("permissions[0]", equalTo("Admin"));
  }

  @Test
  void nonOwnerCannotAssignOwnerRole() {
    registerUser("bootstrap_admin", "Secret123!");
    String targetUserId = registerUser("target_user", "Secret123!");
    insertPermission("Owner");
    String adminAccessToken = loginAndGetAccessToken("bootstrap_admin", "Secret123!");

    given()
        .auth()
        .oauth2(adminAccessToken)
        .contentType(ContentType.JSON)
        .body(
            """
            {
              "active": false,
              "permissions": ["Owner"],
              "dataSecurityIds": []
            }
            """)
        .when()
        .put("/api/admin/users/{id}/access", targetUserId)
        .then()
        .statusCode(403);
  }

  @Test
  void deletingUserCascadesAccessRowsAndNullsAuditReferences() {
    registerUser("bootstrap_admin", "Secret123!");
    UUID doomedUserId = insertUser("doomed_user", "Secret123!", "Read");
    UUID refreshTokenId = UUID.randomUUID();
    UUID securityId = ensureSecurityTag("Private");
    UUID metadataId = UUID.randomUUID();

    dsl.insertInto(table(name("user_data_security")))
        .columns(field(name("id")), field(name("user_id")), field(name("index_data_security_id")))
        .values(UUID.randomUUID(), doomedUserId, securityId)
        .execute();

    dsl.insertInto(table(name("refresh_tokens")))
        .columns(
            field(name("id")),
            field(name("user_id")),
            field(name("token_hash")),
            field(name("expires_at")))
        .values(
            refreshTokenId,
            doomedUserId,
            "hash-" + refreshTokenId,
            java.time.OffsetDateTime.now().plusDays(1))
        .execute();

    dsl.insertInto(table(name("metadata")))
        .columns(
            field(name("id")),
            field(name("item_type")),
            field(name("item_id")),
            field(name("created_by")))
        .values(metadataId, "user-test", UUID.randomUUID(), doomedUserId)
        .execute();

    String adminAccessToken = loginAndGetAccessToken("bootstrap_admin", "Secret123!");

    given()
        .auth()
        .oauth2(adminAccessToken)
        .when()
        .delete("/api/users/{id}", doomedUserId)
        .then()
        .statusCode(204);

    assertFalse(
        dsl.fetchExists(table(name("users")), field(name("id"), UUID.class).eq(doomedUserId)));
    assertFalse(
        dsl.fetchExists(
            table(name("user_permission")), field(name("user_id"), UUID.class).eq(doomedUserId)));
    assertFalse(
        dsl.fetchExists(
            table(name("user_data_security")),
            field(name("user_id"), UUID.class).eq(doomedUserId)));
    assertFalse(
        dsl.fetchExists(
            table(name("refresh_tokens")), field(name("user_id"), UUID.class).eq(doomedUserId)));
    assertNull(
        dsl.select(field(name("created_by"), UUID.class))
            .from(table(name("metadata")))
            .where(field(name("id"), UUID.class).eq(metadataId))
            .fetchOne(field(name("created_by"), UUID.class)));
  }

  @Test
  void cannotDeleteUserWhenThatWouldLeaveZeroAdmins() {
    String adminUserId = registerUser("bootstrap_admin", "Secret123!");
    String adminAccessToken = loginAndGetAccessToken("bootstrap_admin", "Secret123!");

    given()
        .auth()
        .oauth2(adminAccessToken)
        .when()
        .delete("/api/users/{id}", adminUserId)
        .then()
        .statusCode(400);

    org.junit.jupiter.api.Assertions.assertTrue(
        dsl.fetchExists(
            table(name("users")), field(name("id"), UUID.class).eq(UUID.fromString(adminUserId))));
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
          .columns(
              field(name("id")), field(name("user_id")), field(name("index_user_permission_id")))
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
        .onConflict(field(name("name")))
        .doNothing()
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
