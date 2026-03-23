package nl.sol.vampiredatabase.boon.service;

import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.name;
import static org.jooq.impl.DSL.table;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import java.time.OffsetDateTime;
import java.util.Set;
import java.util.UUID;
import nl.sol.vampiredatabase.auth.model.AuthenticatedUser;
import nl.sol.vampiredatabase.boon.model.BoonWriteRequest;
import nl.sol.vampiredatabase.boon.model.EnrichedBoon;
import nl.sol.vampiredatabase.person.model.PersonVersion;
import nl.sol.vampiredatabase.person.model.PersonWriteRequest;
import nl.sol.vampiredatabase.person.service.PersonService;
import nl.sol.vampiredatabase.testing.PostgresTestResource;
import org.jooq.DSLContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

@QuarkusTest
@QuarkusTestResource(PostgresTestResource.class)
class BoonServiceTest {

  private final DSLContext dsl;
  private final BoonService boonService;
  private final PersonService personService;

  BoonServiceTest(DSLContext dsl, BoonService boonService, PersonService personService) {
    this.dsl = dsl;
    this.boonService = boonService;
    this.personService = personService;
  }

  @BeforeEach
  void setUp() {
    dsl.deleteFrom(table(name("boon"))).execute();
    dsl.deleteFrom(table(name("metadata"))).execute();
    dsl.deleteFrom(table(name("note"))).execute();
    dsl.deleteFrom(table(name("event_participant"))).execute();
    dsl.deleteFrom(table(name("info"))).execute();
    dsl.deleteFrom(table(name("tag"))).execute();
    dsl.deleteFrom(table(name("event"))).execute();
    dsl.deleteFrom(table(name("user_permission"))).execute();
    dsl.deleteFrom(table(name("user_data_security"))).execute();
    dsl.deleteFrom(table(name("users"))).execute();
    dsl.deleteFrom(table(name("person"))).execute();
    dsl.deleteFrom(table(name("index_boon"))).where(field(name("name")).like("test_%")).execute();
    dsl.deleteFrom(table(name("index_language"))).where(field(name("id")).eq("EN")).execute();

    dsl.insertInto(table(name("index_language")))
        .columns(field(name("id")), field(name("name")))
        .values("EN", "English")
        .execute();
  }

  @Test
  void createListUpdateAndDeleteBoons() {
    AuthenticatedUser actor = insertUser("keeper");
    UUID boonTypeId = insertIndexBoon("test_minor", (short) 1);

    PersonVersion debtor = personService.create(actor, new PersonWriteRequest(null, false));
    PersonVersion creditor = personService.create(actor, new PersonWriteRequest(null, false));

    OffsetDateTime grantedAt = OffsetDateTime.parse("2026-03-20T12:00:00Z");
    EnrichedBoon created =
        boonService.createEnriched(
            actor,
            new BoonWriteRequest(
                debtor.entityId(),
                creditor.entityId(),
                boonTypeId,
                grantedAt,
                null,
                null,
                false));

    assertNotNull(created.boon().id());
    assertNotNull(created.boon().entityId());
    assertEquals(actor.id(), created.boon().createdByUserId());
    assertEquals(boonTypeId, created.indexBoon().id());
    assertEquals("test_minor", created.indexBoon().name());
    assertTrue(created.debtor().isPresent());
    assertTrue(created.creditor().isPresent());
    assertEquals(debtor.entityId(), created.boon().debtorId());
    assertEquals(creditor.entityId(), created.boon().creditorId());

    assertEquals(1, boonService.listByPerson(actor, debtor.entityId()).size());
    assertEquals(created.boon().id(), boonService.getById(actor, created.boon().id()).boon().id());

    OffsetDateTime fulfilledAt = grantedAt.plusDays(14);
    EnrichedBoon updated =
        boonService.updateEnriched(
            actor,
            created.boon().id(),
            new BoonWriteRequest(
                debtor.entityId(),
                creditor.entityId(),
                boonTypeId,
                grantedAt,
                fulfilledAt,
                null,
                false));

    assertEquals(created.boon().entityId(), updated.boon().entityId());
    assertNotNull(updated.boon().lastEdit());
    assertEquals(fulfilledAt.toInstant(), updated.boon().fulfilledAt().toInstant());

    boonService.delete(actor, created.boon().id());

    assertTrue(boonService.listByPerson(actor, debtor.entityId()).isEmpty());
    assertThrows(java.util.NoSuchElementException.class, () -> boonService.getById(actor, created.boon().id()));
  }

  @Test
  void privateBoonsAreOnlyVisibleToTheirCreator() {
    AuthenticatedUser owner = insertUser("owner");
    AuthenticatedUser other = insertUser("other");
    UUID boonTypeId = insertIndexBoon("test_private_boon", (short) 2);

    PersonVersion debtor = personService.create(owner, new PersonWriteRequest(null, false));
    PersonVersion creditor = personService.create(owner, new PersonWriteRequest(null, false));

    EnrichedBoon created =
        boonService.createEnriched(
            owner,
            new BoonWriteRequest(
                debtor.entityId(),
                creditor.entityId(),
                boonTypeId,
                OffsetDateTime.parse("2026-03-20T13:00:00Z"),
                null,
                null,
                true));

    assertEquals(1, boonService.listByPerson(owner, debtor.entityId()).size());
    assertTrue(boonService.listByPerson(other, debtor.entityId()).isEmpty());
    assertThrows(SecurityException.class, () -> boonService.getById(other, created.boon().id()));
  }

  @Test
  void fulfilledTimeCannotPrecedeGrantedTime() {
    AuthenticatedUser actor = insertUser("validator");
    UUID boonTypeId = insertIndexBoon("test_validation_boon", (short) 3);

    PersonVersion debtor = personService.create(actor, new PersonWriteRequest(null, false));
    PersonVersion creditor = personService.create(actor, new PersonWriteRequest(null, false));

    assertThrows(
        IllegalArgumentException.class,
        () ->
            boonService.createEnriched(
                actor,
                new BoonWriteRequest(
                    debtor.entityId(),
                    creditor.entityId(),
                    boonTypeId,
                    OffsetDateTime.parse("2026-03-20T14:00:00Z"),
                    OffsetDateTime.parse("2026-03-19T14:00:00Z"),
                    null,
                    false)));
  }

  private AuthenticatedUser insertUser(String username) {
    UUID userId = UUID.randomUUID();

    dsl.insertInto(table(name("users")))
        .columns(
            field(name("id")),
            field(name("username")),
            field(name("display_name")),
            field(name("language_id")),
            field(name("password_hash")),
            field(name("active")))
        .values(userId, username, username, "EN", "hashed", true)
        .execute();

    return new AuthenticatedUser(userId, username, username, "EN", Set.of());
  }

  private UUID insertIndexBoon(String name, short size) {
    UUID id = UUID.randomUUID();
    dsl.insertInto(table(name("index_boon")))
        .columns(field(name("id")), field(name("name")), field(name("size")))
        .values(id, name, size)
        .execute();
    return id;
  }
}
