package nl.sol.vampiredatabase.note.service;

import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.name;
import static org.jooq.impl.DSL.table;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import java.time.OffsetDateTime;
import java.util.Set;
import java.util.UUID;
import nl.sol.vampiredatabase.auth.model.AuthenticatedUser;
import nl.sol.vampiredatabase.note.model.NoteVersion;
import nl.sol.vampiredatabase.note.model.NoteWriteRequest;
import nl.sol.vampiredatabase.testing.PostgresTestResource;
import org.jooq.DSLContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

@QuarkusTest
@QuarkusTestResource(PostgresTestResource.class)
class NoteServiceTest {

  private final DSLContext dsl;
  private final NoteService noteService;

  NoteServiceTest(DSLContext dsl, NoteService noteService) {
    this.dsl = dsl;
    this.noteService = noteService;
  }

  @BeforeEach
  void setUp() {
    dsl.deleteFrom(table(name("metadata"))).execute();
    dsl.deleteFrom(table(name("note"))).execute();
    dsl.deleteFrom(table(name("event_participant"))).execute();
    dsl.deleteFrom(table(name("event"))).execute();
    dsl.deleteFrom(table(name("person"))).execute();
    dsl.deleteFrom(table(name("user_data_security"))).execute();
    dsl.deleteFrom(table(name("users"))).execute();
    dsl.deleteFrom(table(name("index_tag"))).where(field(name("name")).like("note_test_%")).execute();
    dsl.deleteFrom(table(name("index_category"))).where(field(name("name")).like("note_test_%")).execute();
    dsl.deleteFrom(table(name("index_data_security"))).where(field(name("name")).like("note_test_%")).execute();
  }

  @Test
  void notesOnIndexTagAreVersionedAndPrivateNotesAreCreatorOnly() throws InterruptedException {
    UUID privateSecurityTagId = insertSecurityTag("note_test_private");
    insertLanguage("EN", "English");
    UUID categoryId = insertCategory("note_test_domain");
    UUID tagId = insertIndexTag("note_test_utrecht", categoryId);
    AuthenticatedUser owner = insertUser("owner", Set.of(), Set.of(), Set.of(privateSecurityTagId));
    AuthenticatedUser other = insertUser("other", Set.of("Admin"), Set.of(), Set.of(privateSecurityTagId));

    NoteVersion shared =
        noteService.create(
            owner, new NoteWriteRequest("index_tag", tagId, "Shared domain note", null, false));
    OffsetDateTime afterShared = OffsetDateTime.now();
    Thread.sleep(20);
    NoteVersion personal =
        noteService.create(
            owner,
            new NoteWriteRequest("index_tag", tagId, "Private domain note", privateSecurityTagId, true));

    assertEquals(2, noteService.getCurrentForTarget(owner, "index_tag", tagId).size());
    assertEquals(1, noteService.getCurrentForTarget(other, "index_tag", tagId).size());
    assertEquals("Shared domain note", noteService.getCurrentForTarget(other, "index_tag", tagId).getFirst().value());
    assertEquals(1, noteService.getForTargetAt(other, "index_tag", tagId, afterShared).size());

    NoteVersion updated =
        noteService.update(
            owner,
            shared.entityId(),
            new NoteWriteRequest("index_tag", tagId, "Shared domain note updated", null, false));

    assertEquals(shared.entityId(), updated.entityId());
    assertEquals(2, noteService.getAllForTarget(owner, "index_tag", tagId).stream()
        .filter(note -> note.entityId().equals(shared.entityId()))
        .count());

    noteService.delete(owner, personal.entityId());

    assertTrue(
        noteService.getCurrentForTarget(owner, "index_tag", tagId).stream()
            .noneMatch(note -> note.entityId().equals(personal.entityId())));
    assertThrows(
        java.util.NoSuchElementException.class,
        () -> noteService.getCurrent(other, personal.entityId()));
  }

  private AuthenticatedUser insertUser(
      String username,
      Set<String> roles,
      Set<String> permissions,
      Set<UUID> grantedSecurityTags) {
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

    return new AuthenticatedUser(
        userId,
        username,
        username,
        "EN",
        permissions.isEmpty() ? roles : permissions);
  }

  private UUID insertSecurityTag(String securityTagName) {
    UUID id = UUID.randomUUID();
    dsl.insertInto(table(name("index_data_security")))
        .columns(field(name("id")), field(name("name")))
        .values(id, securityTagName)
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

  private void insertLanguage(String languageId, String languageName) {
    dsl.insertInto(table(name("index_language")))
        .columns(field(name("id")), field(name("name")))
        .values(languageId, languageName)
        .onConflict(field(name("id")))
        .doUpdate()
        .set(field(name("name")), languageName)
        .execute();
  }

  private UUID insertIndexTag(String tagName, UUID categoryId) {
    UUID id = UUID.randomUUID();
    dsl.insertInto(table(name("index_tag")))
        .columns(field(name("id")), field(name("name")), field(name("category_id")))
        .values(id, tagName, categoryId)
        .execute();
    return id;
  }
}
