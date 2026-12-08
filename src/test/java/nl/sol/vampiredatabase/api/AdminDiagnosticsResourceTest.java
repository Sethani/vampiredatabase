package nl.sol.vampiredatabase.api;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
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
@TestProfile(AdminDiagnosticsResourceTest.EnabledSqlDiagnosticsProfile.class)
class AdminDiagnosticsResourceTest {

  private final DSLContext dsl;
  private final PasswordService passwordService;

  AdminDiagnosticsResourceTest(DSLContext dsl, PasswordService passwordService) {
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
  void developerCanRunSelectSql() {
    insertUser("developer_user", "secret123");
    insertPermission("developer_user", "Developer");
    String accessToken = loginAndGetAccessToken("developer_user", "secret123");

    given()
        .auth()
        .oauth2(accessToken)
        .contentType(ContentType.JSON)
        .body(
            "{\"sql\":\"select current_database() as db_name, 42 as answer\",\"dryRun\":true,\"confirmMutating\":false}")
        .when()
        .post("/api/admin/diagnostics/sql")
        .then()
        .statusCode(200)
        .body("statementType", equalTo("select"))
        .body("mutating", equalTo(false))
        .body("dryRun", equalTo(true))
        .body("columns", hasSize(2))
        .body("columns[0]", equalTo("db_name"))
        .body("columns[1]", equalTo("answer"))
        .body("rows", hasSize(1))
        .body("rows[0].answer", equalTo(42))
        .body("rowCount", equalTo(1))
        .body("truncated", equalTo(false));
  }

  @Test
  void nonDeveloperIsRejected() {
    insertUser("plain_user", "secret123");
    String accessToken = loginAndGetAccessToken("plain_user", "secret123");

    given()
        .auth()
        .oauth2(accessToken)
        .contentType(ContentType.JSON)
        .body("{\"sql\":\"select 1 as value\",\"dryRun\":true,\"confirmMutating\":false}")
        .when()
        .post("/api/admin/diagnostics/sql")
        .then()
        .statusCode(403)
        .body("message", equalTo("You are not allowed to use SQL diagnostics"));
  }

  @Test
  void adminWithoutDeveloperRoleIsRejected() {
    insertUser("admin_user", "secret123");
    insertPermission("admin_user", "Admin");
    String accessToken = loginAndGetAccessToken("admin_user", "secret123");

    given()
        .auth()
        .oauth2(accessToken)
        .contentType(ContentType.JSON)
        .body("{\"sql\":\"select 1 as value\",\"dryRun\":true,\"confirmMutating\":false}")
        .when()
        .post("/api/admin/diagnostics/sql")
        .then()
        .statusCode(403)
        .body("message", equalTo("You are not allowed to use SQL diagnostics"));
  }

  @Test
  void mutatingSqlRequiresExplicitConfirmation() {
    insertUser("developer_user", "secret123");
    insertPermission("developer_user", "Developer");
    insertUser("cleanup_target", "secret123");
    String accessToken = loginAndGetAccessToken("developer_user", "secret123");

    given()
        .auth()
        .oauth2(accessToken)
        .contentType(ContentType.JSON)
        .body(
            "{\"sql\":\"delete from users where username = 'cleanup_target'\",\"dryRun\":false,\"confirmMutating\":false}")
        .when()
        .post("/api/admin/diagnostics/sql")
        .then()
        .statusCode(400)
        .body("message", equalTo("Mutating SQL requires explicit confirmation"));
  }

  @Test
  void developerCanRunDeleteSqlAsDryRun() {
    insertUser("developer_user", "secret123");
    insertPermission("developer_user", "Developer");
    insertUser("cleanup_target", "secret123");
    String accessToken = loginAndGetAccessToken("developer_user", "secret123");

    given()
        .auth()
        .oauth2(accessToken)
        .contentType(ContentType.JSON)
        .body(
            "{\"sql\":\"delete from users where username = 'cleanup_target'\",\"dryRun\":true,\"confirmMutating\":true}")
        .when()
        .post("/api/admin/diagnostics/sql")
        .then()
        .statusCode(200)
        .body("statementType", equalTo("delete"))
        .body("mutating", equalTo(true))
        .body("dryRun", equalTo(true))
        .body("columns", hasSize(0))
        .body("rows", hasSize(0))
        .body("rowCount", equalTo(1))
        .body("truncated", equalTo(false));

    given()
        .auth()
        .oauth2(accessToken)
        .contentType(ContentType.JSON)
        .body(
            "{\"sql\":\"select count(*) as total from users where username = 'cleanup_target'\",\"dryRun\":true,\"confirmMutating\":false}")
        .when()
        .post("/api/admin/diagnostics/sql")
        .then()
        .statusCode(200)
        .body("rows[0].total", equalTo(1));
  }

  @Test
  void developerCanRunDeleteSqlCommitted() {
    insertUser("developer_user", "secret123");
    insertPermission("developer_user", "Developer");
    insertUser("cleanup_target", "secret123");
    String accessToken = loginAndGetAccessToken("developer_user", "secret123");

    given()
        .auth()
        .oauth2(accessToken)
        .contentType(ContentType.JSON)
        .body(
            "{\"sql\":\"delete from users where username = 'cleanup_target'\",\"dryRun\":false,\"confirmMutating\":true}")
        .when()
        .post("/api/admin/diagnostics/sql")
        .then()
        .statusCode(200)
        .body("statementType", equalTo("delete"))
        .body("mutating", equalTo(true))
        .body("dryRun", equalTo(false))
        .body("rowCount", equalTo(1));

    given()
        .auth()
        .oauth2(accessToken)
        .contentType(ContentType.JSON)
        .body(
            "{\"sql\":\"select count(*) as total from users where username = 'cleanup_target'\",\"dryRun\":true,\"confirmMutating\":false}")
        .when()
        .post("/api/admin/diagnostics/sql")
        .then()
        .statusCode(200)
        .body("rows[0].total", equalTo(0));
  }

  @Test
  void schemaChangeSqlIsRejected() {
    insertUser("developer_user", "secret123");
    insertPermission("developer_user", "Developer");
    String accessToken = loginAndGetAccessToken("developer_user", "secret123");

    given()
        .auth()
        .oauth2(accessToken)
        .contentType(ContentType.JSON)
        .body(
            "{\"sql\":\"alter table users add column nope text\",\"dryRun\":false,\"confirmMutating\":true}")
        .when()
        .post("/api/admin/diagnostics/sql")
        .then()
        .statusCode(400)
        .body(
            "message",
            equalTo("Only SELECT, INSERT, UPDATE, and DELETE style SQL statements are allowed"));
  }

  @Test
  void selectContainingDomitorIsNotRejectedAsMutating() {
    insertUser("developer_user", "secret123");
    insertPermission("developer_user", "Developer");
    String accessToken = loginAndGetAccessToken("developer_user", "secret123");

    given()
        .auth()
        .oauth2(accessToken)
        .contentType(ContentType.JSON)
        .body(
            "{\"sql\":\"select 'domitor' as relationship_name\",\"dryRun\":true,\"confirmMutating\":false}")
        .when()
        .post("/api/admin/diagnostics/sql")
        .then()
        .statusCode(200)
        .body("rows[0].relationship_name", equalTo("domitor"));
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

  public static class EnabledSqlDiagnosticsProfile
      implements io.quarkus.test.junit.QuarkusTestProfile {
    @Override
    public Map<String, String> getConfigOverrides() {
      return Map.of(
          "app.diagnostics.sql.enabled", "true",
          "app.diagnostics.sql.max-rows", "25",
          "app.diagnostics.sql.timeout", "PT3S",
          "app.sample-users.enabled", "false");
    }
  }
}
