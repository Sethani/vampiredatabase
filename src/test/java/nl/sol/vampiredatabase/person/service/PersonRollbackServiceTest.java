package nl.sol.vampiredatabase.person.service;

import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.name;
import static org.jooq.impl.DSL.table;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import java.time.OffsetDateTime;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.UUID;
import nl.sol.vampiredatabase.auth.model.AuthenticatedUser;
import nl.sol.vampiredatabase.info.model.InfoVersion;
import nl.sol.vampiredatabase.info.model.InfoWriteRequest;
import nl.sol.vampiredatabase.info.service.InfoService;
import nl.sol.vampiredatabase.person.model.PersonVersion;
import nl.sol.vampiredatabase.person.model.PersonWriteRequest;
import nl.sol.vampiredatabase.tag.model.TagVersion;
import nl.sol.vampiredatabase.tag.model.TagWriteRequest;
import nl.sol.vampiredatabase.tag.service.TagService;
import nl.sol.vampiredatabase.testing.PostgresTestResource;
import org.jooq.DSLContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

@QuarkusTest
@QuarkusTestResource(PostgresTestResource.class)
class PersonRollbackServiceTest {

  private final DSLContext dsl;
  private final PersonService personService;
  private final InfoService infoService;
  private final TagService tagService;
  private final PersonRollbackService personRollbackService;

  PersonRollbackServiceTest(
      DSLContext dsl,
      PersonService personService,
      InfoService infoService,
      TagService tagService,
      PersonRollbackService personRollbackService) {
    this.dsl = dsl;
    this.personService = personService;
    this.infoService = infoService;
    this.tagService = tagService;
    this.personRollbackService = personRollbackService;
  }

  @BeforeEach
  void setUp() {
    dsl.deleteFrom(table(name("boon"))).execute();
    dsl.deleteFrom(table(name("metadata"))).execute();
    dsl.deleteFrom(table(name("change_set"))).execute();
    dsl.deleteFrom(table(name("rollback_group_target"))).execute();
    dsl.deleteFrom(table(name("rollback_group"))).execute();
    dsl.deleteFrom(table(name("history_group"))).execute();
    dsl.deleteFrom(table(name("event_participant"))).execute();
    dsl.deleteFrom(table(name("info"))).execute();
    dsl.deleteFrom(table(name("tag"))).execute();
    dsl.deleteFrom(table(name("event"))).execute();
    dsl.deleteFrom(table(name("user_data_security"))).execute();
    dsl.deleteFrom(table(name("users"))).execute();
    dsl.deleteFrom(table(name("person"))).execute();
  }

  @Test
  void rollbackDeletesNewerVersionsAndRestoresSnapshotAtTimestamp() throws InterruptedException {
    UUID securityTagId = insertSecurityTag("Private");
    UUID infoIndexId = insertInfoIndex("appearance", securityTagId);
    UUID tagIndexId = insertIndexTag("camarilla", insertCategory("sect"), null);
    AuthenticatedUser actor = insertUser("keeper", Set.of(securityTagId), Set.of("Admin"));

    PersonVersion person =
        personService.create(actor, new PersonWriteRequest(securityTagId, false));

    Thread.sleep(20);
    InfoVersion info =
        infoService.create(
            actor, new InfoWriteRequest(infoIndexId, "initial", person.id(), securityTagId, false));
    OffsetDateTime rollbackMoment = OffsetDateTime.now();

    Thread.sleep(20);
    TagVersion tag =
        tagService.create(
            actor,
            new TagWriteRequest(tagIndexId, person.id(), null, null, null, securityTagId, false));

    Thread.sleep(20);
    infoService.update(
        actor,
        info.entityId(),
        new InfoWriteRequest(infoIndexId, "changed", person.id(), securityTagId, false));

    personRollbackService.rollbackTo(person.entityId(), rollbackMoment);

    PersonVersion currentPerson = personService.getCurrent(actor, person.entityId());
    InfoVersion currentInfo = infoService.getCurrent(actor, info.entityId());

    assertEquals(person.id(), currentPerson.id());
    assertEquals(info.id(), currentInfo.id());
    assertEquals("initial", currentInfo.value());
    assertEquals(1, countVersions("person", person.entityId()));
    assertEquals(1, countVersions("info", info.entityId()));
    assertEquals(0, countVersions("tag", tag.entityId()));
    assertThrows(NoSuchElementException.class, () -> tagService.getCurrent(actor, tag.entityId()));
  }

  @Test
  void rollbackRemovesCrossPersonRelationGroupsButKeepsUnrelatedChildHistory()
      throws InterruptedException {
    UUID securityTagId = insertSecurityTag("Private");
    UUID infoIndexId = insertInfoIndex("appearance", securityTagId);
    UUID lineageCategoryId = insertCategory("lineage");
    UUID sireIndexId = insertIndexTag("sire", lineageCategoryId, null);
    UUID childeIndexId = insertIndexTag("childe", lineageCategoryId, sireIndexId);
    dsl.update(table(name("index_tag")))
        .set(field(name("related_index_tag_id"), UUID.class), childeIndexId)
        .where(field(name("id"), UUID.class).eq(sireIndexId))
        .execute();
    AuthenticatedUser actor = insertUser("keeper", Set.of(securityTagId), Set.of("Admin"));

    PersonVersion sire = personService.create(actor, new PersonWriteRequest(securityTagId, false));
    PersonVersion childe =
        personService.create(actor, new PersonWriteRequest(securityTagId, false));
    OffsetDateTime rollbackMoment = OffsetDateTime.now();
    Thread.sleep(20);

    TagVersion sireTag =
        tagService.create(
            actor,
            new TagWriteRequest(
                sireIndexId,
                sire.id(),
                null,
                null,
                null,
                securityTagId,
                false,
                true,
                java.util.List.of(childe.id())));

    InfoVersion childInfo =
        infoService.create(
            actor, new InfoWriteRequest(infoIndexId, "kept", childe.id(), securityTagId, false));

    UUID childeTagEntityId =
        dsl.select(field(name("entity_id"), UUID.class))
            .from(table(name("tag")))
            .where(field(name("person_entity_id"), UUID.class).eq(childe.entityId()))
            .and(field(name("index_id"), UUID.class).eq(childeIndexId))
            .and(field(name("current_ind"), Boolean.class).eq(true))
            .fetchSingle(field(name("entity_id"), UUID.class));

    personRollbackService.rollbackTo(sire.entityId(), rollbackMoment);

    assertThrows(
        NoSuchElementException.class, () -> tagService.getCurrent(actor, sireTag.entityId()));
    assertThrows(
        NoSuchElementException.class, () -> tagService.getCurrent(actor, childeTagEntityId));
    assertEquals("kept", infoService.getCurrent(actor, childInfo.entityId()).value());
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
    UUID securityTagId = UUID.randomUUID();
    dsl.insertInto(table(name("index_data_security")))
        .columns(field(name("id")), field(name("name")))
        .values(securityTagId, securityName + "_" + securityTagId)
        .execute();
    return securityTagId;
  }

  private UUID insertInfoIndex(String infoName, UUID securityTagId) {
    UUID infoIndexId = UUID.randomUUID();
    dsl.insertInto(table(name("index_info")))
        .columns(field(name("id")), field(name("name")), field(name("index_data_security_id")))
        .values(infoIndexId, infoName + "_" + infoIndexId, securityTagId)
        .execute();
    return infoIndexId;
  }

  private UUID insertCategory(String categoryName) {
    UUID categoryId = UUID.randomUUID();
    dsl.insertInto(table(name("index_category")))
        .columns(field(name("id")), field(name("name")))
        .values(categoryId, categoryName + "_" + categoryId)
        .execute();
    return categoryId;
  }

  private UUID insertIndexTag(String tagName, UUID categoryId, UUID relatedIndexTagId) {
    UUID tagId = UUID.randomUUID();
    dsl.insertInto(table(name("index_tag")))
        .columns(
            field(name("id")),
            field(name("name")),
            field(name("category_id")),
            field(name("related_index_tag_id")))
        .values(tagId, tagName + "_" + tagId, categoryId, relatedIndexTagId)
        .execute();
    return tagId;
  }

  private int countVersions(String tableName, UUID entityId) {
    return dsl.fetchCount(
        table(name(tableName)), field(name("entity_id"), UUID.class).eq(entityId));
  }
}
