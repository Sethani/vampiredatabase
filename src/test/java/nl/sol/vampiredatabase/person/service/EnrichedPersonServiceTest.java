package nl.sol.vampiredatabase.person.service;

import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.name;
import static org.jooq.impl.DSL.table;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import java.time.OffsetDateTime;
import java.util.Set;
import java.util.UUID;
import nl.sol.vampiredatabase.auth.model.AuthenticatedUser;
import nl.sol.vampiredatabase.info.model.InfoVersion;
import nl.sol.vampiredatabase.info.model.InfoWriteRequest;
import nl.sol.vampiredatabase.info.service.InfoService;
import nl.sol.vampiredatabase.note.model.NoteWriteRequest;
import nl.sol.vampiredatabase.note.service.NoteService;
import nl.sol.vampiredatabase.person.model.EnrichedPerson;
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
class EnrichedPersonServiceTest {

  private final DSLContext dsl;
  private final PersonService personService;
  private final InfoService infoService;
  private final TagService tagService;
  private final NoteService noteService;
  private final EnrichedPersonService enrichedPersonService;

  EnrichedPersonServiceTest(
      DSLContext dsl,
      PersonService personService,
      InfoService infoService,
      TagService tagService,
      NoteService noteService,
      EnrichedPersonService enrichedPersonService) {
    this.dsl = dsl;
    this.personService = personService;
    this.infoService = infoService;
    this.tagService = tagService;
    this.noteService = noteService;
    this.enrichedPersonService = enrichedPersonService;
  }

  @BeforeEach
  void setUp() {
    dsl.deleteFrom(table(name("boon"))).execute();
    dsl.deleteFrom(table(name("translations_boon"))).execute();
    dsl.deleteFrom(table(name("metadata"))).execute();
    dsl.deleteFrom(table(name("change_set"))).execute();
    dsl.deleteFrom(table(name("rollback_group_target"))).execute();
    dsl.deleteFrom(table(name("rollback_group"))).execute();
    dsl.deleteFrom(table(name("history_group"))).execute();
    dsl.deleteFrom(table(name("event_participant"))).execute();
    dsl.deleteFrom(table(name("info"))).execute();
    dsl.deleteFrom(table(name("tag"))).execute();
    dsl.deleteFrom(table(name("event"))).execute();
    dsl.deleteFrom(table(name("index_event"))).execute();
    dsl.deleteFrom(table(name("user_data_security"))).execute();
    dsl.deleteFrom(table(name("users"))).execute();
    dsl.deleteFrom(table(name("note"))).execute();
    dsl.deleteFrom(table(name("person"))).execute();
    dsl.deleteFrom(table(name("index_tag"))).execute();
    dsl.deleteFrom(table(name("index_category"))).execute();
    dsl.deleteFrom(table(name("index_info"))).execute();
    dsl.deleteFrom(table(name("index_data_security"))).execute();
    dsl.deleteFrom(table(name("index_language"))).execute();
  }

  @Test
  void enrichedPersonTracksAggregateHistoryAcrossPersonInfoAndTags() throws InterruptedException {
    insertLanguage("EN", "English");
    UUID securityTagId = insertSecurityTag("Private");
    UUID infoIndexId = insertInfoIndex("appearance", securityTagId);
    UUID categoryId = insertCategory("sect", null);
    UUID tagIndexId = insertIndexTag("camarilla", categoryId, null);
    AuthenticatedUser actor = insertUser("keeper", Set.of(securityTagId), Set.of("Admin"));

    PersonVersion person =
        personService.create(actor, new PersonWriteRequest(securityTagId, false));
    OffsetDateTime afterPersonCreate = OffsetDateTime.now();

    Thread.sleep(20);

    InfoVersion info =
        infoService.create(
            actor, new InfoWriteRequest(infoIndexId, "initial", person.id(), securityTagId, false));
    OffsetDateTime afterInfoCreate = OffsetDateTime.now();

    Thread.sleep(20);

    TagVersion tag =
        tagService.create(
            actor,
            new TagWriteRequest(tagIndexId, person.id(), null, null, null, securityTagId, false));
    noteService.create(
        actor, new NoteWriteRequest("index_tag", tagIndexId, "Shared note", null, false));
    OffsetDateTime afterTagCreate = OffsetDateTime.now();

    Thread.sleep(20);

    InfoVersion updatedInfo =
        infoService.update(
            actor,
            info.entityId(),
            new InfoWriteRequest(infoIndexId, "changed", person.id(), securityTagId, false));
    OffsetDateTime afterInfoUpdate = OffsetDateTime.now();

    EnrichedPerson personOnly =
        enrichedPersonService.getVersionAt(actor, person.entityId(), afterPersonCreate);
    EnrichedPerson withInfo =
        enrichedPersonService.getVersionAt(actor, person.entityId(), afterInfoCreate);
    EnrichedPerson withTag =
        enrichedPersonService.getVersionAt(actor, person.entityId(), afterTagCreate);
    EnrichedPerson current = enrichedPersonService.getCurrent(actor, person.entityId());

    assertEquals(0, personOnly.infos().size());
    assertEquals(0, personOnly.tags().size());
    assertEquals(person.lastEdit().editedAt(), personOnly.lastEdit().editedAt());
    assertTrue(personOnly.nextEdit().isPresent());
    assertEquals(withInfo.lastEdit().editedAt(), personOnly.nextEdit().orElseThrow().editedAt());
    assertTrue(personOnly.isFirst());

    assertEquals(1, withInfo.infos().size());
    assertEquals("initial", withInfo.infos().getFirst().value());
    assertEquals(infoIndexId, withInfo.infos().getFirst().indexInfo().id());
    assertTrue(withInfo.infos().getFirst().wasEditedInLastRevision());
    assertEquals(info.lastEdit().editedAt(), withInfo.lastEdit().editedAt());
    assertTrue(withInfo.nextEdit().isPresent());
    assertEquals(withTag.lastEdit().editedAt(), withInfo.nextEdit().orElseThrow().editedAt());
    assertFalse(withInfo.isFirst());

    assertEquals(1, withTag.tags().size());
    assertEquals(tag.entityId(), withTag.tags().getFirst().entityId());
    assertEquals(1, withTag.tags().getFirst().notes().size());
    assertEquals("Shared note", withTag.tags().getFirst().notes().getFirst().value());
    assertTrue(withTag.tags().getFirst().wasEditedInLastRevision());
    assertFalse(withTag.infos().getFirst().wasEditedInLastRevision());
    assertEquals(tag.lastEdit().editedAt(), withTag.lastEdit().editedAt());
    assertTrue(withTag.nextEdit().isPresent());
    assertTrue(withTag.nextEdit().orElseThrow().editedAt().isAfter(withTag.lastEdit().editedAt()));
    assertFalse(withTag.nextEdit().orElseThrow().editedAt().isAfter(current.lastEdit().editedAt()));
    assertFalse(withTag.isFirst());

    assertEquals("changed", current.infos().getFirst().value());
    assertTrue(current.infos().getFirst().wasEditedInLastRevision());
    assertFalse(current.tags().getFirst().wasEditedInLastRevision());
    assertEquals(updatedInfo.lastEdit().editedAt(), current.lastEdit().editedAt());
    assertTrue(current.nextEdit().isEmpty());
    assertFalse(current.isFirst());
    assertFalse(current.lastEdit().editedAt().isAfter(afterInfoUpdate.plusSeconds(1)));
  }

  @Test
  void enrichedPersonOnlyReturnsPrivateChildrenToTheirCreator() {
    insertLanguage("EN", "English");
    UUID securityTagId = insertSecurityTag("Private");
    UUID infoIndexId = insertInfoIndex("appearance", securityTagId);
    UUID categoryId = insertCategory("sect", null);
    UUID tagIndexId = insertIndexTag("camarilla", categoryId, null);
    AuthenticatedUser owner = insertUser("owner", Set.of(securityTagId), Set.of());
    AuthenticatedUser privilegedOwner =
        insertUser("keeper", Set.of(securityTagId), Set.of("Owner"));
    AuthenticatedUser other = insertUser("other", Set.of(securityTagId), Set.of());

    PersonVersion person =
        personService.create(owner, new PersonWriteRequest(securityTagId, false));

    infoService.create(
        owner, new InfoWriteRequest(infoIndexId, "secret", person.id(), securityTagId, true));
    tagService.create(
        owner, new TagWriteRequest(tagIndexId, person.id(), null, null, null, securityTagId, true));
    noteService.create(
        owner,
        new NoteWriteRequest("index_tag", tagIndexId, "owner private note", securityTagId, true));

    EnrichedPerson ownerView = enrichedPersonService.getCurrent(owner, person.entityId());
    EnrichedPerson privilegedOwnerView =
        enrichedPersonService.getCurrent(privilegedOwner, person.entityId());
    EnrichedPerson otherView = enrichedPersonService.getCurrent(other, person.entityId());

    assertEquals(1, ownerView.infos().size());
    assertEquals(1, ownerView.tags().size());
    assertEquals(owner.id(), ownerView.infos().getFirst().lastEdit().userId());
    assertEquals(owner.id(), ownerView.tags().getFirst().lastEdit().userId());
    assertEquals(1, ownerView.tags().getFirst().notes().size());
    assertEquals(1, privilegedOwnerView.infos().size());
    assertEquals(1, privilegedOwnerView.tags().size());
    assertEquals(owner.id(), privilegedOwnerView.infos().getFirst().lastEdit().userId());
    assertEquals(owner.id(), privilegedOwnerView.tags().getFirst().lastEdit().userId());
    assertEquals(1, privilegedOwnerView.tags().getFirst().notes().size());
    assertEquals(
        owner.id(), privilegedOwnerView.tags().getFirst().notes().getFirst().lastEdit().userId());
    assertEquals(0, otherView.infos().size());
    assertEquals(0, otherView.tags().size());
  }

  @Test
  void enrichedPersonSkipsVisibleInfoWhenItsIndexMetadataIsHidden() {
    insertLanguage("EN", "English");
    UUID metadataSecurityId = insertSecurityTag("Metadata");
    UUID hiddenInfoIndexId = insertInfoIndex("secret_name", metadataSecurityId);
    AuthenticatedUser owner = insertUser("owner", Set.of(metadataSecurityId), Set.of());
    AuthenticatedUser viewer = insertUser("viewer", Set.of(), Set.of());

    PersonVersion person = personService.create(owner, new PersonWriteRequest(null, false));
    infoService.create(
        owner, new InfoWriteRequest(hiddenInfoIndexId, "Andreas", person.id(), null, false));

    EnrichedPerson viewerView = enrichedPersonService.getCurrent(viewer, person.entityId());

    assertNotNull(viewerView);
    assertEquals(person.entityId(), viewerView.entityId());
    assertTrue(viewerView.infos().isEmpty());
  }

  @Test
  void enrichedPersonShowsRelatedTargetsAndChildTags() {
    insertLanguage("EN", "English");
    UUID securityTagId = insertSecurityTag("Private");
    UUID ageCategoryId = insertCategory("age_status", null);
    UUID titleCategoryId = insertCategory("title", null);
    UUID domainCategoryId = insertCategory("domain", null);
    UUID elderIndexId = insertIndexTag("elder", ageCategoryId, null, null, null, null);
    UUID ancillaIndexId = insertIndexTag("ancilla", ageCategoryId, null, elderIndexId, null, null);
    UUID domainIndexId = insertIndexTag("utrecht", domainCategoryId, null, null, null, null);
    UUID sheriffIndexId =
        insertIndexTag("sheriff", titleCategoryId, null, null, domainCategoryId, null);
    AuthenticatedUser actor = insertUser("keeper", Set.of(securityTagId), Set.of("Admin"));

    PersonVersion elder = personService.create(actor, new PersonWriteRequest(securityTagId, false));
    PersonVersion ancilla =
        personService.create(actor, new PersonWriteRequest(securityTagId, false));

    tagService.create(
        actor,
        new TagWriteRequest(elderIndexId, elder.id(), null, null, null, securityTagId, false));
    tagService.create(
        actor,
        new TagWriteRequest(
            ancillaIndexId, ancilla.id(), null, null, elder.id(), securityTagId, false));
    tagService.create(
        actor,
        new TagWriteRequest(
            sheriffIndexId, ancilla.id(), null, domainIndexId, null, securityTagId, false));

    EnrichedPerson elderView = enrichedPersonService.getCurrent(actor, elder.entityId());
    EnrichedPerson ancillaView = enrichedPersonService.getCurrent(actor, ancilla.entityId());

    var elderTag =
        elderView.tags().stream()
            .filter(tag -> tag.indexId().equals(elderIndexId))
            .findFirst()
            .orElseThrow();
    assertEquals("elder", elderTag.name());
    assertEquals(1, elderTag.childTags().size());
    assertEquals("person", elderTag.childTags().getFirst().target().orElseThrow().type());
    assertEquals(ancilla.entityId(), elderTag.childTags().getFirst().target().orElseThrow().id());
    assertTrue(elderTag.childTags().getFirst().target().orElseThrow().person().isPresent());
    assertEquals(
        ancilla.entityId(),
        elderTag.childTags().getFirst().target().orElseThrow().person().orElseThrow().entityId());
    assertEquals(ancillaIndexId, elderTag.childTags().getFirst().indexId());
    assertTrue(elderTag.childTags().getFirst().ownerPerson().isPresent());
    assertEquals(
        ancilla.entityId(), elderTag.childTags().getFirst().ownerPerson().orElseThrow().entityId());

    var ancillaTag =
        ancillaView.tags().stream()
            .filter(tag -> tag.indexId().equals(ancillaIndexId))
            .findFirst()
            .orElseThrow();
    assertEquals("ancilla", ancillaTag.name());
    assertEquals("person", ancillaTag.target().orElseThrow().type());
    assertEquals(elder.entityId(), ancillaTag.target().orElseThrow().id());
    assertTrue(ancillaTag.target().orElseThrow().person().isPresent());
    assertEquals(
        elder.entityId(), ancillaTag.target().orElseThrow().person().orElseThrow().entityId());
    assertTrue(ancillaTag.relatedPerson().isPresent());
    assertEquals(elder.entityId(), ancillaTag.relatedPerson().orElseThrow().entityId());

    var sheriffTag =
        ancillaView.tags().stream()
            .filter(tag -> tag.indexId().equals(sheriffIndexId))
            .findFirst()
            .orElseThrow();
    assertEquals("sheriff", sheriffTag.name());
    assertEquals("tag", sheriffTag.target().orElseThrow().type());
    assertEquals(domainIndexId, sheriffTag.target().orElseThrow().id());
    assertEquals("utrecht", sheriffTag.target().orElseThrow().name().orElseThrow());
    assertTrue(sheriffTag.relatedIndexTag().isPresent());
    assertEquals(domainIndexId, sheriffTag.relatedIndexTag().orElseThrow().id());
    assertNotNull(sheriffTag.relatedIndexTag().orElseThrow().displayName());
  }

  @Test
  void enrichedPersonHistoryTracksCrossPersonRelationChangesThroughHistoryGroups()
      throws InterruptedException {
    insertLanguage("EN", "English");
    UUID securityTagId = insertSecurityTag("Private");
    UUID lineageCategoryId = insertCategory("lineage", null);
    UUID sireIndexId = insertIndexTag("sire", lineageCategoryId, null, null, null, null);
    UUID childeIndexId = insertIndexTag("childe", lineageCategoryId, null, sireIndexId, null, null);
    dsl.update(table(name("index_tag")))
        .set(field(name("related_index_tag_id"), UUID.class), childeIndexId)
        .where(field(name("id"), UUID.class).eq(sireIndexId))
        .execute();
    AuthenticatedUser actor = insertUser("keeper", Set.of(securityTagId), Set.of("Admin"));

    PersonVersion sire = personService.create(actor, new PersonWriteRequest(securityTagId, false));
    PersonVersion childe =
        personService.create(actor, new PersonWriteRequest(securityTagId, false));
    OffsetDateTime beforeRelation = OffsetDateTime.now();
    Thread.sleep(20);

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

    EnrichedPerson sireView = enrichedPersonService.getCurrent(actor, sire.entityId());
    EnrichedPerson beforeRelationView =
        enrichedPersonService.getVersionAt(actor, sire.entityId(), beforeRelation);

    assertEquals(1, sireView.tags().size());
    assertEquals(1, sireView.tags().getFirst().childTags().size());
    assertTrue(beforeRelationView.tags().isEmpty());
    assertTrue(beforeRelationView.nextEdit().isPresent());
    assertEquals(
        sireView.lastEdit().historyGroupId(),
        beforeRelationView.nextEdit().orElseThrow().historyGroupId());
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

    for (String role : roles) {
      UUID permissionId = ensurePermission(role);
      dsl.insertInto(table(name("user_permission")))
          .columns(
              field(name("id")), field(name("user_id")), field(name("index_user_permission_id")))
          .values(UUID.randomUUID(), userId, permissionId)
          .execute();
    }

    return new AuthenticatedUser(userId, username, username, "EN", roles);
  }

  private void insertLanguage(String languageId, String displayName) {
    dsl.insertInto(table(name("index_language")))
        .columns(field(name("id")), field(name("name")))
        .values(languageId, displayName)
        .execute();
  }

  private UUID insertSecurityTag(String securityName) {
    UUID id = UUID.randomUUID();
    dsl.insertInto(table(name("index_data_security")))
        .columns(field(name("id")), field(name("name")))
        .values(id, securityName)
        .execute();
    return id;
  }

  private UUID ensurePermission(String permissionName) {
    UUID existingId =
        dsl.select(field(name("id"), UUID.class))
            .from(table(name("index_user_permission")))
            .where(field(name("name")).eq(permissionName))
            .fetchOne(field(name("id"), UUID.class));
    if (existingId != null) {
      return existingId;
    }

    UUID id = UUID.randomUUID();
    dsl.insertInto(table(name("index_user_permission")))
        .columns(field(name("id")), field(name("name")))
        .values(id, permissionName)
        .execute();
    return id;
  }

  private UUID insertInfoIndex(String infoName, UUID securityTagId) {
    UUID id = UUID.randomUUID();
    dsl.insertInto(table(name("index_info")))
        .columns(field(name("id")), field(name("name")), field(name("index_data_security_id")))
        .values(id, infoName, securityTagId)
        .execute();
    return id;
  }

  private UUID insertCategory(String categoryName, UUID securityTagId) {
    UUID id = UUID.randomUUID();
    dsl.insertInto(table(name("index_category")))
        .columns(field(name("id")), field(name("name")), field(name("index_data_security_id")))
        .values(id, categoryName, securityTagId)
        .execute();
    return id;
  }

  private UUID insertIndexTag(String tagName, UUID categoryId, UUID securityTagId) {
    return insertIndexTag(tagName, categoryId, null, null, null, securityTagId);
  }

  private UUID insertIndexTag(
      String tagName,
      UUID categoryId,
      UUID parentTagId,
      UUID relatedIndexTagId,
      UUID relatedCategoryId,
      UUID securityTagId) {
    UUID id = UUID.randomUUID();
    dsl.insertInto(table(name("index_tag")))
        .columns(
            field(name("id")),
            field(name("name")),
            field(name("parent_tag_id")),
            field(name("related_index_tag_id")),
            field(name("related_category_id")),
            field(name("category_id")),
            field(name("index_data_security_id")))
        .values(
            id,
            tagName,
            parentTagId,
            relatedIndexTagId,
            relatedCategoryId,
            categoryId,
            securityTagId)
        .execute();
    return id;
  }
}
