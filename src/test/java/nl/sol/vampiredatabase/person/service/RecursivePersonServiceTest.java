package nl.sol.vampiredatabase.person.service;

import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.name;
import static org.jooq.impl.DSL.table;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import java.util.Set;
import java.util.UUID;
import nl.sol.vampiredatabase.auth.model.AuthenticatedUser;
import nl.sol.vampiredatabase.note.model.NoteWriteRequest;
import nl.sol.vampiredatabase.note.service.NoteService;
import nl.sol.vampiredatabase.person.model.EnrichedPerson;
import nl.sol.vampiredatabase.person.model.PersonVersion;
import nl.sol.vampiredatabase.person.model.PersonView;
import nl.sol.vampiredatabase.person.model.PersonWriteRequest;
import nl.sol.vampiredatabase.tag.model.TagWriteRequest;
import nl.sol.vampiredatabase.tag.service.TagService;
import nl.sol.vampiredatabase.testing.PostgresTestResource;
import org.jooq.DSLContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

@QuarkusTest
@QuarkusTestResource(PostgresTestResource.class)
class RecursivePersonServiceTest {

  private final DSLContext dsl;
  private final PersonService personService;
  private final TagService tagService;
  private final NoteService noteService;
  private final EnrichedPersonService enrichedPersonService;
  private final RecursivePersonService recursivePersonService;

  RecursivePersonServiceTest(
      DSLContext dsl,
      PersonService personService,
      TagService tagService,
      NoteService noteService,
      EnrichedPersonService enrichedPersonService,
      RecursivePersonService recursivePersonService) {
    this.dsl = dsl;
    this.personService = personService;
    this.tagService = tagService;
    this.noteService = noteService;
    this.enrichedPersonService = enrichedPersonService;
    this.recursivePersonService = recursivePersonService;
  }

  @BeforeEach
  void setUp() {
    dsl.deleteFrom(table(name("metadata"))).execute();
    dsl.deleteFrom(table(name("event_participant"))).execute();
    dsl.deleteFrom(table(name("info"))).execute();
    dsl.deleteFrom(table(name("tag"))).execute();
    dsl.deleteFrom(table(name("event"))).execute();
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
  void levelOneReturnsEnrichedPersonInRelatedTag() {
    insertLanguage("EN", "English");
    UUID securityTagId = insertSecurityTag("Private");
    UUID sectCategoryId = insertCategory("sect");
    UUID ageCategoryId = insertCategory("age_status");
    UUID camarillaIndexId = insertIndexTag("camarilla", sectCategoryId);
    UUID elderIndexId = insertIndexTag("elder", ageCategoryId, camarillaIndexId, null, null);
    UUID ancillaIndexId =
        insertIndexTag("ancilla", ageCategoryId, camarillaIndexId, elderIndexId, null);
    AuthenticatedUser actor = insertUser("keeper", Set.of(securityTagId), Set.of("Admin"));

    PersonVersion relatedPerson =
        personService.create(actor, new PersonWriteRequest(securityTagId, false));
    PersonVersion subject =
        personService.create(actor, new PersonWriteRequest(securityTagId, false));

    tagService.create(
        actor,
        new TagWriteRequest(
            camarillaIndexId, relatedPerson.id(), null, null, null, securityTagId, false));
    tagService.create(
        actor,
        new TagWriteRequest(
            camarillaIndexId, subject.id(), null, null, null, securityTagId, false));

    tagService.create(
        actor,
        new TagWriteRequest(
            ancillaIndexId, subject.id(), null, null, relatedPerson.id(), securityTagId, false));
    noteService.create(
        actor, new NoteWriteRequest("index_tag", ancillaIndexId, "Sect note", null, false));

    PersonView recursive = recursivePersonService.getCurrent(actor, subject.entityId(), 1);
    var relatedTag =
        recursive.tags().stream()
            .filter(tag -> tag.relatedPerson().isPresent())
            .findFirst()
            .orElseThrow();

    assertEquals(1, recursive.level());
    assertEquals(2, recursive.tags().size());
    assertTrue(relatedTag.relatedPerson().isPresent());
    assertTrue(relatedTag.wasEditedInLastRevision());
    assertEquals(1, relatedTag.notes().size());
    assertEquals("Sect note", relatedTag.notes().getFirst().value());

    PersonView nestedRelated = relatedTag.relatedPerson().orElseThrow();
    assertInstanceOf(EnrichedPerson.class, nestedRelated);
    assertEquals(relatedPerson.entityId(), nestedRelated.entityId());
    assertEquals(0, nestedRelated.level());
  }

  @Test
  void recursivePersonShowsChildTagsOnReferencedParentTag() {
    insertLanguage("EN", "English");
    UUID securityTagId = insertSecurityTag("Private");
    UUID ageCategoryId = insertCategory("age_status");
    UUID elderIndexId = insertIndexTag("elder", ageCategoryId, null, null, null);
    UUID ancillaIndexId = insertIndexTag("ancilla", ageCategoryId, null, elderIndexId, null);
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

    EnrichedPerson enriched = enrichedPersonService.getCurrent(actor, elder.entityId());
    assertEquals(
        1,
        enriched.tags().stream()
            .filter(tag -> tag.indexId().equals(elderIndexId))
            .findFirst()
            .orElseThrow()
            .childTags()
            .size());

    PersonView recursive = recursivePersonService.getCurrent(actor, elder.entityId(), 2);
    var elderTag =
        recursive.tags().stream()
            .filter(tag -> tag.indexId().equals(elderIndexId))
            .findFirst()
            .orElseThrow();

    assertEquals(1, elderTag.childTags().size());
    assertEquals(ancillaIndexId, elderTag.childTags().getFirst().indexId());
    assertEquals("person", elderTag.childTags().getFirst().target().orElseThrow().type());
    assertEquals(ancilla.entityId(), elderTag.childTags().getFirst().target().orElseThrow().id());
    assertTrue(elderTag.childTags().getFirst().target().orElseThrow().person().isPresent());
    assertTrue(elderTag.childTags().getFirst().ownerPerson().isPresent());
    assertEquals(
        ancilla.entityId(), elderTag.childTags().getFirst().ownerPerson().orElseThrow().entityId());
    assertEquals(1, elderTag.childTags().getFirst().ownerPerson().orElseThrow().level());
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

  private UUID insertCategory(String categoryName) {
    UUID id = UUID.randomUUID();
    dsl.insertInto(table(name("index_category")))
        .columns(field(name("id")), field(name("name")))
        .values(id, categoryName)
        .execute();
    return id;
  }

  private UUID insertIndexTag(String tagName, UUID categoryId) {
    return insertIndexTag(tagName, categoryId, null, null, null);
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
}
