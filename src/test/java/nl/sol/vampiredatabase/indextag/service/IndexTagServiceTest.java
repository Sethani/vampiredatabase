package nl.sol.vampiredatabase.indextag.service;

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
import nl.sol.vampiredatabase.indextag.model.IndexTagDefinition;
import nl.sol.vampiredatabase.indextag.model.IndexTagWriteRequest;
import nl.sol.vampiredatabase.testing.PostgresTestResource;
import org.jooq.DSLContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

@QuarkusTest
@QuarkusTestResource(PostgresTestResource.class)
class IndexTagServiceTest {

  private final DSLContext dsl;
  private final IndexTagService service;

  IndexTagServiceTest(DSLContext dsl, IndexTagService service) {
    this.dsl = dsl;
    this.service = service;
  }

  @BeforeEach
  void setUp() {
    dsl.deleteFrom(table(name("translations_tags"))).execute();
    dsl.deleteFrom(table(name("metadata"))).execute();
    dsl.deleteFrom(table(name("change_set"))).execute();
    dsl.deleteFrom(table(name("rollback_group_target"))).execute();
    dsl.deleteFrom(table(name("rollback_group"))).execute();
    dsl.deleteFrom(table(name("history_group"))).execute();
    dsl.deleteFrom(table(name("user_data_security"))).execute();
    dsl.deleteFrom(table(name("users"))).execute();
    dsl.deleteFrom(table(name("index_tag")))
        .where(field(name("name")).like("tag_test_%"))
        .execute();
    dsl.deleteFrom(table(name("index_category")))
        .where(field(name("name")).like("tag_test_%"))
        .execute();
    dsl.deleteFrom(table(name("index_data_security")))
        .where(field(name("name")).like("tag_test_%"))
        .execute();
    dsl.deleteFrom(table(name("index_language"))).where(field(name("id")).eq("FR")).execute();
  }

  @Test
  void createUpdateDeleteAndTranslationsWorkForIndexTag() {
    UUID securityTagId = insertSecurityTag("tag_test_private");
    UUID categoryId = insertCategory("tag_test_category");

    IndexTagDefinition created =
        service.create(
            new IndexTagWriteRequest(
                "tag_test_prince", null, null, null, null, categoryId, securityTagId, (short) 4));

    assertNotNull(created.id());
    assertEquals("tag_test_prince", created.name());
    assertEquals(
        "tag_test_prince",
        dsl.select(field(name("input"), String.class))
            .from(table(name("translations_tags")))
            .where(field(name("index_id")).eq(created.id()))
            .and(field(name("language_id")).eq("EN"))
            .fetchSingle(field(name("input"), String.class)));

    dsl.insertInto(table(name("index_language")))
        .columns(field(name("id")), field(name("name")))
        .values("FR", "Francais")
        .execute();
    dsl.insertInto(table(name("translations_tags")))
        .columns(
            field(name("text_id")),
            field(name("index_id")),
            field(name("language_id")),
            field(name("input")))
        .values(UUID.randomUUID(), created.id(), "FR", "tag_test_prince_fr")
        .execute();

    AuthenticatedUser frenchActor = insertUser("allowed", "FR", Set.of(securityTagId), Set.of());
    assertEquals(
        "tag_test_prince_fr",
        service.listVisibleReferences(frenchActor).stream()
            .filter(reference -> reference.id().equals(created.id()))
            .findFirst()
            .orElseThrow()
            .displayName());

    IndexTagDefinition updated =
        service.update(
            created.id(),
            new IndexTagWriteRequest(
                "tag_test_sheriff", null, null, null, null, categoryId, null, (short) 6));

    assertEquals(created.id(), updated.id());
    assertEquals("tag_test_sheriff", updated.name());
    assertEquals(
        "tag_test_sheriff",
        dsl.select(field(name("input"), String.class))
            .from(table(name("translations_tags")))
            .where(field(name("index_id")).eq(created.id()))
            .and(field(name("language_id")).eq("EN"))
            .fetchSingle(field(name("input"), String.class)));

    service.delete(created.id());

    assertThrows(NoSuchElementException.class, () -> service.getById(created.id()));
  }

  @Test
  void visibleListAppliesTagSecurity() {
    UUID privateTagId = insertSecurityTag("tag_test_private");
    UUID categoryId = insertCategory("tag_test_security_category");
    IndexTagDefinition restricted =
        service.create(
            new IndexTagWriteRequest(
                "tag_test_private", null, null, null, null, categoryId, privateTagId, (short) 0));
    IndexTagDefinition open =
        service.create(
            new IndexTagWriteRequest(
                "tag_test_public", null, null, null, null, categoryId, null, (short) 0));

    AuthenticatedUser allowed =
        insertUser("allowed_security", "EN", Set.of(privateTagId), Set.of());
    AuthenticatedUser denied = insertUser("denied_security", "EN", Set.of(), Set.of());

    assertTrue(
        service.listVisible(allowed).stream()
            .map(IndexTagDefinition::id)
            .toList()
            .contains(restricted.id()));
    assertTrue(
        service.listVisible(allowed).stream()
            .map(IndexTagDefinition::id)
            .toList()
            .contains(open.id()));
    assertFalse(
        service.listVisible(denied).stream()
            .map(IndexTagDefinition::id)
            .toList()
            .contains(restricted.id()));
    assertTrue(
        service.listVisible(denied).stream()
            .map(IndexTagDefinition::id)
            .toList()
            .contains(open.id()));
    assertThrows(SecurityException.class, () -> service.getVisibleById(denied, restricted.id()));
  }

  private UUID insertCategory(String baseName) {
    UUID categoryId = UUID.randomUUID();
    dsl.insertInto(table(name("index_category")))
        .columns(field(name("id")), field(name("name")))
        .values(categoryId, baseName + "_" + categoryId)
        .execute();
    return categoryId;
  }

  private UUID insertSecurityTag(String securityName) {
    UUID securityTagId = UUID.randomUUID();
    dsl.insertInto(table(name("index_data_security")))
        .columns(field(name("id")), field(name("name")))
        .values(securityTagId, securityName)
        .execute();
    return securityTagId;
  }

  private AuthenticatedUser insertUser(
      String username, String languageId, Set<UUID> grantedSecurityTags, Set<String> roles) {
    UUID userId = UUID.randomUUID();

    dsl.insertInto(table(name("users")))
        .columns(
            field(name("id")),
            field(name("username")),
            field(name("display_name")),
            field(name("language_id")),
            field(name("password_hash")),
            field(name("active")))
        .values(userId, username, username, languageId, "hashed", true)
        .execute();

    for (UUID grantedSecurityTag : grantedSecurityTags) {
      dsl.insertInto(table(name("user_data_security")))
          .columns(field(name("id")), field(name("user_id")), field(name("index_data_security_id")))
          .values(UUID.randomUUID(), userId, grantedSecurityTag)
          .execute();
    }

    return new AuthenticatedUser(userId, username, username, languageId, roles);
  }
}
