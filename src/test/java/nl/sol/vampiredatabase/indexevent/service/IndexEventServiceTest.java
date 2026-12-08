package nl.sol.vampiredatabase.indexevent.service;

import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.name;
import static org.jooq.impl.DSL.table;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import java.util.NoSuchElementException;
import java.util.UUID;
import nl.sol.vampiredatabase.indexevent.model.IndexEvent;
import nl.sol.vampiredatabase.indexevent.model.IndexEventWriteRequest;
import nl.sol.vampiredatabase.testing.PostgresTestResource;
import org.jooq.DSLContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

@QuarkusTest
@QuarkusTestResource(PostgresTestResource.class)
class IndexEventServiceTest {

  private final DSLContext dsl;
  private final IndexEventService service;

  IndexEventServiceTest(DSLContext dsl, IndexEventService service) {
    this.dsl = dsl;
    this.service = service;
  }

  @BeforeEach
  void setUp() {
    dsl.deleteFrom(table(name("index_event")))
        .where(field(name("name")).like("test_event_%"))
        .execute();
    dsl.deleteFrom(table(name("index_tag")))
        .where(field(name("name")).like("test_event_tag_%"))
        .execute();
    dsl.deleteFrom(table(name("index_category")))
        .where(field(name("name")).like("test_event_category_%"))
        .execute();
  }

  @Test
  void createUpdateDeleteAndReferencesWorkForIndexEvent() {
    UUID categoryId = UUID.randomUUID();
    UUID domainId = UUID.randomUUID();
    UUID hostTitleId = UUID.randomUUID();

    dsl.insertInto(table(name("index_category")))
        .columns(field(name("id")), field(name("name")))
        .values(categoryId, "test_event_category_" + categoryId)
        .execute();
    dsl.insertInto(table(name("index_tag")))
        .columns(field(name("id")), field(name("name")), field(name("category_id")))
        .values(domainId, "test_event_tag_domain_" + domainId, categoryId)
        .execute();
    dsl.insertInto(table(name("index_tag")))
        .columns(field(name("id")), field(name("name")), field(name("category_id")))
        .values(hostTitleId, "test_event_tag_host_" + hostTitleId, categoryId)
        .execute();

    IndexEvent created =
        service.create(
            new IndexEventWriteRequest(
                "test_event_court", "Domplein", domainId, hostTitleId, (short) 3));

    assertNotNull(created.id());
    assertEquals("test_event_court", created.name());
    assertEquals("Domplein", created.defaultAddress());
    assertEquals(domainId, created.defaultDomainId());
    assertEquals(hostTitleId, created.defaultHostTitleId());
    assertEquals(3, created.xp());
    assertTrue(
        service.listReferences().stream()
            .anyMatch(reference -> reference.id().equals(created.id())));

    IndexEvent updated =
        service.update(
            created.id(),
            new IndexEventWriteRequest(
                "test_event_elysium", "Neude", null, hostTitleId, (short) 5));

    assertEquals(created.id(), updated.id());
    assertEquals("test_event_elysium", updated.name());
    assertEquals("Neude", updated.defaultAddress());
    assertEquals(null, updated.defaultDomainId());
    assertEquals(hostTitleId, updated.defaultHostTitleId());
    assertEquals(5, updated.xp());

    service.delete(created.id());

    assertThrows(NoSuchElementException.class, () -> service.getById(created.id()));
  }
}
