package nl.sol.vampiredatabase.auth.repository;

import static nl.sol.vampiredatabase.jooq.Tables.INDEX_DATA_SECURITY;
import static nl.sol.vampiredatabase.jooq.Tables.INDEX_USER_PERMISSION;
import static nl.sol.vampiredatabase.jooq.Tables.USER_DATA_SECURITY;
import static nl.sol.vampiredatabase.jooq.Tables.USER_PERMISSION;
import static nl.sol.vampiredatabase.jooq.Tables.USERS;

import jakarta.enterprise.context.ApplicationScoped;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import nl.sol.vampiredatabase.auth.model.UserProfile;
import nl.sol.vampiredatabase.auth.model.UserUpsertCommand;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.impl.DSL;
import org.jooq.impl.SQLDataType;
import org.jooq.Record;

@ApplicationScoped
public class UserRepository {

  private static final Field<UUID> USERS_PERSON_ENTITY_ID =
      DSL.field(DSL.name("users", "person_entity_id"), SQLDataType.UUID);
  private static final Field<String> USERS_STYLESHEET =
      DSL.field(DSL.name("users", "stylesheet"), SQLDataType.CLOB);

  private final DSLContext dsl;

  public UserRepository(DSLContext dsl) {
    this.dsl = dsl;
  }

  public Optional<UserProfile> findById(UUID id) {
    return dsl.select(
            USERS.ID,
            USERS.USERNAME,
            USERS.DISPLAY_NAME,
            USERS.EMAIL,
            USERS.LANGUAGE_ID,
            USERS_PERSON_ENTITY_ID,
            USERS.ESCAPE_WEBSITE,
            USERS_STYLESHEET,
            USERS.ACTIVE)
        .from(USERS)
        .where(USERS.ID.eq(id))
        .fetchOptional(this::mapProfile);
  }

  public java.util.List<UserProfile> findAll() {
    return dsl.select(
            USERS.ID,
            USERS.USERNAME,
            USERS.DISPLAY_NAME,
            USERS.EMAIL,
            USERS.LANGUAGE_ID,
            USERS_PERSON_ENTITY_ID,
            USERS.ESCAPE_WEBSITE,
            USERS_STYLESHEET,
            USERS.ACTIVE)
        .from(USERS)
        .orderBy(USERS.USERNAME.asc())
        .fetch(this::mapProfile);
  }

  public UserProfile insert(UserUpsertCommand command) {
    UUID id = UUID.randomUUID();
    dsl.insertInto(USERS)
        .columns(
            USERS.ID,
            USERS.USERNAME,
            USERS.DISPLAY_NAME,
            USERS.EMAIL,
            USERS.LANGUAGE_ID,
            USERS_PERSON_ENTITY_ID,
            USERS.ESCAPE_WEBSITE,
            USERS_STYLESHEET,
            USERS.PASSWORD_HASH,
            USERS.ACTIVE)
        .values(
            id,
            command.username(),
            command.displayName(),
            command.email(),
            command.languageId(),
            command.personEntityId(),
            command.escapeWebsite(),
            command.stylesheet(),
            command.passwordHash(),
            command.active())
        .execute();
    return findById(id).orElseThrow();
  }

  public UserProfile update(UUID id, UserUpsertCommand command) {
    boolean updated =
        dsl.update(USERS)
                .set(USERS.USERNAME, command.username())
                .set(USERS.DISPLAY_NAME, command.displayName())
                .set(USERS.EMAIL, command.email())
                .set(USERS.LANGUAGE_ID, command.languageId())
                .set(USERS_PERSON_ENTITY_ID, command.personEntityId())
                .set(USERS.ESCAPE_WEBSITE, command.escapeWebsite())
                .set(USERS_STYLESHEET, command.stylesheet())
                .set(USERS.PASSWORD_HASH, command.passwordHash())
                .set(USERS.ACTIVE, command.active())
                .where(USERS.ID.eq(id))
                .execute()
            == 1;

    if (!updated) {
      return null;
    }

    return findById(id).orElseThrow();
  }

  public boolean delete(UUID id) {
    return dsl.deleteFrom(USERS).where(USERS.ID.eq(id)).execute() == 1;
  }

  public Optional<UserProfile> findByUsername(String username) {
    if (username == null || username.isBlank()) {
      return Optional.empty();
    }
    return dsl.select(
            USERS.ID,
            USERS.USERNAME,
            USERS.DISPLAY_NAME,
            USERS.EMAIL,
            USERS.LANGUAGE_ID,
            USERS_PERSON_ENTITY_ID,
            USERS.ESCAPE_WEBSITE,
            USERS_STYLESHEET,
            USERS.ACTIVE)
        .from(USERS)
        .where(USERS.USERNAME.eq(username.trim()))
        .fetchOptional(this::mapProfile);
  }

  public int countAdminUsersExcluding(UUID userId, String adminPermissionName) {
    return dsl.fetchCount(
        dsl.select(USERS.ID)
            .from(USERS)
            .leftJoin(USER_PERMISSION)
            .on(USERS.ID.eq(USER_PERMISSION.USER_ID))
            .leftJoin(INDEX_USER_PERMISSION)
            .on(USER_PERMISSION.INDEX_USER_PERMISSION_ID.eq(INDEX_USER_PERMISSION.ID))
            .where(INDEX_USER_PERMISSION.NAME.eq(adminPermissionName))
            .and(USERS.ID.ne(userId)));
  }

  public Optional<String> findPasswordHashById(UUID id) {
    return dsl.select(USERS.PASSWORD_HASH).from(USERS).where(USERS.ID.eq(id)).fetchOptional(USERS.PASSWORD_HASH);
  }

  public long countUsers() {
    return dsl.fetchCount(USERS);
  }

  public boolean existsByUsername(String username) {
    if (username == null || username.isBlank()) {
      return false;
    }
    return dsl.fetchExists(
        dsl.selectOne().from(USERS).where(USERS.USERNAME.eq(username.trim())));
  }

  public Set<String> findPermissionNamesByUserId(UUID userId) {
    return new LinkedHashSet<>(
        dsl.select(INDEX_USER_PERMISSION.NAME)
            .from(USER_PERMISSION)
            .join(INDEX_USER_PERMISSION)
            .on(USER_PERMISSION.INDEX_USER_PERMISSION_ID.eq(INDEX_USER_PERMISSION.ID))
            .where(USER_PERMISSION.USER_ID.eq(userId))
            .orderBy(INDEX_USER_PERMISSION.NAME.asc())
            .fetch(INDEX_USER_PERMISSION.NAME));
  }

  public Set<UUID> findDataSecurityIdsByUserId(UUID userId) {
    return new LinkedHashSet<>(
        dsl.select(USER_DATA_SECURITY.INDEX_DATA_SECURITY_ID)
            .from(USER_DATA_SECURITY)
            .where(USER_DATA_SECURITY.USER_ID.eq(userId))
            .orderBy(USER_DATA_SECURITY.INDEX_DATA_SECURITY_ID.asc())
            .fetch(USER_DATA_SECURITY.INDEX_DATA_SECURITY_ID));
  }

  public int countPermissionsByName(Set<String> permissionNames) {
    if (permissionNames.isEmpty()) {
      return 0;
    }
    return dsl.fetchCount(
        INDEX_USER_PERMISSION, INDEX_USER_PERMISSION.NAME.in(permissionNames));
  }

  public int countDataSecurityIds(Set<UUID> dataSecurityIds) {
    if (dataSecurityIds.isEmpty()) {
      return 0;
    }
    return dsl.fetchCount(
        INDEX_DATA_SECURITY, INDEX_DATA_SECURITY.ID.in(dataSecurityIds));
  }

  public void ensurePermissionExists(String permissionName) {
    dsl.insertInto(INDEX_USER_PERMISSION)
        .columns(INDEX_USER_PERMISSION.ID, INDEX_USER_PERMISSION.NAME)
        .values(UUID.randomUUID(), permissionName)
        .onConflict(INDEX_USER_PERMISSION.NAME)
        .doNothing()
        .execute();
  }

  public java.util.List<String> findAllPermissionNames() {
    return dsl.select(INDEX_USER_PERMISSION.NAME)
        .from(INDEX_USER_PERMISSION)
        .orderBy(INDEX_USER_PERMISSION.NAME.asc())
        .fetch(INDEX_USER_PERMISSION.NAME);
  }

  public java.util.Map<String, UUID> findAllDataSecurityByName() {
    return dsl.select(INDEX_DATA_SECURITY.ID, INDEX_DATA_SECURITY.NAME)
        .from(INDEX_DATA_SECURITY)
        .orderBy(INDEX_DATA_SECURITY.NAME.asc())
        .fetchMap(INDEX_DATA_SECURITY.NAME, INDEX_DATA_SECURITY.ID);
  }

  public void replacePermissions(UUID userId, Set<String> permissionNames) {
    dsl.deleteFrom(USER_PERMISSION).where(USER_PERMISSION.USER_ID.eq(userId)).execute();

    if (permissionNames.isEmpty()) {
      return;
    }

    dsl.insertInto(USER_PERMISSION)
        .columns(USER_PERMISSION.ID, USER_PERMISSION.USER_ID, USER_PERMISSION.INDEX_USER_PERMISSION_ID)
        .select(
            dsl.select(
                DSL.field("gen_random_uuid()", UUID.class),
                DSL.val(userId),
                INDEX_USER_PERMISSION.ID)
                .from(INDEX_USER_PERMISSION)
                .where(INDEX_USER_PERMISSION.NAME.in(permissionNames)))
        .execute();
  }

  public void replaceDataSecurityIds(UUID userId, Set<UUID> dataSecurityIds) {
    dsl.deleteFrom(USER_DATA_SECURITY).where(USER_DATA_SECURITY.USER_ID.eq(userId)).execute();

    if (dataSecurityIds.isEmpty()) {
      return;
    }

    dsl.insertInto(USER_DATA_SECURITY)
        .columns(
            USER_DATA_SECURITY.ID,
            USER_DATA_SECURITY.USER_ID,
            USER_DATA_SECURITY.INDEX_DATA_SECURITY_ID)
        .valuesOfRows(
            dataSecurityIds.stream()
                .map(id -> DSL.row(UUID.randomUUID(), userId, id))
                .toList())
        .execute();
  }

  private UserProfile mapProfile(Record record) {
    return new UserProfile(
        record.get(USERS.ID),
        record.get(USERS.USERNAME),
        record.get(USERS.DISPLAY_NAME),
        record.get(USERS.EMAIL),
        record.get(USERS.LANGUAGE_ID),
        record.get(USERS_PERSON_ENTITY_ID),
        record.get(USERS.ESCAPE_WEBSITE),
        record.get(USERS_STYLESHEET),
        Boolean.TRUE.equals(record.get(USERS.ACTIVE)));
  }
}
