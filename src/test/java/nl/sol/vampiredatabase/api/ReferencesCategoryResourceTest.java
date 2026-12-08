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
    dsl.deleteFrom(table(name("index_tag")))
        .where(field(name("name")).like("cat_ref_test_%"))
        .execute();
    dsl.deleteFrom(table(name("translations_category")))
        .where(field(name("input")).like("cat_ref_test_%"))
        .execute();
    dsl.deleteFrom(table(name("index_category")))
        .where(field(name("name")).like("cat_ref_test_%"))
        .execute();
    dsl.deleteFrom(table(name("index_data_security")))
        .where(field(name("name")).eq("Private"))
        .execute();
    dsl.deleteFrom(table(name("index_language"))).where(field(name("id")).eq("EN")).execute();
    dsl.insertInto(table(name("index_language")))
        .columns(field(name("id")), field(name("name")))
        .values("EN", "English")
        .execute();
  }

  @Test
  void categoriesAreFilteredBySecurity() {
    UUID privateTagId = insertSecurityTag("Private");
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
            userId, "category-user", "Category User", "EN", passwordService.hash("secret123"), true)
        .execute();

    dsl.insertInto(table(name("user_data_security")))
        .columns(field(name("id")), field(name("user_id")), field(name("index_data_security_id")))
        .values(UUID.randomUUID(), userId, privateTagId)
        .execute();

    UUID privateCategoryId = UUID.randomUUID();
    dsl.insertInto(table(name("index_category")))
        .columns(
            field(name("id")),
            field(name("name")),
            field(name("index_data_security_id")),
            field(name("menu")))
        .values(privateCategoryId, "cat_ref_test_private", privateTagId, false)
        .execute();
    dsl.insertInto(table(name("translations_category")))
        .columns(
            field(name("text_id")),
            field(name("index_id")),
            field(name("language_id")),
            field(name("input")))
        .values(UUID.randomUUID(), privateCategoryId, "EN", "cat_ref_test_private")
        .execute();

    UUID openCategoryId = UUID.randomUUID();
    dsl.insertInto(table(name("index_category")))
        .columns(
            field(name("id")),
            field(name("name")),
            field(name("index_data_security_id")),
            field(name("menu")))
        .values(openCategoryId, "cat_ref_test_open", null, true)
        .execute();
    dsl.insertInto(table(name("translations_category")))
        .columns(
            field(name("text_id")),
            field(name("index_id")),
            field(name("language_id")),
            field(name("input")))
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
        .body("findAll { it.displayName == 'cat_ref_test_open' }.size()", equalTo(1))
        .body("find { it.displayName == 'cat_ref_test_private' }.menu", equalTo(false))
        .body("find { it.displayName == 'cat_ref_test_open' }.menu", equalTo(true));
  }

  @Test
  void unauthorizedUserCannotSeeRestrictedCategories() {
    UUID privateTagId = insertSecurityTag("Private");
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
            "plain-category-user",
            "Plain Category User",
            "EN",
            passwordService.hash("secret123"),
            true)
        .execute();

    UUID privateCategoryId = UUID.randomUUID();
    dsl.insertInto(table(name("index_category")))
        .columns(
            field(name("id")),
            field(name("name")),
            field(name("index_data_security_id")),
            field(name("menu")))
        .values(privateCategoryId, "cat_ref_test_private_only", privateTagId, false)
        .execute();
    dsl.insertInto(table(name("translations_category")))
        .columns(
            field(name("text_id")),
            field(name("index_id")),
            field(name("language_id")),
            field(name("input")))
        .values(UUID.randomUUID(), privateCategoryId, "EN", "cat_ref_test_private_only")
        .execute();

    UUID openCategoryId = UUID.randomUUID();
    dsl.insertInto(table(name("index_category")))
        .columns(
            field(name("id")),
            field(name("name")),
            field(name("index_data_security_id")),
            field(name("menu")))
        .values(openCategoryId, "cat_ref_test_open_only", null, true)
        .execute();
    dsl.insertInto(table(name("translations_category")))
        .columns(
            field(name("text_id")),
            field(name("index_id")),
            field(name("language_id")),
            field(name("input")))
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

  @Test
  void categoryTagsReturnOnlyVisibleTagsInsideThatCategory() {
    UUID privateTagId = insertSecurityTag("Private");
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
            "category-tag-user",
            "Category Tag User",
            "EN",
            passwordService.hash("secret123"),
            true)
        .execute();

    UUID categoryId = UUID.randomUUID();
    dsl.insertInto(table(name("index_category")))
        .columns(field(name("id")), field(name("name")))
        .values(categoryId, "cat_ref_test_tag_bucket")
        .execute();
    dsl.insertInto(table(name("translations_category")))
        .columns(
            field(name("text_id")),
            field(name("index_id")),
            field(name("language_id")),
            field(name("input")))
        .values(UUID.randomUUID(), categoryId, "EN", "cat_ref_test_tag_bucket")
        .execute();

    UUID visibleTagId = UUID.randomUUID();
    dsl.insertInto(table(name("index_tag")))
        .columns(
            field(name("id")),
            field(name("name")),
            field(name("category_id")),
            field(name("index_data_security_id")))
        .values(visibleTagId, "cat_ref_test_visible_tag", categoryId, null)
        .execute();

    UUID privateIndexTagId = UUID.randomUUID();
    dsl.insertInto(table(name("index_tag")))
        .columns(
            field(name("id")),
            field(name("name")),
            field(name("category_id")),
            field(name("index_data_security_id")))
        .values(privateIndexTagId, "cat_ref_test_private_tag", categoryId, privateTagId)
        .execute();

    UUID otherCategoryId = UUID.randomUUID();
    dsl.insertInto(table(name("index_category")))
        .columns(field(name("id")), field(name("name")))
        .values(otherCategoryId, "cat_ref_test_other_bucket")
        .execute();

    UUID otherCategoryTagId = UUID.randomUUID();
    dsl.insertInto(table(name("index_tag")))
        .columns(
            field(name("id")),
            field(name("name")),
            field(name("category_id")),
            field(name("index_data_security_id")))
        .values(otherCategoryTagId, "cat_ref_test_other_tag", otherCategoryId, null)
        .execute();

    String accessToken = loginAndGetAccessToken("category-tag-user", "secret123");

    given()
        .auth()
        .oauth2(accessToken)
        .accept(ContentType.JSON)
        .when()
        .get("/api/references/categories/{id}/tags", categoryId)
        .then()
        .statusCode(200)
        .body("findAll { it.displayName == 'cat_ref_test_visible_tag' }.size()", equalTo(1))
        .body("findAll { it.displayName == 'cat_ref_test_private_tag' }.size()", equalTo(0))
        .body("findAll { it.displayName == 'cat_ref_test_other_tag' }.size()", equalTo(0));
  }

  private UUID insertSecurityTag(String securityName) {
    UUID id = UUID.randomUUID();
    dsl.insertInto(table(name("index_data_security")))
        .columns(field(name("id")), field(name("name")))
        .values(id, securityName)
        .execute();
    return id;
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
