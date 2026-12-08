package nl.sol.vampiredatabase.info.service;

import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.name;
import static org.jooq.impl.DSL.table;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import java.time.OffsetDateTime;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.UUID;
import nl.sol.vampiredatabase.auth.model.AuthenticatedUser;
import nl.sol.vampiredatabase.info.model.InfoVersion;
import nl.sol.vampiredatabase.info.model.InfoWriteRequest;
import nl.sol.vampiredatabase.testing.PostgresTestResource;
import org.jooq.DSLContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

@QuarkusTest
@QuarkusTestResource(PostgresTestResource.class)
class InfoServiceTest {

  private static final OffsetDateTime OPEN_ENDED = OffsetDateTime.parse("9999-12-31T00:00:00Z");

  private final DSLContext dsl;
  private final InfoService infoService;

  InfoServiceTest(DSLContext dsl, InfoService infoService) {
    this.dsl = dsl;
    this.infoService = infoService;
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
    dsl.deleteFrom(table(name("index_info")))
        .where(field(name("name")).like("appearance_%"))
        .execute();
    dsl.deleteFrom(table(name("index_data_security")))
        .where(field(name("name")).like("Private_%"))
        .execute();
    ensureLanguage("EN", "English");
  }

  @Test
  void createUpdateDeleteAndHistoryWorkForInfo() throws InterruptedException {
    UUID securityTagId = insertSecurityTag("Private");
    UUID infoIndexId = insertInfoIndex("appearance", securityTagId);
    UUID personId = insertPerson();
    AuthenticatedUser actor = insertUser("keeper", Set.of(securityTagId), Set.of("Admin"));

    InfoVersion created =
        infoService.create(
            actor, new InfoWriteRequest(infoIndexId, "initial", personId, securityTagId, true));
    OffsetDateTime afterCreate = OffsetDateTime.now();

    Thread.sleep(20);

    InfoVersion updated =
        infoService.update(
            actor,
            created.entityId(),
            new InfoWriteRequest(infoIndexId, "changed", personId, securityTagId, false));
    OffsetDateTime afterUpdate = OffsetDateTime.now();

    assertNotEquals(created.id(), updated.id());
    assertFalse(isCurrentInfoVersion(created.id()));
    assertTrue(isCurrentInfoVersion(updated.id()));
    InfoVersion visibleAfterCreate =
        infoService.getVersionAt(actor, created.entityId(), afterCreate);
    InfoVersion visibleAfterUpdate =
        infoService.getVersionAt(actor, created.entityId(), afterUpdate);
    assertEquals("initial", visibleAfterCreate.value());
    assertEquals("changed", visibleAfterUpdate.value());
    assertEquals(actor.id(), visibleAfterCreate.lastEdit().userId());
    assertEquals(actor.username(), visibleAfterCreate.lastEdit().username());
    assertEquals(actor.username(), visibleAfterCreate.lastEdit().displayName());
    assertTrue(visibleAfterCreate.nextEdit().isPresent());
    assertTrue(visibleAfterCreate.isFirst());
    assertTrue(visibleAfterUpdate.nextEdit().isEmpty());
    assertFalse(visibleAfterUpdate.isFirst());
    assertEquals(
        2,
        infoService
            .listVersionsBetween(
                actor, created.entityId(), afterCreate.minusSeconds(1), afterUpdate.plusSeconds(1))
            .size());

    infoService.delete(actor, created.entityId());

    assertEquals(0, countActiveMetadata(updated.id()));
    assertThrows(
        NoSuchElementException.class, () -> infoService.getCurrent(actor, created.entityId()));
  }

  @Test
  void securityTagsAreCheckedForInfo() {
    UUID securityTagId = insertSecurityTag("Private");
    UUID infoIndexId = insertInfoIndex("appearance", securityTagId);
    UUID personId = insertPerson();
    AuthenticatedUser allowed = insertUser("allowed", Set.of(securityTagId), Set.of());
    AuthenticatedUser denied = insertUser("denied", Set.of(), Set.of());

    InfoVersion created =
        infoService.create(
            allowed, new InfoWriteRequest(infoIndexId, "secret", personId, securityTagId, false));

    assertThrows(SecurityException.class, () -> infoService.getCurrent(denied, created.entityId()));
    assertThrows(
        SecurityException.class,
        () ->
            infoService.update(
                denied,
                created.entityId(),
                new InfoWriteRequest(infoIndexId, "changed", personId, securityTagId, false)));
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

  private UUID insertSecurityTag(String securityName) {
    UUID id = UUID.randomUUID();
    dsl.insertInto(table(name("index_data_security")))
        .columns(field(name("id")), field(name("name")))
        .values(id, securityName + "_" + id)
        .execute();
    return id;
  }

  private UUID insertInfoIndex(String infoName, UUID securityTagId) {
    UUID id = UUID.randomUUID();
    dsl.insertInto(table(name("index_info")))
        .columns(field(name("id")), field(name("name")), field(name("index_data_security_id")))
        .values(id, infoName + "_" + id, securityTagId)
        .execute();
    return id;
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

  private boolean isCurrentInfoVersion(UUID versionId) {
    return Boolean.TRUE.equals(
        dsl.select(field(name("current_ind"), Boolean.class))
            .from(table(name("info")))
            .where(field(name("id"), UUID.class).eq(versionId))
            .fetchOne(field(name("current_ind"), Boolean.class)));
  }

  private int countActiveMetadata(UUID itemId) {
    return dsl.fetchCount(
        table(name("metadata")),
        field(name("item_type"))
            .eq("info")
            .and(field(name("item_id"), UUID.class).eq(itemId))
            .and(field(name("seen_until"), OffsetDateTime.class).eq(OPEN_ENDED)));
  }
}
