package nl.sol.vampiredatabase.api;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.name;
import static org.jooq.impl.DSL.table;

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
class ReferencesCategoryResourceTest {

  private final DSLContext dsl;
  private final PasswordService passwordService;

  ReferencesCategoryResourceTest(DSLContext dsl, PasswordService passwordService) {
    this.dsl = dsl;
    this.passwordService = passwordService;
  }

  @BeforeEach
  void setUp() {
    dsl.deleteFrom(table(name("user_data_security"))).execute();
    dsl.deleteFrom(table(name("users"))).execute();
    dsl.deleteFrom(table(name("translations_category")))
        .where(field(name("input")).like("cat_ref_test_%"))
        .execute();
    dsl.deleteFrom(table(name("index_category")))
        .where(field(name("name")).like("cat_ref_test_%"))
        .execute();
  }

  @Test
  void categoriesAreFilteredBySecurity() {
    UUID privateTagId = lookupSecurityTag("Private");
    UUID userId = UUID.randomUUID();

    dsl.insertInto(table(name("users")))
        .columns(
            field(name("id")),
            field(name("username")),
            field(name("display_name")),
            field(name("language_id")),
            field(name("password_hash")),
            field(name("active")))
        .values(userId, "category-user", "Category User", "EN", passwordService.hash("secret123"), true)
        .execute();

    dsl.insertInto(table(name("user_data_security")))
        .columns(field(name("id")), field(name("user_id")), field(name("index_data_security_id")))
        .values(UUID.randomUUID(), userId, privateTagId)
        .execute();

    UUID privateCategoryId = UUID.randomUUID();
    dsl.insertInto(table(name("index_category")))
        .columns(field(name("id")), field(name("name")), field(name("index_data_security_id")))
        .values(privateCategoryId, "cat_ref_test_private", privateTagId)
        .execute();
    dsl.insertInto(table(name("translations_category")))
        .columns(field(name("text_id")), field(name("index_id")), field(name("language_id")), field(name("input")))
        .values(UUID.randomUUID(), privateCategoryId, "EN", "cat_ref_test_private")
        .execute();

    UUID openCategoryId = UUID.randomUUID();
    dsl.insertInto(table(name("index_category")))
        .columns(field(name("id")), field(name("name")), field(name("index_data_security_id")))
        .values(openCategoryId, "cat_ref_test_open", null)
        .execute();
    dsl.insertInto(table(name("translations_category")))
        .columns(field(name("text_id")), field(name("index_id")), field(name("language_id")), field(name("input")))
        .values(UUID.randomUUID(), openCategoryId, "EN", "cat_ref_test_open")
        .execute();

    String accessToken = loginAndGetAccessToken("category-user", "secret123");

    given()
        .auth()
        .oauth2(accessToken)
        .accept(ContentType.JSON)
        .when()
        .get("/api/references/categories")
        .then()
        .statusCode(200)
        .body("findAll { it.displayName == 'cat_ref_test_private' }.size()", equalTo(1))
        .body("findAll { it.displayName == 'cat_ref_test_open' }.size()", equalTo(1));
  }

  @Test
  void unauthorizedUserCannotSeeRestrictedCategories() {
    UUID privateTagId = lookupSecurityTag("Private");
    UUID userId = UUID.randomUUID();

    dsl.insertInto(table(name("users")))
        .columns(
            field(name("id")),
            field(name("username")),
            field(name("display_name")),
            field(name("language_id")),
            field(name("password_hash")),
            field(name("active")))
        .values(userId, "plain-category-user", "Plain Category User", "EN", passwordService.hash("secret123"), true)
        .execute();

    UUID privateCategoryId = UUID.randomUUID();
    dsl.insertInto(table(name("index_category")))
        .columns(field(name("id")), field(name("name")), field(name("index_data_security_id")))
        .values(privateCategoryId, "cat_ref_test_private_only", privateTagId)
        .execute();
    dsl.insertInto(table(name("translations_category")))
        .columns(field(name("text_id")), field(name("index_id")), field(name("language_id")), field(name("input")))
        .values(UUID.randomUUID(), privateCategoryId, "EN", "cat_ref_test_private_only")
        .execute();

    UUID openCategoryId = UUID.randomUUID();
    dsl.insertInto(table(name("index_category")))
        .columns(field(name("id")), field(name("name")), field(name("index_data_security_id")))
        .values(openCategoryId, "cat_ref_test_open_only", null)
        .execute();
    dsl.insertInto(table(name("translations_category")))
        .columns(field(name("text_id")), field(name("index_id")), field(name("language_id")), field(name("input")))
        .values(UUID.randomUUID(), openCategoryId, "EN", "cat_ref_test_open_only")
        .execute();

    String accessToken = loginAndGetAccessToken("plain-category-user", "secret123");

    given()
        .auth()
        .oauth2(accessToken)
        .accept(ContentType.JSON)
        .when()
        .get("/api/references/categories")
        .then()
        .statusCode(200)
        .body("findAll { it.displayName == 'cat_ref_test_private_only' }.size()", equalTo(0))
        .body("findAll { it.displayName == 'cat_ref_test_open_only' }.size()", equalTo(1));
  }

  private UUID lookupSecurityTag(String name) {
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
