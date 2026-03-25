package nl.sol.vampiredatabase.indexlanguage.service;

import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.name;
import static org.jooq.impl.DSL.table;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import java.util.NoSuchElementException;
import nl.sol.vampiredatabase.indexlanguage.model.IndexLanguage;
import nl.sol.vampiredatabase.testing.PostgresTestResource;
import org.jooq.DSLContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

@QuarkusTest
@QuarkusTestResource(PostgresTestResource.class)
class IndexLanguageServiceTest {

  private final DSLContext dsl;
  private final IndexLanguageService service;

  IndexLanguageServiceTest(DSLContext dsl, IndexLanguageService service) {
    this.dsl = dsl;
    this.service = service;
  }

  @BeforeEach
  void setUp() {
    dsl.deleteFrom(table(name("translations_info"))).execute();
    dsl.deleteFrom(table(name("translations_tags"))).execute();
    dsl.deleteFrom(table(name("translations_category"))).execute();
    dsl.deleteFrom(table(name("users"))).execute();
    dsl.deleteFrom(table(name("index_language")))
        .where(field(name("id")).notIn("NL", "EN", "DE"))
        .execute();
    ensureLanguage("EN", "English");
    ensureLanguage("NL", "Nederlands");
    ensureLanguage("DE", "Deutsch");
  }

  @Test
  void listAllIncludesSeededLanguages() {
    assertTrue(service.listAll().stream().map(IndexLanguage::id).toList().contains("EN"));
    assertTrue(service.listAll().stream().map(IndexLanguage::id).toList().contains("NL"));
    assertTrue(service.listAll().stream().map(IndexLanguage::id).toList().contains("DE"));
  }

  @Test
  void createUpdateAndDeleteWorkForIndexLanguage() {
    IndexLanguage created = service.create("fr", "Francais");

    assertEquals("FR", created.id());
    assertEquals("Francais", service.getById("FR").name());

    IndexLanguage updated = service.update("fr", "Français");

    assertEquals("FR", updated.id());
    assertEquals("Français", service.getById("FR").name());

    service.delete("fr");

    assertThrows(NoSuchElementException.class, () -> service.getById("FR"));
  }

  @Test
  void invalidIdsAreRejected() {
    assertThrows(IllegalArgumentException.class, () -> service.create("eng", "English"));
    assertThrows(IllegalArgumentException.class, () -> service.update("x", "Test"));
  }

  private void ensureLanguage(String id, String name) {
    dsl.insertInto(table(name("index_language")))
        .columns(field(name("id")), field(name("name")))
        .values(id, name)
        .onConflict(field(name("id")))
        .doUpdate()
        .set(field(name("name")), name)
        .execute();
  }
}
