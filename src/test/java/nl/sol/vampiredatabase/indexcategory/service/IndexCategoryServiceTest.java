package nl.sol.vampiredatabase.indexcategory.service;

import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.name;
import static org.jooq.impl.DSL.table;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.UUID;
import nl.sol.vampiredatabase.auth.model.AuthenticatedUser;
import nl.sol.vampiredatabase.indexcategory.model.IndexCategory;
import nl.sol.vampiredatabase.indexcategory.model.IndexCategoryWriteRequest;
import nl.sol.vampiredatabase.testing.PostgresTestResource;
import org.jooq.DSLContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

@QuarkusTest
@QuarkusTestResource(PostgresTestResource.class)
class IndexCategoryServiceTest {

  private final DSLContext dsl;
  private final IndexCategoryService service;

  IndexCategoryServiceTest(DSLContext dsl, IndexCategoryService service) {
    this.dsl = dsl;
    this.service = service;
  }

  @BeforeEach
  void setUp() {
    dsl.deleteFrom(table(name("tag"))).execute();
    dsl.deleteFrom(table(name("user_data_security"))).execute();
    dsl.deleteFrom(table(name("users"))).execute();
    dsl.deleteFrom(table(name("translations_category")))
        .where(field(name("input")).like("cat_test_%"))
        .execute();
    dsl.deleteFrom(table(name("index_tag")))
        .where(field(name("name")).like("cat_test_tag_%"))
        .execute();
    dsl.deleteFrom(table(name("index_category")))
        .where(field(name("name")).like("cat_test_%"))
        .execute();
    dsl.deleteFrom(table(name("index_data_security")))
        .where(field(name("name")).like("cat_test_security_%"))
        .execute();
  }

  @Test
  void createUpdateAndDeleteWorkForIndexCategory() {
    UUID securityTagId = insertSecurityTag("cat_test_security_private");

    IndexCategory created =
        service.create(new IndexCategoryWriteRequest("cat_test_secret", securityTagId, false, 3));

    assertNotNull(created.id());
    assertEquals("cat_test_secret", created.name());
    assertEquals(securityTagId, created.indexDataSecurityId());
    assertFalse(created.menu());
    assertEquals(
        "cat_test_secret",
        dsl.select(field(name("input"), String.class))
            .from(table(name("translations_category")))
            .where(field(name("index_id")).eq(created.id()))
            .and(field(name("language_id")).eq("EN"))
            .fetchSingle(field(name("input"), String.class)));

    IndexCategory updated =
        service.update(created.id(), new IndexCategoryWriteRequest("cat_test_open", null, true, 1));

    assertEquals(created.id(), updated.id());
    assertEquals("cat_test_open", updated.name());
    assertEquals(null, updated.indexDataSecurityId());
    assertTrue(updated.menu());
    assertEquals(
        "cat_test_open",
        dsl.select(field(name("input"), String.class))
            .from(table(name("translations_category")))
            .where(field(name("index_id")).eq(created.id()))
            .and(field(name("language_id")).eq("EN"))
            .fetchSingle(field(name("input"), String.class)));

    service.delete(created.id());

    assertThrows(NoSuchElementException.class, () -> service.getById(created.id()));
    assertEquals(
        0,
        dsl.fetchCount(
            table(name("translations_category")), field(name("index_id")).eq(created.id())));
  }

  @Test
  void visibleListAppliesCategorySecurity() {
    UUID privateTagId = insertSecurityTag("cat_test_security_private");
    IndexCategory restricted =
        service.create(new IndexCategoryWriteRequest("cat_test_private", privateTagId, true, 20));
    IndexCategory open =
        service.create(new IndexCategoryWriteRequest("cat_test_public", null, true, 10));

    AuthenticatedUser allowed = insertUser("allowed", Set.of(privateTagId), Set.of());
    AuthenticatedUser denied = insertUser("denied", Set.of(), Set.of());

    assertTrue(
        service.listVisible(allowed).stream()
            .map(IndexCategory::id)
            .toList()
            .contains(restricted.id()));
    assertTrue(
        service.listVisible(allowed).stream().map(IndexCategory::id).toList().contains(open.id()));
    assertFalse(
        service.listVisible(denied).stream()
            .map(IndexCategory::id)
            .toList()
            .contains(restricted.id()));
    assertTrue(
        service.listVisible(denied).stream().map(IndexCategory::id).toList().contains(open.id()));
    assertThrows(SecurityException.class, () -> service.getVisibleById(denied, restricted.id()));
  }

  @Test
  void deletingCategoryRemovesRelatedIndexTags() {
    IndexCategory category =
        service.create(new IndexCategoryWriteRequest("cat_test_delete", null, true, 5));

    dsl.insertInto(table(name("index_tag")))
        .columns(field(name("id")), field(name("name")), field(name("category_id")))
        .values(UUID.randomUUID(), "cat_test_tag_child", category.id())
        .execute();

    service.delete(category.id());

    assertEquals(
        0, dsl.fetchCount(table(name("index_tag")), field(name("category_id")).eq(category.id())));
  }

  private UUID insertSecurityTag(String securityName) {
    UUID id = UUID.randomUUID();
    dsl.insertInto(table(name("index_data_security")))
        .columns(field(name("id")), field(name("name")))
        .values(id, securityName)
        .execute();
    return id;
  }

  private AuthenticatedUser insertUser(
      String username, Set<UUID> grantedSecurityTags, Set<String> roles) {
    UUID userId = UUID.randomUUID();

    dsl.insertInto(table(name("users")))
        .columns(
            field(name("id")),
            field(name("username")),
            field(name("password_hash")),
            field(name("active")))
        .values(userId, username, "hashed", true)
        .execute();

    for (UUID grantedSecurityTag : grantedSecurityTags) {
      dsl.insertInto(table(name("user_data_security")))
          .columns(field(name("id")), field(name("user_id")), field(name("index_data_security_id")))
          .values(UUID.randomUUID(), userId, grantedSecurityTag)
          .execute();
    }

    return new AuthenticatedUser(userId, username, username, "EN", roles);
  }
}
