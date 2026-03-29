package nl.sol.vampiredatabase.api;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.name;
import static org.jooq.impl.DSL.table;

import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.TestProfile;
import io.restassured.http.ContentType;
import java.util.Map;
import java.util.UUID;
import nl.sol.vampiredatabase.auth.service.PasswordService;
import nl.sol.vampiredatabase.testing.PostgresTestResource;
import org.jooq.DSLContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

@QuarkusTest
@QuarkusTestResource(PostgresTestResource.class)
@TestProfile(AdminDiagnosticsResourceDisabledTest.DisabledSqlDiagnosticsProfile.class)
class AdminDiagnosticsResourceDisabledTest {

  private final DSLContext dsl;
  private final PasswordService passwordService;

  AdminDiagnosticsResourceDisabledTest(DSLContext dsl, PasswordService passwordService) {
    this.dsl = dsl;
    this.passwordService = passwordService;
  }

  @BeforeEach
  void setUp() {
    dsl.deleteFrom(table(name("refresh_tokens"))).execute();
    dsl.deleteFrom(table(name("user_permission"))).execute();
    dsl.deleteFrom(table(name("user_data_security"))).execute();
    dsl.deleteFrom(table(name("users"))).execute();
  }

  @Test
  void endpointIsRejectedWhenFeatureIsDisabled() {
    insertUser("developer_user", "secret123");
    insertPermission("developer_user", "Developer");
    String accessToken = loginAndGetAccessToken("developer_user", "secret123");

    given()
        .auth()
        .oauth2(accessToken)
        .contentType(ContentType.JSON)
        .body("{\"sql\":\"select 1 as value\"}")
        .when()
        .post("/api/admin/diagnostics/sql")
        .then()
        .statusCode(403)
        .body("message", equalTo("SQL diagnostics are disabled"));
  }

  private void insertUser(String username, String password) {
    dsl.insertInto(table(name("users")))
        .columns(
            field(name("id")),
            field(name("username")),
            field(name("display_name")),
            field(name("language_id")),
            field(name("password_hash")),
            field(name("active")))
        .values(UUID.randomUUID(), username, username, "EN", passwordService.hash(password), true)
        .execute();
  }

  private void insertPermission(String username, String permissionName) {
    UUID userId =
        dsl.select(field(name("id"), UUID.class))
            .from(table(name("users")))
            .where(field(name("username"), String.class).eq(username))
            .fetchOne(field(name("id"), UUID.class));

    dsl.insertInto(table(name("index_user_permission")))
        .columns(field(name("id")), field(name("name")))
        .values(UUID.randomUUID(), permissionName)
        .onConflict(field(name("name")))
        .doUpdate()
        .set(field(name("name")), permissionName)
        .execute();

    UUID permissionId =
        dsl.select(field(name("id"), UUID.class))
            .from(table(name("index_user_permission")))
            .where(field(name("name"), String.class).eq(permissionName))
            .fetchOne(field(name("id"), UUID.class));

    dsl.insertInto(table(name("user_permission")))
        .columns(field(name("id")), field(name("user_id")), field(name("index_user_permission_id")))
        .values(UUID.randomUUID(), userId, permissionId)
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

  public static class DisabledSqlDiagnosticsProfile implements io.quarkus.test.junit.QuarkusTestProfile {
    @Override
    public Map<String, String> getConfigOverrides() {
      return Map.of(
          "app.diagnostics.sql.enabled", "false",
          "app.sample-users.enabled", "false",
          "app.sample-users.folder", "sampleusers");
    }
  }
}
