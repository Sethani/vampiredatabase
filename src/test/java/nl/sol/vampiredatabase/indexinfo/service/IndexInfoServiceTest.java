package nl.sol.vampiredatabase.indexinfo.service;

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
import java.time.OffsetDateTime;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.UUID;
import nl.sol.vampiredatabase.auth.model.AuthenticatedUser;
import nl.sol.vampiredatabase.indexinfo.model.IndexInfo;
import nl.sol.vampiredatabase.indexinfo.model.IndexInfoWriteRequest;
import nl.sol.vampiredatabase.testing.PostgresTestResource;
import org.jooq.DSLContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

@QuarkusTest
@QuarkusTestResource(PostgresTestResource.class)
class IndexInfoServiceTest {

  private final DSLContext dsl;
  private final IndexInfoService service;

  IndexInfoServiceTest(DSLContext dsl, IndexInfoService service) {
    this.dsl = dsl;
    this.service = service;
  }

  @BeforeEach
  void setUp() {
    dsl.deleteFrom(table(name("metadata"))).execute();
    dsl.deleteFrom(table(name("event_participant"))).execute();
    dsl.deleteFrom(table(name("tag"))).execute();
    dsl.deleteFrom(table(name("info"))).execute();
    dsl.deleteFrom(table(name("event"))).execute();
    dsl.deleteFrom(table(name("user_data_security"))).execute();
    dsl.deleteFrom(table(name("users"))).execute();
    dsl.deleteFrom(table(name("person"))).execute();
    dsl.deleteFrom(table(name("index_info"))).where(field(name("name")).like("test_%")).execute();
    dsl.deleteFrom(table(name("index_data_security")))
        .where(field(name("name")).like("test_security_%"))
        .execute();
  }

  @Test
  void createUpdateAndDeleteWorkForIndexInfo() {
    UUID securityTagId = insertSecurityTag("test_security_private");

    IndexInfo created =
        service.create(new IndexInfoWriteRequest("test_secret_name", securityTagId));

    assertNotNull(created.id());
    assertEquals("test_secret_name", created.name());
    assertEquals(securityTagId, created.indexDataSecurityId());

    IndexInfo updated =
        service.update(created.id(), new IndexInfoWriteRequest("test_public_name", null));

    assertEquals(created.id(), updated.id());
    assertEquals("test_public_name", updated.name());
    assertEquals(null, updated.indexDataSecurityId());

    service.delete(created.id());

    assertThrows(NoSuchElementException.class, () -> service.getById(created.id()));
  }

  @Test
  void visibleListAppliesIndexSecurity() {
    UUID privateTagId = insertSecurityTag("test_security_private");
    IndexInfo restricted =
        service.create(new IndexInfoWriteRequest("test_private_info", privateTagId));
    IndexInfo open = service.create(new IndexInfoWriteRequest("test_open_info", null));

    AuthenticatedUser allowed = insertUser("allowed", Set.of(privateTagId), Set.of());
    AuthenticatedUser denied = insertUser("denied", Set.of(), Set.of());

    assertTrue(
        service.listVisible(allowed).stream()
            .map(IndexInfo::id)
            .toList()
            .contains(restricted.id()));
    assertTrue(
        service.listVisible(allowed).stream().map(IndexInfo::id).toList().contains(open.id()));
    assertFalse(
        service.listVisible(denied).stream().map(IndexInfo::id).toList().contains(restricted.id()));
    assertTrue(
        service.listVisible(denied).stream().map(IndexInfo::id).toList().contains(open.id()));
    assertThrows(SecurityException.class, () -> service.getVisibleById(denied, restricted.id()));
  }

  @Test
  void deletingIndexInfoRemovesRelatedInfoRowsAndMetadata() {
    UUID indexId = service.create(new IndexInfoWriteRequest("test_cascade_info", null)).id();
    UUID personId = insertPerson();
    UUID infoVersionId = UUID.randomUUID();
    UUID infoEntityId = UUID.randomUUID();

    dsl.insertInto(table(name("info")))
        .columns(
            field(name("id")),
            field(name("entity_id")),
            field(name("index_id")),
            field(name("value")),
            field(name("person_entity_id")),
            field(name("privacy_ind")),
            field(name("current_ind")))
        .values(infoVersionId, infoEntityId, indexId, "value", personId, false, true)
        .execute();

    dsl.insertInto(table(name("metadata")))
        .columns(
            field(name("id")),
            field(name("item_type")),
            field(name("item_id")),
            field(name("seen_from")),
            field(name("seen_until")))
        .values(
            UUID.randomUUID(),
            "info",
            infoVersionId,
            OffsetDateTime.now(),
            OffsetDateTime.parse("9999-12-31T00:00:00Z"))
        .execute();

    service.delete(indexId);

    assertEquals(0, dsl.fetchCount(table(name("info")), field(name("index_id")).eq(indexId)));
    assertEquals(
        0,
        dsl.fetchCount(
            table(name("metadata")),
            field(name("item_type")).eq("info").and(field(name("item_id")).eq(infoVersionId))));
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

  private UUID insertPerson() {
    UUID personId = UUID.randomUUID();
    dsl.insertInto(table(name("person")))
        .columns(
            field(name("id")),
            field(name("entity_id")),
            field(name("privacy_ind")),
            field(name("current_ind")))
        .values(personId, personId, false, true)
        .execute();
    return personId;
  }
}
