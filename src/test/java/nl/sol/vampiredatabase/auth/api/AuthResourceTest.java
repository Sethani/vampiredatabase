package nl.sol.vampiredatabase.auth.api;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.isEmptyOrNullString;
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
        dsl.deleteFrom(table(name("user_roles"))).execute();
        dsl.deleteFrom(table(name("role_permissions"))).execute();
        dsl.deleteFrom(table(name("permissions"))).execute();
        dsl.deleteFrom(table(name("roles"))).execute();
        dsl.deleteFrom(table(name("users"))).execute();

        UUID userId = UUID.randomUUID();
        UUID roleId = UUID.randomUUID();
        UUID permissionId = UUID.randomUUID();

        dsl.insertInto(table(name("users")))
            .columns(
                field(name("id")),
                field(name("username")),
                field(name("display_name")),
                field(name("password_hash")),
                field(name("clearance_level")),
                field(name("active")))
            .values(userId, "alice", "Alice", passwordService.hash("secret123"), 20, true)
            .execute();

        dsl.insertInto(table(name("roles")))
            .columns(field(name("id")), field(name("role_name")), field(name("description")))
            .values(roleId, "USER", "Basic user")
            .execute();

        dsl.insertInto(table(name("permissions")))
            .columns(field(name("id")), field(name("permission_name")), field(name("description")))
            .values(permissionId, "app:read", "Read application pages")
            .execute();

        dsl.insertInto(table(name("user_roles")))
            .columns(field(name("user_id")), field(name("role_id")))
            .values(userId, roleId)
            .execute();

        dsl.insertInto(table(name("role_permissions")))
            .columns(field(name("role_id")), field(name("permission_id")))
            .values(roleId, permissionId)
            .execute();
    }

    @Test
    void loginAndRefreshFlowWorks() {
        ValidatableResponse loginResponse = given()
            .contentType(ContentType.JSON)
            .body("""
                {
                  "username": "alice",
                  "password": "secret123"
                }
                """)
            .when().post("/api/auth/login")
            .then()
            .statusCode(200)
            .body("accessToken", not(isEmptyOrNullString()))
            .body("user.username", equalTo("alice"))
            .body("user.clearanceLevel", equalTo(20));

        String refreshCookie = loginResponse.extract().cookie("vd_refresh_token");

        given()
            .cookie("vd_refresh_token", refreshCookie)
            .when().post("/api/auth/refresh")
            .then()
            .statusCode(200)
            .body("accessToken", not(isEmptyOrNullString()))
            .body("user.permissions[0]", equalTo("app:read"));
    }
}
