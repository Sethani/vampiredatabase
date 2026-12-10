package nl.sol.vampiredatabase.auth.api;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.isEmptyOrNullString;
import static org.hamcrest.Matchers.not;
import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.name;
import static org.jooq.impl.DSL.table;

import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.response.ValidatableResponse;
import java.util.UUID;
import nl.sol.vampiredatabase.auth.service.PasswordService;
import nl.sol.vampiredatabase.testing.PostgresTestResource;
import org.jooq.DSLContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

@QuarkusTest
@QuarkusTestResource(PostgresTestResource.class)
class AuthResourceTest {

  private final DSLContext dsl;
  private final PasswordService passwordService;

  AuthResourceTest(DSLContext dsl, PasswordService passwordService) {
    this.dsl = dsl;
    this.passwordService = passwordService;
  }

  @BeforeEach
  void setUp() {
    dsl.deleteFrom(table(name("refresh_tokens"))).execute();
    dsl.deleteFrom(table(name("user_permission"))).execute();
    dsl.deleteFrom(table(name("users"))).execute();
    dsl.deleteFrom(table(name("index_user_permission")))
        .where(field(name("name")).eq("app:read"))
        .execute();
    dsl.deleteFrom(table(name("index_language"))).where(field(name("id")).eq("EN")).execute();

    UUID userId = UUID.randomUUID();
    UUID permissionId = UUID.randomUUID();

    dsl.insertInto(table(name("index_language")))
        .columns(field(name("id")), field(name("name")))
        .values("EN", "English")
        .execute();

    dsl.insertInto(table(name("users")))
        .columns(
            field(name("id")),
            field(name("username")),
            field(name("display_name")),
            field(name("language_id")),
            field(name("password_hash")),
            field(name("active")))
        .values(userId, "alice", "Alice", "EN", passwordService.hash("secret123"), true)
        .execute();

    dsl.insertInto(table(name("index_user_permission")))
        .columns(field(name("id")), field(name("name")))
        .values(permissionId, "app:read")
        .execute();

    dsl.insertInto(table(name("user_permission")))
        .columns(field(name("id")), field(name("user_id")), field(name("index_user_permission_id")))
        .values(UUID.randomUUID(), userId, permissionId)
        .execute();
  }

  @Test
  void loginAndRefreshFlowWorks() {
    ValidatableResponse loginResponse =
        given()
            .contentType(ContentType.JSON)
            .body(
                """
                {
                  "username": "alice",
                  "password": "secret123"
                }
                """)
            .when()
            .post("/api/auth/login")
            .then()
            .statusCode(200)
            .body("accessToken", not(isEmptyOrNullString()))
            .body("user.username", equalTo("alice"));

    String refreshCookie = loginResponse.extract().cookie("vd_refresh_token");

    given()
        .cookie("vd_refresh_token", refreshCookie)
        .when()
        .post("/api/auth/refresh")
        .then()
        .statusCode(200)
        .body("accessToken", not(isEmptyOrNullString()))
        .body("user.permissions[0]", equalTo("app:read"));
  }
}
