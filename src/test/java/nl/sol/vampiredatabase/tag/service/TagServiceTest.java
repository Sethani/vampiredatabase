package nl.sol.vampiredatabase.tag.service;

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
import nl.sol.vampiredatabase.tag.model.TagVersion;
import nl.sol.vampiredatabase.tag.model.TagWriteRequest;
import nl.sol.vampiredatabase.testing.PostgresTestResource;
import org.jooq.DSLContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

@QuarkusTest
@QuarkusTestResource(PostgresTestResource.class)
class TagServiceTest {

  private static final OffsetDateTime OPEN_ENDED = OffsetDateTime.parse("9999-12-31T00:00:00Z");

  private final DSLContext dsl;
  private final TagService tagService;

  TagServiceTest(DSLContext dsl, TagService tagService) {
    this.dsl = dsl;
    this.tagService = tagService;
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
    dsl.deleteFrom(table(name("user_data_security"))).execute();
    dsl.deleteFrom(table(name("users"))).execute();
    dsl.deleteFrom(table(name("tag"))).execute();
    dsl.deleteFrom(table(name("event"))).execute();
    dsl.deleteFrom(table(name("note"))).execute();
    dsl.deleteFrom(table(name("person"))).execute();
    dsl.deleteFrom(table(name("index_tag"))).execute();
    dsl.deleteFrom(table(name("index_category"))).execute();
    dsl.deleteFrom(table(name("index_info"))).execute();
    dsl.deleteFrom(table(name("index_data_security"))).execute();
    dsl.deleteFrom(table(name("index_language"))).execute();
    dsl.insertInto(table(name("index_language")))
        .columns(field(name("id")), field(name("name")))
        .values("EN", "English")
        .execute();
  }

  @Test
  void createUpdateDeleteAndHistoryWorkForTag() throws InterruptedException {
    UUID securityTagId = insertSecurityTag("Private");
    UUID domainCategoryId = insertCategory("domain");
    UUID titleCategoryId = insertCategory("title");
    UUID relatedIndexTagId = insertIndexTag("utrecht", domainCategoryId, null, null, null);
    UUID updatedRelatedIndexTagId = insertIndexTag("haarlem", domainCategoryId, null, null, null);
    UUID tagIndexId = insertIndexTag("sheriff", titleCategoryId, null, null, domainCategoryId);
    UUID personId = insertPerson();
    AuthenticatedUser actor = insertUser("keeper", Set.of(securityTagId), Set.of("Admin"));

    TagVersion created =
        tagService.create(
            actor,
            new TagWriteRequest(
                tagIndexId, personId, null, relatedIndexTagId, null, securityTagId, true));
    OffsetDateTime afterCreate = OffsetDateTime.now();

    Thread.sleep(20);

    TagVersion updated =
        tagService.update(
            actor,
            created.entityId(),
            new TagWriteRequest(
                tagIndexId, personId, null, updatedRelatedIndexTagId, null, securityTagId, false));
    OffsetDateTime afterUpdate = OffsetDateTime.now();

    assertNotEquals(created.id(), updated.id());
    assertFalse(isCurrentTagVersion(created.id()));
    assertTrue(isCurrentTagVersion(updated.id()));
    TagVersion visibleAfterCreate = tagService.getVersionAt(actor, created.entityId(), afterCreate);
    TagVersion visibleAfterUpdate = tagService.getVersionAt(actor, created.entityId(), afterUpdate);
    assertEquals(null, visibleAfterCreate.relatedTagId());
    assertEquals(relatedIndexTagId, visibleAfterCreate.relatedIndexTagId());
    assertEquals(null, visibleAfterUpdate.relatedTagId());
    assertEquals(updatedRelatedIndexTagId, visibleAfterUpdate.relatedIndexTagId());
    assertEquals(actor.id(), visibleAfterCreate.lastEdit().userId());
    assertEquals(actor.username(), visibleAfterCreate.lastEdit().username());
    assertTrue(visibleAfterCreate.nextEdit().isPresent());
    assertTrue(visibleAfterCreate.isFirst());
    assertTrue(visibleAfterUpdate.nextEdit().isEmpty());
    assertFalse(visibleAfterUpdate.isFirst());
    assertEquals(
        2,
        tagService
            .listVersionsBetween(
                actor, created.entityId(), afterCreate.minusSeconds(1), afterUpdate.plusSeconds(1))
            .size());

    tagService.delete(actor, created.entityId());

    assertEquals(0, countActiveMetadata(updated.id()));
    assertThrows(
        NoSuchElementException.class, () -> tagService.getCurrent(actor, created.entityId()));
  }

  @Test
  void securityTagsAreCheckedForTag() {
    UUID securityTagId = insertSecurityTag("Private");
    UUID tagIndexId = insertIndexTag("camarilla", insertCategory("sect"), null, null, null);
    UUID personId = insertPerson();
    AuthenticatedUser allowed = insertUser("allowed", Set.of(securityTagId), Set.of());
    AuthenticatedUser denied = insertUser("denied", Set.of(), Set.of());

    TagVersion created =
        tagService.create(
            allowed,
            new TagWriteRequest(tagIndexId, personId, null, null, null, securityTagId, false));

    assertThrows(SecurityException.class, () -> tagService.getCurrent(denied, created.entityId()));
    assertThrows(
        SecurityException.class,
        () ->
            tagService.update(
                denied,
                created.entityId(),
                new TagWriteRequest(tagIndexId, personId, null, null, null, securityTagId, false)));
  }

  @Test
  void createResolvesAndReusesRequiredParentTag() {
    UUID securityTagId = insertSecurityTag("Private");
    UUID sectCategoryId = insertCategory("sect");
    UUID ageCategoryId = insertCategory("age_status");
    UUID camarillaIndexId = insertIndexTag("camarilla", sectCategoryId, null, null, null);
    UUID elderIndexId = insertIndexTag("elder", ageCategoryId, camarillaIndexId, null, null);
    UUID ancillaIndexId =
        insertIndexTag("ancilla", ageCategoryId, camarillaIndexId, elderIndexId, null);
    UUID subjectPersonId = insertPerson();
    UUID elderPersonId = insertPerson();
    AuthenticatedUser actor = insertUser("keeper", Set.of(securityTagId), Set.of("Admin"));

    tagService.create(
        actor,
        new TagWriteRequest(
            camarillaIndexId, subjectPersonId, null, null, null, securityTagId, false));
    tagService.create(
        actor,
        new TagWriteRequest(
            camarillaIndexId, elderPersonId, null, null, null, securityTagId, false));

    TagVersion created =
        tagService.create(
            actor,
            new TagWriteRequest(
                ancillaIndexId, subjectPersonId, null, null, elderPersonId, securityTagId, false));

    TagVersion relatedParent = tagService.getCurrent(actor, created.relatedTagId());

    assertEquals(elderIndexId, relatedParent.indexId());
    assertEquals(elderPersonId, relatedParent.personId());

    TagVersion secondChild =
        tagService.create(
            actor,
            new TagWriteRequest(
                ancillaIndexId,
                insertPersonWithCamarilla(actor, securityTagId, camarillaIndexId),
                null,
                null,
                elderPersonId,
                securityTagId,
                false));

    assertEquals(created.relatedTagId(), secondChild.relatedTagId());
  }

  @Test
  void createAllowsMissingOptionalRelationEvenWhenIndexTagDefinesSelectorHint() {
    UUID securityTagId = insertSecurityTag("Private");
    UUID domainCategoryId = insertCategory("domain");
    UUID titleCategoryId = insertCategory("title");
    UUID sheriffIndexId = insertIndexTag("sheriff", titleCategoryId, null, null, domainCategoryId);
    UUID personId = insertPerson();
    AuthenticatedUser actor = insertUser("keeper", Set.of(securityTagId), Set.of("Admin"));

    TagVersion created =
        tagService.create(
            actor,
            new TagWriteRequest(sheriffIndexId, personId, null, null, null, securityTagId, false));

    assertEquals(sheriffIndexId, created.indexId());
    assertEquals(null, created.relatedTagId());
    assertEquals(null, created.relatedIndexTagId());
  }

  @Test
  void createFromParentTagCanCreateCounterpartTagsForMultipleRelatedPeople() {
    UUID securityTagId = insertSecurityTag("Private");
    UUID lineageCategoryId = insertCategory("lineage");
    UUID sireIndexId = insertIndexTag("sire", lineageCategoryId, null, null, null);
    UUID childeIndexId = insertIndexTag("childe", lineageCategoryId, null, sireIndexId, null);
    dsl.update(table(name("index_tag")))
        .set(field(name("related_index_tag_id"), UUID.class), childeIndexId)
        .where(field(name("id"), UUID.class).eq(sireIndexId))
        .execute();

    UUID sirePersonId = insertPerson();
    UUID firstChildId = insertPerson();
    UUID secondChildId = insertPerson();
    AuthenticatedUser actor = insertUser("keeper", Set.of(securityTagId), Set.of("Admin"));

    TagVersion sire =
        tagService.create(
            actor,
            new TagWriteRequest(
                sireIndexId,
                sirePersonId,
                null,
                null,
                null,
                securityTagId,
                false,
                true,
                java.util.List.of(firstChildId, secondChildId)));

    TagVersion firstChildTag =
        tagService.getCurrent(
            actor, findCurrentTagEntityIdByPersonAndIndex(firstChildId, childeIndexId));
    TagVersion secondChildTag =
        tagService.getCurrent(
            actor, findCurrentTagEntityIdByPersonAndIndex(secondChildId, childeIndexId));

    assertEquals(sireIndexId, sire.indexId());
    assertEquals(null, sire.relatedTagId());
    assertEquals(childeIndexId, firstChildTag.indexId());
    assertEquals(sire.entityId(), firstChildTag.relatedTagId());
    assertEquals(childeIndexId, secondChildTag.indexId());
    assertEquals(sire.entityId(), secondChildTag.relatedTagId());
    assertEquals(sire.lastEdit().historyGroupId(), firstChildTag.lastEdit().historyGroupId());
    assertEquals(sire.lastEdit().historyGroupId(), secondChildTag.lastEdit().historyGroupId());
    assertNotEquals(sire.lastEdit().rollbackGroupId(), firstChildTag.lastEdit().rollbackGroupId());
    assertNotEquals(sire.lastEdit().rollbackGroupId(), secondChildTag.lastEdit().rollbackGroupId());
    assertNotEquals(
        firstChildTag.lastEdit().rollbackGroupId(), secondChildTag.lastEdit().rollbackGroupId());
    assertEquals(
        1,
        dsl.selectCount()
            .from(
                dsl.selectDistinct(field(name("history_group_id"), UUID.class))
                    .from(table(name("metadata")))
                    .join(table(name("change_set")))
                    .on(
                        field(name("created_change_set_id"), UUID.class)
                            .eq(field(name("change_set", "id"), UUID.class)))
                    .join(table(name("rollback_group")))
                    .on(
                        field(name("change_set", "rollback_group_id"), UUID.class)
                            .eq(field(name("rollback_group", "id"), UUID.class)))
                    .where(field(name("item_type")).eq("tag"))
                    .and(
                        field(name("item_id"), UUID.class)
                            .in(sire.id(), firstChildTag.id(), secondChildTag.id())))
            .fetchOne(0, int.class));
    assertEquals(
        3,
        dsl.selectCount()
            .from(
                dsl.selectDistinct(field(name("rollback_group_id"), UUID.class))
                    .from(table(name("metadata")))
                    .join(table(name("change_set")))
                    .on(
                        field(name("created_change_set_id"), UUID.class)
                            .eq(field(name("change_set", "id"), UUID.class)))
                    .where(field(name("item_type")).eq("tag"))
                    .and(
                        field(name("item_id"), UUID.class)
                            .in(sire.id(), firstChildTag.id(), secondChildTag.id())))
            .fetchOne(0, int.class));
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

  private UUID insertPersonWithCamarilla(
      AuthenticatedUser actor, UUID securityTagId, UUID camarillaIndexId) {
    UUID personId = insertPerson();
    tagService.create(
        actor,
        new TagWriteRequest(camarillaIndexId, personId, null, null, null, securityTagId, false));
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
        .values(id, securityName)
        .execute();
    return id;
  }

  private UUID insertCategory(String categoryName) {
    UUID id = UUID.randomUUID();
    dsl.insertInto(table(name("index_category")))
        .columns(field(name("id")), field(name("name")))
        .values(id, categoryName)
        .execute();
    return id;
  }

  private UUID insertIndexTag(
      String tagName,
      UUID categoryId,
      UUID parentTagId,
      UUID relatedIndexTagId,
      UUID relatedCategoryId) {
    UUID id = UUID.randomUUID();
    dsl.insertInto(table(name("index_tag")))
        .columns(
            field(name("id")),
            field(name("name")),
            field(name("parent_tag_id")),
            field(name("related_index_tag_id")),
            field(name("related_category_id")),
            field(name("category_id")))
        .values(id, tagName, parentTagId, relatedIndexTagId, relatedCategoryId, categoryId)
        .execute();
    return id;
  }

  private boolean isCurrentTagVersion(UUID versionId) {
    return Boolean.TRUE.equals(
        dsl.select(field(name("current_ind"), Boolean.class))
            .from(table(name("tag")))
            .where(field(name("id"), UUID.class).eq(versionId))
            .fetchOne(field(name("current_ind"), Boolean.class)));
  }

  private UUID findCurrentTagEntityIdByPersonAndIndex(UUID personId, UUID indexId) {
    return dsl.select(field(name("entity_id"), UUID.class))
        .from(table(name("tag")))
        .where(field(name("person_entity_id"), UUID.class).eq(personId))
        .and(field(name("index_id"), UUID.class).eq(indexId))
        .and(field(name("current_ind"), Boolean.class).eq(true))
        .fetchSingle(field(name("entity_id"), UUID.class));
  }

  private int countActiveMetadata(UUID itemId) {
    return dsl.fetchCount(
        table(name("metadata")),
        field(name("item_type"))
            .eq("tag")
            .and(field(name("item_id"), UUID.class).eq(itemId))
            .and(field(name("seen_until"), OffsetDateTime.class).eq(OPEN_ENDED)));
  }
}
