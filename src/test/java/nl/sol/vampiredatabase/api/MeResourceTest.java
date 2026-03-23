package nl.sol.vampiredatabase.api;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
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
class MeResourceTest {

  private final DSLContext dsl;
  private final PasswordService passwordService;

  MeResourceTest(DSLContext dsl, PasswordService passwordService) {
    this.dsl = dsl;
    this.passwordService = passwordService;
  }

  @BeforeEach
  void setUp() {
    dsl.deleteFrom(table(name("user_person_search_layout_info"))).execute();
    dsl.deleteFrom(table(name("user_person_search_layout_tag_category"))).execute();
    dsl.deleteFrom(table(name("user_person_search_layout"))).execute();
    dsl.deleteFrom(table(name("refresh_tokens"))).execute();
    dsl.deleteFrom(table(name("user_permission"))).execute();
    dsl.deleteFrom(table(name("user_data_security"))).execute();
    dsl.deleteFrom(table(name("users"))).execute();
    dsl.deleteFrom(table(name("index_info"))).execute();
    dsl.deleteFrom(table(name("index_tag"))).execute();
    dsl.deleteFrom(table(name("index_category"))).execute();
    dsl.deleteFrom(table(name("index_data_security"))).execute();
    dsl.deleteFrom(table(name("index_language"))).execute();

    insertLanguage("EN", "English");
  }

  @Test
  void currentUserCanManagePersonSearchLayouts() {
    insertUser("layout_user", "secret123");
    UUID infoIndexA = insertInfoIndex("appearance");
    UUID infoIndexB = insertInfoIndex("clan");
    UUID categoryA = insertCategory("sect");
    UUID categoryB = insertCategory("domain");

    String accessToken = loginAndGetAccessToken("layout_user", "secret123");

    String firstLayoutId =
        given()
            .auth()
            .oauth2(accessToken)
            .contentType(ContentType.JSON)
            .body(
                """
                {
                  "name": "Default layout",
                  "defaultLayout": true,
                  "infoIndexIds": ["%s", "%s"],
                  "tagCategoryIds": ["%s"],
                  "sort": {
                    "direction": "asc",
                    "infoIndexId": "%s"
                  }
                }
                """
                    .formatted(infoIndexB, infoIndexA, categoryA, infoIndexB))
            .when()
            .post("/api/me/person-search-layouts")
            .then()
            .statusCode(201)
            .body("name", equalTo("Default layout"))
            .body("defaultLayout", equalTo(true))
            .body("infoIndexIds", hasSize(2))
            .body("infoIndexIds[0]", equalTo(infoIndexB.toString()))
            .body("infoIndexIds[1]", equalTo(infoIndexA.toString()))
            .body("tagCategoryIds[0]", equalTo(categoryA.toString()))
            .body("sort.direction", equalTo("asc"))
            .body("sort.infoIndexId", equalTo(infoIndexB.toString()))
            .extract()
            .path("id");

    String secondLayoutId =
        given()
            .auth()
            .oauth2(accessToken)
            .contentType(ContentType.JSON)
            .body(
                """
                {
                  "name": "Compact layout",
                  "defaultLayout": false,
                  "infoIndexIds": ["%s"],
                  "tagCategoryIds": ["%s"],
                  "sort": {
                    "direction": "desc",
                    "tagCategoryId": "%s"
                  }
                }
                """
                    .formatted(infoIndexA, categoryB, categoryB))
            .when()
            .post("/api/me/person-search-layouts")
            .then()
            .statusCode(201)
            .body("defaultLayout", equalTo(false))
            .extract()
            .path("id");

    given()
        .auth()
        .oauth2(accessToken)
        .when()
        .get("/api/me/person-search-layouts")
        .then()
        .statusCode(200)
        .body("$", hasSize(2))
        .body("[0].id", equalTo(firstLayoutId))
        .body("[1].id", equalTo(secondLayoutId));

    given()
        .auth()
        .oauth2(accessToken)
        .when()
        .get("/api/me/person-search-layouts/default")
        .then()
        .statusCode(200)
        .body("id", equalTo(firstLayoutId));

    given()
        .auth()
        .oauth2(accessToken)
        .contentType(ContentType.JSON)
        .body(
            """
            {
              "name": "Compact layout",
              "defaultLayout": true,
              "infoIndexIds": ["%s", "%s"],
              "tagCategoryIds": ["%s", "%s"],
              "sort": {
                "direction": "asc",
                "personField": "id"
              }
            }
            """
                .formatted(infoIndexA, infoIndexB, categoryB, categoryA))
        .when()
        .put("/api/me/person-search-layouts/{id}", secondLayoutId)
        .then()
        .statusCode(200)
        .body("id", equalTo(secondLayoutId))
        .body("defaultLayout", equalTo(true))
        .body("infoIndexIds[0]", equalTo(infoIndexA.toString()))
        .body("tagCategoryIds[0]", equalTo(categoryB.toString()))
        .body("sort.personField", equalTo("id"))
        .body("sort.infoIndexId", nullValue())
        .body("sort.tagCategoryId", nullValue());

    given()
        .auth()
        .oauth2(accessToken)
        .when()
        .get("/api/me/person-search-layouts/default")
        .then()
        .statusCode(200)
        .body("id", equalTo(secondLayoutId));

    given()
        .auth()
        .oauth2(accessToken)
        .when()
        .delete("/api/me/person-search-layouts/{id}", firstLayoutId)
        .then()
        .statusCode(204);

    given()
        .auth()
        .oauth2(accessToken)
        .when()
        .get("/api/me/person-search-layouts/{id}", firstLayoutId)
        .then()
        .statusCode(404);
  }

  private void insertLanguage(String languageId, String displayName) {
    dsl.insertInto(table(name("index_language")))
        .columns(field(name("id")), field(name("name")))
        .values(languageId, displayName)
        .execute();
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

  private UUID insertInfoIndex(String name) {
    UUID id = UUID.randomUUID();
    dsl.insertInto(table(name("index_info")))
        .columns(field(name("id")), field(name("name")))
        .values(id, name + "_" + id)
        .execute();
    return id;
  }

  private UUID insertCategory(String name) {
    UUID id = UUID.randomUUID();
    dsl.insertInto(table(name("index_category")))
        .columns(field(name("id")), field(name("name")))
        .values(id, name + "_" + id)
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
