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
import nl.sol.vampiredatabase.info.model.InfoWriteRequest;
import nl.sol.vampiredatabase.info.service.InfoService;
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
  private final InfoService infoService;

  BoonServiceTest(
      DSLContext dsl,
      BoonService boonService,
      PersonService personService,
      InfoService infoService) {
    this.dsl = dsl;
    this.boonService = boonService;
    this.personService = personService;
    this.infoService = infoService;
  }

  @BeforeEach
  void setUp() {
    dsl.deleteFrom(table(name("boon"))).execute();
    dsl.deleteFrom(table(name("metadata"))).execute();
    dsl.deleteFrom(table(name("note"))).execute();
    dsl.deleteFrom(table(name("event_participant"))).execute();
    dsl.deleteFrom(table(name("translations_info"))).execute();
    dsl.deleteFrom(table(name("translations_tags"))).execute();
    dsl.deleteFrom(table(name("translations_category"))).execute();
    dsl.deleteFrom(table(name("translations_site_elements"))).execute();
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
    AuthenticatedUser actor = insertUser("keeper", Set.of("Keeper"), null);
    UUID firstNameInfoId = insertIndexInfo("First name", true, 1);
    UUID boonTypeId = insertIndexBoon("test_minor", (short) 1);

    PersonVersion debtor = personService.create(actor, new PersonWriteRequest(null, false));
    PersonVersion creditor = personService.create(actor, new PersonWriteRequest(null, false));
    infoService.create(
        actor,
        new InfoWriteRequest(firstNameInfoId, "Debtor Name", debtor.entityId(), null, false));
    infoService.create(
        actor,
        new InfoWriteRequest(firstNameInfoId, "Creditor Name", creditor.entityId(), null, false));

    OffsetDateTime grantedAt = OffsetDateTime.parse("2026-03-20T12:00:00Z");
    EnrichedBoon created =
        boonService.createEnriched(
            actor,
            new BoonWriteRequest(
                debtor.entityId(), creditor.entityId(), boonTypeId, grantedAt, null, null, false));

    assertNotNull(created.boon().id());
    assertNotNull(created.boon().entityId());
    assertEquals(actor.id(), created.boon().createdByUserId());
    assertEquals(boonTypeId, created.indexBoon().id());
    assertEquals("test_minor", created.indexBoon().name());
    assertTrue(created.debtor().isPresent());
    assertTrue(created.creditor().isPresent());
    assertEquals("Debtor Name", created.debtor().orElseThrow().displayName());
    assertEquals("Creditor Name", created.creditor().orElseThrow().displayName());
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
    assertThrows(
        java.util.NoSuchElementException.class,
        () -> boonService.getById(actor, created.boon().id()));
  }

  @Test
  void privateBoonsAreOnlyVisibleToTheirCreator() {
    AuthenticatedUser owner = insertUser("owner", Set.of("Keeper"), null);
    AuthenticatedUser other = insertUser("other", Set.of(), null);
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
    AuthenticatedUser actor = insertUser("validator", Set.of("Keeper"), null);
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

  @Test
  void debtorAndCreditorCanAlwaysSeeTheirOwnBoons() {
    UUID securityTagId = insertSecurityTag("keeper_security");
    AuthenticatedUser keeper = insertUser("keeper_owner", Set.of("Keeper"), null);
    dsl.insertInto(table(name("user_data_security")))
        .columns(field(name("id")), field(name("user_id")), field(name("index_data_security_id")))
        .values(UUID.randomUUID(), keeper.id(), securityTagId)
        .execute();
    UUID boonTypeId = insertIndexBoon("test_owned_boon", (short) 2);

    PersonVersion debtor = personService.create(keeper, new PersonWriteRequest(null, false));
    PersonVersion creditor = personService.create(keeper, new PersonWriteRequest(null, false));

    EnrichedBoon created =
        boonService.createEnriched(
            keeper,
            new BoonWriteRequest(
                debtor.entityId(),
                creditor.entityId(),
                boonTypeId,
                OffsetDateTime.parse("2026-03-20T15:00:00Z"),
                null,
                securityTagId,
                false));

    AuthenticatedUser debtorUser = insertUser("debtor_user", Set.of(), debtor.entityId());
    AuthenticatedUser creditorUser = insertUser("creditor_user", Set.of(), creditor.entityId());

    assertEquals(1, boonService.listByPerson(debtorUser, debtor.entityId()).size());
    assertEquals(1, boonService.listByPerson(creditorUser, creditor.entityId()).size());
    assertEquals(
        created.boon().entityId(),
        boonService.getById(debtorUser, created.boon().entityId()).boon().entityId());
    assertEquals(
        created.boon().entityId(),
        boonService.getById(creditorUser, created.boon().entityId()).boon().entityId());
  }

  @Test
  void usersWithoutKeeperOrAdminCannotEditBoons() {
    AuthenticatedUser actor = insertUser("non_keeper", Set.of(), null);
    UUID boonTypeId = insertIndexBoon("test_forbidden_boon", (short) 1);
    PersonVersion debtor =
        personService.create(
            insertUser("seed_keeper", Set.of("Keeper"), null), new PersonWriteRequest(null, false));
    PersonVersion creditor =
        personService.create(
            insertUser("seed_keeper_2", Set.of("Keeper"), null),
            new PersonWriteRequest(null, false));

    assertThrows(
        SecurityException.class,
        () ->
            boonService.createEnriched(
                actor,
                new BoonWriteRequest(
                    debtor.entityId(),
                    creditor.entityId(),
                    boonTypeId,
                    OffsetDateTime.parse("2026-03-20T14:00:00Z"),
                    null,
                    null,
                    false)));
  }

  private AuthenticatedUser insertUser(
      String username, Set<String> permissions, UUID personEntityId) {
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

    return new AuthenticatedUser(
        userId, username, username, "EN", personEntityId, "business", true, permissions);
  }

  private UUID insertIndexBoon(String name, short size) {
    UUID id = UUID.randomUUID();
    dsl.insertInto(table(name("index_boon")))
        .columns(field(name("id")), field(name("name")), field(name("size")))
        .values(id, name, size)
        .execute();
    return id;
  }

  private UUID insertIndexInfo(String name, boolean baseInfo, int viewOrder) {
    UUID id = UUID.randomUUID();
    dsl.insertInto(table(name("index_info")))
        .columns(
            field(name("id")),
            field(name("name")),
            field(name("base_info")),
            field(name("view_order")))
        .values(id, name, baseInfo, viewOrder)
        .execute();
    return id;
  }

  private UUID insertSecurityTag(String securityName) {
    UUID id = UUID.randomUUID();
    dsl.insertInto(table(name("index_data_security")))
        .columns(field(name("id")), field(name("name")))
        .values(id, securityName)
        .execute();
    return id;
  }
}
