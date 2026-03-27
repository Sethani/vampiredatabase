package nl.sol.vampiredatabase.api;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.name;
import static org.jooq.impl.DSL.table;

import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Set;
import java.util.UUID;
import nl.sol.vampiredatabase.auth.model.AuthenticatedUser;
import nl.sol.vampiredatabase.auth.service.PasswordService;
import nl.sol.vampiredatabase.boon.model.BoonWriteRequest;
import nl.sol.vampiredatabase.boon.service.BoonService;
import nl.sol.vampiredatabase.person.model.PersonWriteRequest;
import nl.sol.vampiredatabase.person.service.PersonService;
import nl.sol.vampiredatabase.testing.PostgresTestResource;
import org.jooq.DSLContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

@QuarkusTest
@QuarkusTestResource(PostgresTestResource.class)
class BoonResourceTest {

  private final DSLContext dsl;
  private final PasswordService passwordService;
  private final BoonService boonService;
  private final PersonService personService;

  BoonResourceTest(
      DSLContext dsl,
      PasswordService passwordService,
      BoonService boonService,
      PersonService personService) {
    this.dsl = dsl;
    this.passwordService = passwordService;
    this.boonService = boonService;
    this.personService = personService;
  }

  @BeforeEach
  void setUp() {
    dsl.deleteFrom(table(name("boon"))).execute();
    dsl.deleteFrom(table(name("metadata"))).execute();
    dsl.deleteFrom(table(name("change_set"))).execute();
    dsl.deleteFrom(table(name("rollback_group_target"))).execute();
    dsl.deleteFrom(table(name("rollback_group"))).execute();
    dsl.deleteFrom(table(name("history_group"))).execute();
    dsl.deleteFrom(table(name("translations_boon"))).execute();
    dsl.deleteFrom(table(name("translations_info"))).execute();
    dsl.deleteFrom(table(name("translations_tags"))).execute();
    dsl.deleteFrom(table(name("translations_category"))).execute();
    dsl.deleteFrom(table(name("translations_site_elements"))).execute();
    dsl.deleteFrom(table(name("user_permission"))).execute();
    dsl.deleteFrom(table(name("user_data_security"))).execute();
    dsl.deleteFrom(table(name("users"))).execute();
    dsl.deleteFrom(table(name("person"))).execute();
    dsl.deleteFrom(table(name("index_boon"))).execute();
    dsl.deleteFrom(table(name("index_language"))).execute();
    dsl.insertInto(table(name("index_language")))
        .columns(field(name("id")), field(name("name")))
        .values("EN", "English")
        .execute();
  }

  @Test
  void visibleBoonsEndpointSupportsPaginationAndServerSideSorting() {
    UUID keeperUserId = UUID.randomUUID();
    insertUser(keeperUserId, "boon-keeper", "secret123", null, Set.of("Keeper"), Set.of());

    AuthenticatedUser keeperActor =
        new AuthenticatedUser(
            keeperUserId, "boon-keeper", "boon-keeper", "EN", null, "business", true, Set.of("Keeper"));
    UUID debtorId = personService.create(keeperActor, new PersonWriteRequest(null, false)).entityId();
    UUID creditorId = personService.create(keeperActor, new PersonWriteRequest(null, false)).entityId();
    UUID majorId = insertIndexBoon("Major", (short) 3);
    UUID minorId = insertIndexBoon("Minor", (short) 1);
    UUID trivialId = insertIndexBoon("Trivial", (short) 0);

    UUID fulfilledBoonId =
        boonService.create(
                keeperActor,
                new BoonWriteRequest(
                    debtorId,
                    creditorId,
                    minorId,
                    at(2026, 3, 24),
                    at(2026, 3, 26),
                    null,
                    false))
            .entityId();
    UUID mediumOpenBoonId =
        boonService.create(
                keeperActor,
                new BoonWriteRequest(
                    debtorId,
                    creditorId,
                    minorId,
                    at(2026, 3, 25),
                    null,
                    null,
                    false))
            .entityId();
    UUID largestOpenBoonId =
        boonService.create(
                keeperActor,
                new BoonWriteRequest(
                    debtorId,
                    creditorId,
                    majorId,
                    at(2026, 3, 26),
                    null,
                    null,
                    false))
            .entityId();
    UUID smallestOpenBoonId =
        boonService.create(
                keeperActor,
                new BoonWriteRequest(
                    debtorId,
                    creditorId,
                    trivialId,
                    at(2026, 3, 27),
                    null,
                    null,
                    false))
            .entityId();

    UUID viewerUserId = UUID.randomUUID();
    insertUser(viewerUserId, "viewer", "secret123", null, Set.of(), Set.of());
    String accessToken = loginAndGetAccessToken("viewer", "secret123");

    given()
        .auth()
        .oauth2(accessToken)
        .accept(ContentType.JSON)
        .queryParam("page", 0)
        .queryParam("size", 2)
        .queryParam("sort", "open-size-date")
        .when()
        .get("/api/boon")
        .then()
        .statusCode(200)
        .body("page", equalTo(0))
        .body("size", equalTo(2))
        .body("totalElements", equalTo(4))
        .body("totalPages", equalTo(2))
        .body("content", hasSize(2))
        .body("content[0].boon.entityId", equalTo(largestOpenBoonId.toString()))
        .body("content[1].boon.entityId", equalTo(mediumOpenBoonId.toString()));

    given()
        .auth()
        .oauth2(accessToken)
        .accept(ContentType.JSON)
        .queryParam("page", 1)
        .queryParam("size", 2)
        .queryParam("sort", "open-size-date")
        .when()
        .get("/api/boon")
        .then()
        .statusCode(200)
        .body("content", hasSize(2))
        .body("content[0].boon.entityId", equalTo(smallestOpenBoonId.toString()))
        .body("content[1].boon.entityId", equalTo(fulfilledBoonId.toString()));
  }

  @Test
  void boonApisUseTranslatedBoonTypeNamesForUserLanguage() {
    UUID keeperUserId = UUID.randomUUID();
    insertUser(keeperUserId, "boon-keeper", "secret123", null, Set.of("Keeper"), Set.of());

    AuthenticatedUser keeperActor =
        new AuthenticatedUser(
            keeperUserId, "boon-keeper", "boon-keeper", "EN", null, "business", true, Set.of("Keeper"));
    UUID debtorId = personService.create(keeperActor, new PersonWriteRequest(null, false)).entityId();
    UUID creditorId = personService.create(keeperActor, new PersonWriteRequest(null, false)).entityId();
    UUID majorId = insertIndexBoon("Major", (short) 3);

    dsl.insertInto(table(name("index_language")))
        .columns(field(name("id")), field(name("name")))
        .values("NL", "Nederlands")
        .execute();
    dsl.insertInto(table(name("translations_boon")))
        .columns(
            field(name("text_id")),
            field(name("index_id")),
            field(name("language_id")),
            field(name("input")))
        .values(UUID.randomUUID(), majorId, "NL", "Zware gunst")
        .execute();

    boonService.create(
        keeperActor,
        new BoonWriteRequest(
            debtorId,
            creditorId,
            majorId,
            at(2026, 3, 26),
            null,
            null,
            false));

    UUID viewerUserId = UUID.randomUUID();
    insertUser(viewerUserId, "viewer", "secret123", null, Set.of(), Set.of(), "NL");
    String accessToken = loginAndGetAccessToken("viewer", "secret123");

    given()
        .auth()
        .oauth2(accessToken)
        .accept(ContentType.JSON)
        .when()
        .get("/api/boon")
        .then()
        .statusCode(200)
        .body("[0].indexBoon.name", equalTo("Zware gunst"));

    given()
        .auth()
        .oauth2(accessToken)
        .accept(ContentType.JSON)
        .when()
        .get("/api/references/boon-types")
        .then()
        .statusCode(200)
        .body("find { it.id == '%s' }.displayName".formatted(majorId), equalTo("Zware gunst"));
  }

  private OffsetDateTime at(int year, int month, int day) {
    return OffsetDateTime.of(year, month, day, 12, 0, 0, 0, ZoneOffset.UTC);
  }

  private void insertUser(
      UUID userId,
      String username,
      String password,
      UUID personEntityId,
      Set<String> permissions,
      Set<UUID> dataSecurityIds) {
    insertUser(userId, username, password, personEntityId, permissions, dataSecurityIds, "EN");
  }

  private void insertUser(
      UUID userId,
      String username,
      String password,
      UUID personEntityId,
      Set<String> permissions,
      Set<UUID> dataSecurityIds,
      String languageId) {
    dsl.insertInto(table(name("users")))
        .columns(
            field(name("id")),
            field(name("username")),
            field(name("display_name")),
            field(name("password_hash")),
            field(name("language_id")),
            field(name("person_entity_id")),
            field(name("active")))
        .values(userId, username, username, passwordService.hash(password), languageId, personEntityId, true)
        .execute();

    for (String permission : permissions) {
      UUID permissionId =
          dsl.select(field(name("id"), UUID.class))
              .from(table(name("index_user_permission")))
              .where(field(name("name")).eq(permission))
              .fetchOne(field(name("id"), UUID.class));
      if (permissionId == null) {
        permissionId = UUID.randomUUID();
        dsl.insertInto(table(name("index_user_permission")))
            .columns(field(name("id")), field(name("name")))
            .values(permissionId, permission)
            .execute();
      }

      dsl.insertInto(table(name("user_permission")))
          .columns(field(name("id")), field(name("user_id")), field(name("index_user_permission_id")))
          .values(UUID.randomUUID(), userId, permissionId)
          .execute();
    }

    for (UUID dataSecurityId : dataSecurityIds) {
      dsl.insertInto(table(name("user_data_security")))
          .columns(field(name("id")), field(name("user_id")), field(name("index_data_security_id")))
          .values(UUID.randomUUID(), userId, dataSecurityId)
          .execute();
    }
  }

  private UUID insertIndexBoon(String nameValue, short size) {
    UUID id = UUID.randomUUID();
    dsl.insertInto(table(name("index_boon")))
        .columns(field(name("id")), field(name("name")), field(name("size")))
        .values(id, nameValue, size)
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
