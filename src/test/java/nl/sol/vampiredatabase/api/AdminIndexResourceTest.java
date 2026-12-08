package nl.sol.vampiredatabase.api;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.name;
import static org.jooq.impl.DSL.table;

import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import nl.sol.vampiredatabase.testing.PostgresTestResource;
import org.jooq.DSLContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

@QuarkusTest
@QuarkusTestResource(PostgresTestResource.class)
class AdminIndexResourceTest {
  private static final String ADMIN_PASSWORD = "Secret123!";

  private final DSLContext dsl;

  AdminIndexResourceTest(DSLContext dsl) {
    this.dsl = dsl;
  }

  @BeforeEach
  void setUp() {
    dsl.deleteFrom(table(name("translations_boon"))).execute();
    dsl.deleteFrom(table(name("translations_tags"))).execute();
    dsl.deleteFrom(table(name("translations_category"))).execute();
    dsl.deleteFrom(table(name("translations_info"))).execute();
    dsl.deleteFrom(table(name("refresh_tokens"))).execute();
    dsl.deleteFrom(table(name("user_permission"))).execute();
    dsl.deleteFrom(table(name("user_data_security"))).execute();
    dsl.deleteFrom(table(name("users"))).execute();
    dsl.deleteFrom(table(name("index_event"))).execute();
    dsl.deleteFrom(table(name("index_boon"))).execute();
    dsl.deleteFrom(table(name("index_tag"))).execute();
    dsl.deleteFrom(table(name("index_category"))).execute();
    dsl.deleteFrom(table(name("index_info"))).execute();
    dsl.deleteFrom(table(name("index_language"))).where(field(name("id")).ne("EN")).execute();
    dsl.deleteFrom(table(name("index_language"))).where(field(name("id")).eq("EN")).execute();

    dsl.insertInto(table(name("index_language")))
        .columns(field(name("id")), field(name("name")))
        .values("EN", "English")
        .execute();
  }

  @Test
  void adminCanCrudInfoCategoryAndTagIndexes() {
    registerBootstrapAdmin();
    String accessToken = loginAndGetAccessToken("bootstrap_admin", ADMIN_PASSWORD);

    String categoryId =
        given()
            .auth()
            .oauth2(accessToken)
            .contentType(ContentType.JSON)
            .body("{\"name\":\"admin_idx_category\",\"viewOrder\":4}")
            .when()
            .post("/api/admin/index/categories")
            .then()
            .statusCode(201)
            .body("id", notNullValue())
            .body("name", equalTo("admin_idx_category"))
            .body("menu", equalTo(true))
            .body("viewOrder", equalTo(4))
            .extract()
            .path("id");

    String infoId =
        given()
            .auth()
            .oauth2(accessToken)
            .contentType(ContentType.JSON)
            .body("{\"name\":\"admin_idx_info\"}")
            .when()
            .post("/api/admin/index/info-types")
            .then()
            .statusCode(201)
            .body("name", equalTo("admin_idx_info"))
            .extract()
            .path("id");

    String tagId =
        given()
            .auth()
            .oauth2(accessToken)
            .contentType(ContentType.JSON)
            .body(
                """
                {
                  "name": "admin_idx_tag",
                  "categoryId": "%s",
                  "rankPoints": 3
                }
                """
                    .formatted(categoryId))
            .when()
            .post("/api/admin/index/tags")
            .then()
            .statusCode(201)
            .body("name", equalTo("admin_idx_tag"))
            .body("categoryId", equalTo(categoryId))
            .body("rankPoints", equalTo(3))
            .extract()
            .path("id");

    given()
        .auth()
        .oauth2(accessToken)
        .when()
        .get("/api/admin/index/info-types/{id}", infoId)
        .then()
        .statusCode(200)
        .body("id", equalTo(infoId));

    given()
        .auth()
        .oauth2(accessToken)
        .contentType(ContentType.JSON)
        .body(
            """
            {
              "name": "admin_idx_tag_updated",
              "categoryId": "%s",
              "rankPoints": 7
            }
            """
                .formatted(categoryId))
        .when()
        .put("/api/admin/index/tags/{id}", tagId)
        .then()
        .statusCode(200)
        .body("name", equalTo("admin_idx_tag_updated"))
        .body("rankPoints", equalTo(7));

    given()
        .auth()
        .oauth2(accessToken)
        .contentType(ContentType.JSON)
        .body("{\"name\":\"admin_idx_category\",\"menu\":true,\"viewOrder\":2}")
        .when()
        .put("/api/admin/index/categories/{id}", categoryId)
        .then()
        .statusCode(200)
        .body("viewOrder", equalTo(2));

    given()
        .auth()
        .oauth2(accessToken)
        .when()
        .get("/api/admin/index/categories")
        .then()
        .statusCode(200)
        .body("name", hasItem("admin_idx_category"))
        .body("find { it.id == '%s' }.menu".formatted(categoryId), equalTo(true))
        .body("find { it.id == '%s' }.viewOrder".formatted(categoryId), equalTo(2));

    given()
        .auth()
        .oauth2(accessToken)
        .when()
        .delete("/api/admin/index/tags/{id}", tagId)
        .then()
        .statusCode(204);
    given()
        .auth()
        .oauth2(accessToken)
        .when()
        .delete("/api/admin/index/info-types/{id}", infoId)
        .then()
        .statusCode(204);
    given()
        .auth()
        .oauth2(accessToken)
        .when()
        .delete("/api/admin/index/categories/{id}", categoryId)
        .then()
        .statusCode(204);
  }

  @Test
  void adminCanReorderInfoTypesAndNormalizeLegacyDuplicateOrderValues() {
    registerBootstrapAdmin();
    String accessToken = loginAndGetAccessToken("bootstrap_admin", ADMIN_PASSWORD);

    String firstInfoId = insertIndexInfo("alpha_info", 7, false).toString();
    String secondInfoId = insertIndexInfo("beta_info", 7, true).toString();
    String thirdInfoId = insertIndexInfo("gamma_info", 11, false).toString();

    given()
        .auth()
        .oauth2(accessToken)
        .contentType(ContentType.JSON)
        .body("{\"ids\":[\"%s\",\"%s\",\"%s\"]}".formatted(thirdInfoId, firstInfoId, secondInfoId))
        .when()
        .put("/api/admin/index/info-types/reorder")
        .then()
        .statusCode(200)
        .body("", hasSize(3))
        .body("[0].id", equalTo(thirdInfoId))
        .body("[0].viewOrder", equalTo(1))
        .body("[1].id", equalTo(firstInfoId))
        .body("[1].viewOrder", equalTo(2))
        .body("[2].id", equalTo(secondInfoId))
        .body("[2].viewOrder", equalTo(3));

    given()
        .auth()
        .oauth2(accessToken)
        .contentType(ContentType.JSON)
        .body("{\"name\":\"delta_info\"}")
        .when()
        .post("/api/admin/index/info-types")
        .then()
        .statusCode(201)
        .body("viewOrder", equalTo(4));
  }

  @Test
  void adminCanReorderCategoriesAndNormalizeLegacyDuplicateOrderValues() {
    registerBootstrapAdmin();
    String accessToken = loginAndGetAccessToken("bootstrap_admin", ADMIN_PASSWORD);

    String firstCategoryId = insertIndexCategory("alpha_category", 4, true).toString();
    String secondCategoryId = insertIndexCategory("beta_category", 4, true).toString();
    String thirdCategoryId = insertIndexCategory("gamma_category", 9, false).toString();

    given()
        .auth()
        .oauth2(accessToken)
        .contentType(ContentType.JSON)
        .body(
            "{\"ids\":[\"%s\",\"%s\",\"%s\"]}"
                .formatted(secondCategoryId, thirdCategoryId, firstCategoryId))
        .when()
        .put("/api/admin/index/categories/reorder")
        .then()
        .statusCode(200)
        .body("", hasSize(3))
        .body("[0].id", equalTo(secondCategoryId))
        .body("[0].viewOrder", equalTo(1))
        .body("[1].id", equalTo(thirdCategoryId))
        .body("[1].viewOrder", equalTo(2))
        .body("[2].id", equalTo(firstCategoryId))
        .body("[2].viewOrder", equalTo(3));

    given()
        .auth()
        .oauth2(accessToken)
        .contentType(ContentType.JSON)
        .body("{\"name\":\"delta_category\"}")
        .when()
        .post("/api/admin/index/categories")
        .then()
        .statusCode(201)
        .body("viewOrder", equalTo(4));
  }

  @Test
  void adminCanUploadBadgeForTagIndex() throws Exception {
    registerBootstrapAdmin();
    String accessToken = loginAndGetAccessToken("bootstrap_admin", ADMIN_PASSWORD);

    String categoryId =
        given()
            .auth()
            .oauth2(accessToken)
            .contentType(ContentType.JSON)
            .body("{\"name\":\"badge_category\"}")
            .when()
            .post("/api/admin/index/categories")
            .then()
            .statusCode(201)
            .extract()
            .path("id");

    Path badgeFile = Files.createTempFile("badge-upload", ".png");
    Files.writeString(badgeFile, "png-test-content");

    String generatedFilename =
        given()
            .auth()
            .oauth2(accessToken)
            .multiPart("name", "badge_tag")
            .multiPart("categoryId", categoryId)
            .multiPart("rankPoints", "5")
            .multiPart("badgeFile", badgeFile.toFile(), "image/png")
            .when()
            .post("/api/admin/index/tags")
            .then()
            .statusCode(201)
            .body("name", equalTo("badge_tag"))
            .body("categoryId", equalTo(categoryId))
            .body("badgeFilename", notNullValue())
            .extract()
            .path("badgeFilename");

    Path storedBadge = PostgresTestResource.activeBadgeDirectory().resolve(generatedFilename);
    org.junit.jupiter.api.Assertions.assertTrue(Files.exists(storedBadge));
    org.junit.jupiter.api.Assertions.assertTrue(generatedFilename.endsWith(".png"));
  }

  @Test
  void adminCanUpdateTagBadgeWithMultipart() throws Exception {
    registerBootstrapAdmin();
    String accessToken = loginAndGetAccessToken("bootstrap_admin", ADMIN_PASSWORD);

    String categoryId =
        given()
            .auth()
            .oauth2(accessToken)
            .contentType(ContentType.JSON)
            .body("{\"name\":\"badge_update_category\"}")
            .when()
            .post("/api/admin/index/categories")
            .then()
            .statusCode(201)
            .extract()
            .path("id");

    String tagId =
        given()
            .auth()
            .oauth2(accessToken)
            .contentType(ContentType.JSON)
            .body(
                """
                {
                  "name": "badge_update_tag",
                  "categoryId": "%s",
                  "rankPoints": 1
                }
                """
                    .formatted(categoryId))
            .when()
            .post("/api/admin/index/tags")
            .then()
            .statusCode(201)
            .extract()
            .path("id");

    Path badgeFile = Files.createTempFile("badge-update", ".png");
    Files.writeString(badgeFile, "png-update-content");

    String generatedFilename =
        given()
            .auth()
            .oauth2(accessToken)
            .multiPart("name", "badge_update_tag")
            .multiPart("badgeFilename", "ignored.png")
            .multiPart("categoryId", categoryId)
            .multiPart("rankPoints", "1")
            .multiPart("badgeFile", badgeFile.toFile(), "image/png")
            .when()
            .put("/api/admin/index/tags/{id}", tagId)
            .then()
            .statusCode(200)
            .body("badgeFilename", notNullValue())
            .extract()
            .path("badgeFilename");

    org.junit.jupiter.api.Assertions.assertTrue(
        Files.exists(PostgresTestResource.activeBadgeDirectory().resolve(generatedFilename)));
  }

  private UUID insertIndexInfo(String nameValue, int viewOrder, boolean baseInfo) {
    UUID id = UUID.randomUUID();
    dsl.insertInto(table(name("index_info")))
        .columns(
            field(name("id")),
            field(name("name")),
            field(name("index_data_security_id")),
            field(name("view_order")),
            field(name("base_info")))
        .values(id, nameValue, null, viewOrder, baseInfo)
        .execute();
    return id;
  }

  private UUID insertIndexCategory(String nameValue, int viewOrder, boolean menu) {
    UUID id = UUID.randomUUID();
    dsl.insertInto(table(name("index_category")))
        .columns(
            field(name("id")),
            field(name("name")),
            field(name("index_data_security_id")),
            field(name("view_order")),
            field(name("menu")))
        .values(id, nameValue, null, viewOrder, menu)
        .execute();
    dsl.insertInto(table(name("translations_category")))
        .columns(
            field(name("text_id")),
            field(name("index_id")),
            field(name("language_id")),
            field(name("input")))
        .values(UUID.randomUUID(), id, "EN", nameValue)
        .execute();
    return id;
  }

  @Test
  void adminCanCrudEventAndBoonIndexes() {
    registerBootstrapAdmin();
    String accessToken = loginAndGetAccessToken("bootstrap_admin", ADMIN_PASSWORD);

    String boonId =
        given()
            .auth()
            .oauth2(accessToken)
            .contentType(ContentType.JSON)
            .body("{\"name\":\"admin_boon\",\"size\":2}")
            .when()
            .post("/api/admin/index/boon-types")
            .then()
            .statusCode(201)
            .body("name", equalTo("admin_boon"))
            .body("size", equalTo(2))
            .extract()
            .path("id");

    String eventId =
        given()
            .auth()
            .oauth2(accessToken)
            .contentType(ContentType.JSON)
            .body("{\"name\":\"admin_event\",\"defaultAddress\":\"Elysium\",\"xp\":5}")
            .when()
            .post("/api/admin/index/event-templates")
            .then()
            .statusCode(201)
            .body("name", equalTo("admin_event"))
            .body("defaultAddress", equalTo("Elysium"))
            .body("xp", equalTo(5))
            .extract()
            .path("id");

    given()
        .auth()
        .oauth2(accessToken)
        .contentType(ContentType.JSON)
        .body("{\"name\":\"admin_boon_major\",\"size\":4}")
        .when()
        .put("/api/admin/index/boon-types/{id}", boonId)
        .then()
        .statusCode(200)
        .body("name", equalTo("admin_boon_major"))
        .body("size", equalTo(4));

    given()
        .auth()
        .oauth2(accessToken)
        .contentType(ContentType.JSON)
        .body("{\"name\":\"admin_event_updated\",\"defaultAddress\":\"Praxis Hall\",\"xp\":8}")
        .when()
        .put("/api/admin/index/event-templates/{id}", eventId)
        .then()
        .statusCode(200)
        .body("name", equalTo("admin_event_updated"))
        .body("xp", equalTo(8));

    given()
        .auth()
        .oauth2(accessToken)
        .when()
        .delete("/api/admin/index/boon-types/{id}", boonId)
        .then()
        .statusCode(204);
    given()
        .auth()
        .oauth2(accessToken)
        .when()
        .delete("/api/admin/index/event-templates/{id}", eventId)
        .then()
        .statusCode(204);
  }

  @Test
  void boonTypesAppearInTranslationManagement() {
    registerBootstrapAdmin();
    String accessToken = loginAndGetAccessToken("bootstrap_admin", ADMIN_PASSWORD);

    String boonId =
        given()
            .auth()
            .oauth2(accessToken)
            .contentType(ContentType.JSON)
            .body("{\"name\":\"translation_boon\",\"size\":2}")
            .when()
            .post("/api/admin/index/boon-types")
            .then()
            .statusCode(201)
            .extract()
            .path("id");

    given()
        .auth()
        .oauth2(accessToken)
        .when()
        .get("/api/admin/translations")
        .then()
        .statusCode(200)
        .body(
            "find { it.sourceType == 'boon' && it.sourceId == '%s' }.systemName".formatted(boonId),
            equalTo("translation_boon"))
        .body(
            "find { it.sourceType == 'boon' && it.sourceId == '%s' }.translations.EN"
                .formatted(boonId),
            equalTo("translation_boon"));
  }

  @Test
  void adminCanCrudLanguages() {
    registerBootstrapAdmin();
    String accessToken = loginAndGetAccessToken("bootstrap_admin", ADMIN_PASSWORD);

    given()
        .auth()
        .oauth2(accessToken)
        .contentType(ContentType.JSON)
        .body("{\"id\":\"NL\",\"name\":\"Nederlands\"}")
        .when()
        .post("/api/admin/index/languages")
        .then()
        .statusCode(201)
        .body("id", equalTo("NL"))
        .body("name", equalTo("Nederlands"));

    given()
        .auth()
        .oauth2(accessToken)
        .contentType(ContentType.JSON)
        .body("{\"name\":\"Dutch\"}")
        .when()
        .put("/api/admin/index/languages/{languageId}", "NL")
        .then()
        .statusCode(200)
        .body("id", equalTo("NL"))
        .body("name", equalTo("Dutch"));

    given()
        .auth()
        .oauth2(accessToken)
        .when()
        .get("/api/admin/index/languages")
        .then()
        .statusCode(200)
        .body("id", hasItem("NL"));

    given()
        .auth()
        .oauth2(accessToken)
        .when()
        .delete("/api/admin/index/languages/{languageId}", "NL")
        .then()
        .statusCode(204);
  }

  private void registerBootstrapAdmin() {
    given()
        .contentType(ContentType.JSON)
        .body(
            "{\"username\":\"bootstrap_admin\",\"password\":\""
                + ADMIN_PASSWORD
                + "\",\"displayName\":\"Bootstrap\"}")
        .when()
        .post("/api/users")
        .then()
        .statusCode(201);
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
