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
    dsl.deleteFrom(table(name("index_tag")))
        .where(field(name("name")).like("note_test_%"))
        .execute();
    dsl.deleteFrom(table(name("index_category")))
        .where(field(name("name")).like("note_test_%"))
        .execute();
    dsl.deleteFrom(table(name("index_data_security")))
        .where(field(name("name")).like("note_test_%"))
        .execute();
  }

  @Test
  void notesOnIndexTagAreVersionedAndPrivateNotesAreVisibleToOwnerButEditableByCreatorOnly()
      throws InterruptedException {
    UUID privateSecurityTagId = insertSecurityTag("note_test_private");
    insertLanguage("EN", "English");
    UUID categoryId = insertCategory("note_test_domain");
    UUID tagId = insertIndexTag("note_test_utrecht", categoryId);
    AuthenticatedUser creator =
        insertUser("owner", Set.of(), Set.of(), Set.of(privateSecurityTagId));
    AuthenticatedUser owner =
        insertUser("other", Set.of(), Set.of("Owner"), Set.of(privateSecurityTagId));

    NoteVersion shared =
        noteService.create(
            creator, new NoteWriteRequest("index_tag", tagId, "Shared domain note", null, false));
    OffsetDateTime afterShared = OffsetDateTime.now();
    Thread.sleep(20);
    NoteVersion personal =
        noteService.create(
            creator,
            new NoteWriteRequest(
                "index_tag", tagId, "Private domain note", privateSecurityTagId, true));

    assertEquals(2, noteService.getCurrentForTarget(creator, "index_tag", tagId).size());
    assertEquals(2, noteService.getCurrentForTarget(owner, "index_tag", tagId).size());
    assertEquals(1, noteService.getForTargetAt(owner, "index_tag", tagId, afterShared).size());
    assertThrows(
        SecurityException.class,
        () ->
            noteService.update(
                owner,
                personal.entityId(),
                new NoteWriteRequest(
                    "index_tag", tagId, "Owner edit", privateSecurityTagId, true)));

    NoteVersion updated =
        noteService.update(
            creator,
            shared.entityId(),
            new NoteWriteRequest("index_tag", tagId, "Shared domain note updated", null, false));

    assertEquals(shared.entityId(), updated.entityId());
    assertEquals(
        2,
        noteService.getAllForTarget(creator, "index_tag", tagId).stream()
            .filter(note -> note.entityId().equals(shared.entityId()))
            .count());

    noteService.delete(creator, personal.entityId());

    assertTrue(
        noteService.getCurrentForTarget(creator, "index_tag", tagId).stream()
            .noneMatch(note -> note.entityId().equals(personal.entityId())));
    assertThrows(
        java.util.NoSuchElementException.class,
        () -> noteService.getCurrent(owner, personal.entityId()));
  }

  private AuthenticatedUser insertUser(
      String username, Set<String> roles, Set<String> permissions, Set<UUID> grantedSecurityTags) {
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

    for (String permissionName : permissions) {
      UUID permissionId = ensurePermission(permissionName);
      dsl.insertInto(table(name("user_permission")))
          .columns(
              field(name("id")), field(name("user_id")), field(name("index_user_permission_id")))
          .values(UUID.randomUUID(), userId, permissionId)
          .execute();
    }

    return new AuthenticatedUser(
        userId, username, username, "EN", permissions.isEmpty() ? roles : permissions);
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
