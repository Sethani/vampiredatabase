package nl.sol.vampiredatabase.common.versioning;

import static nl.sol.vampiredatabase.jooq.Tables.METADATA;
import static nl.sol.vampiredatabase.jooq.Tables.USERS;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import nl.sol.vampiredatabase.common.metadata.Edit;
import nl.sol.vampiredatabase.common.metadata.VersionedMetadataQuery;
import nl.sol.vampiredatabase.jooq.tables.Users;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.Record;
import org.jooq.Table;
import org.jooq.impl.DSL;
import org.jooq.impl.SQLDataType;

public abstract class AbstractVersionedTableRepository<
        T extends VersionedEntity, W extends VersionedWriteRequest>
    implements VersionedAggregateRepository<T, W> {

  private VersionedMetadataQuery versionedMetadataQuery;
  private String itemType;
  private Table<?> table;
  private Field<UUID> versionIdField;
  private Field<UUID> entityIdField;
  private Field<Boolean> currentIndField;
  private Field<Boolean> privacyIndField;
  private final Users lastEditUser = USERS.as("last_edit_user");
  private final Users nextEditUser = USERS.as("next_edit_user");
  private final Field<String> lastEditDisplayName =
      DSL.coalesce(lastEditUser.DISPLAY_NAME, lastEditUser.USERNAME).as("last_edit_display_name");
  private final Field<String> nextEditDisplayName =
      DSL.coalesce(nextEditUser.DISPLAY_NAME, nextEditUser.USERNAME).as("next_edit_display_name");
  private final Field<Boolean> isFirstAlias = DSL.field(DSL.name("is_first"), SQLDataType.BOOLEAN);
  private final Field<UUID> createdChangeSetIdField =
      DSL.field(DSL.name("metadata", "created_change_set_id"), SQLDataType.UUID);
  private final Field<UUID> createdRollbackGroupIdField =
      rollbackGroupIdField(createdChangeSetIdField).as("created_rollback_group_id");
  private final Field<UUID> createdHistoryGroupIdField =
      historyGroupIdField(createdChangeSetIdField).as("created_history_group_id");
  private final Field<UUID> deletedChangeSetIdField =
      DSL.field(DSL.name("metadata", "deleted_change_set_id"), SQLDataType.UUID);
  private final Field<UUID> deletedRollbackGroupIdField =
      rollbackGroupIdField(deletedChangeSetIdField).as("deleted_rollback_group_id");
  private final Field<UUID> deletedHistoryGroupIdField =
      historyGroupIdField(deletedChangeSetIdField).as("deleted_history_group_id");

  protected AbstractVersionedTableRepository() {}

  protected AbstractVersionedTableRepository(
      VersionedMetadataQuery versionedMetadataQuery,
      String itemType,
      Table<?> table,
      Field<UUID> versionIdField,
      Field<UUID> entityIdField,
      Field<Boolean> currentIndField,
      Field<Boolean> privacyIndField) {
    this.versionedMetadataQuery = versionedMetadataQuery;
    this.itemType = itemType;
    this.table = table;
    this.versionIdField = versionIdField;
    this.entityIdField = entityIdField;
    this.currentIndField = currentIndField;
    this.privacyIndField = privacyIndField;
  }

  @Override
  public UUID insertVersion(DSLContext dsl, UUID entityId, W request) {
    UUID versionId = UUID.randomUUID();
    VersionedInsertSpec insertSpec = insertSpec(dsl, versionId, entityId, request);

    dsl.insertInto(insertSpec.table())
        .columns(insertSpec.columns())
        .values(insertSpec.values())
        .execute();

    return versionId;
  }

  @Override
  public Optional<T> findCurrentByEntityId(DSLContext dsl, UUID entityId, UUID callerUserId) {
    Record record =
        dsl.select(selectFields())
            .from(table)
            .join(METADATA)
            .on(versionedMetadataQuery.isCurrentVersion(itemType, versionIdField))
            .leftJoin(lastEditUser)
            .on(lastEditUser.ID.eq(METADATA.CREATED_BY))
            .leftJoin(nextEditUser)
            .on(nextEditUser.ID.eq(METADATA.DELETED_BY))
            .where(entityIdField.eq(entityId))
            .and(currentIndField.eq(true))
            .and(visibleTo(callerUserId))
            .fetchOne();

    return Optional.ofNullable(record).map(this::mapRecord);
  }

  @Override
  public Optional<T> findByEntityIdAt(
      DSLContext dsl, UUID entityId, OffsetDateTime timestamp, UUID callerUserId) {
    Record record =
        dsl.select(selectFields())
            .from(table)
            .join(METADATA)
            .on(versionedMetadataQuery.isVisibleAt(itemType, versionIdField, timestamp))
            .leftJoin(lastEditUser)
            .on(lastEditUser.ID.eq(METADATA.CREATED_BY))
            .leftJoin(nextEditUser)
            .on(nextEditUser.ID.eq(METADATA.DELETED_BY))
            .where(entityIdField.eq(entityId))
            .and(visibleTo(callerUserId))
            .orderBy(METADATA.SEEN_FROM.desc())
            .fetchOne();

    return Optional.ofNullable(record).map(this::mapRecord);
  }

  @Override
  public List<T> findVersionsBetween(
      DSLContext dsl, UUID entityId, OffsetDateTime from, OffsetDateTime until, UUID callerUserId) {
    return dsl.select(selectFields())
        .from(table)
        .join(METADATA)
        .on(versionedMetadataQuery.overlaps(itemType, versionIdField, from, until))
        .leftJoin(lastEditUser)
        .on(lastEditUser.ID.eq(METADATA.CREATED_BY))
        .leftJoin(nextEditUser)
        .on(nextEditUser.ID.eq(METADATA.DELETED_BY))
        .where(entityIdField.eq(entityId))
        .and(visibleTo(callerUserId))
        .orderBy(METADATA.SEEN_FROM.asc())
        .fetch(this::mapRecord);
  }

  protected final List<T> findCurrentByRelation(
      DSLContext dsl, Field<UUID> relationField, UUID relationId, UUID callerUserId) {
    return dsl.select(selectFields())
        .from(table)
        .join(METADATA)
        .on(versionedMetadataQuery.isCurrentVersion(itemType, versionIdField))
        .leftJoin(lastEditUser)
        .on(lastEditUser.ID.eq(METADATA.CREATED_BY))
        .leftJoin(nextEditUser)
        .on(nextEditUser.ID.eq(METADATA.DELETED_BY))
        .where(relationField.eq(relationId))
        .and(currentIndField.eq(true))
        .and(visibleTo(callerUserId))
        .orderBy(METADATA.SEEN_FROM.asc())
        .fetch(this::mapRecord);
  }

  protected final List<T> findByRelationAt(
      DSLContext dsl,
      Field<UUID> relationField,
      UUID relationId,
      OffsetDateTime timestamp,
      UUID callerUserId) {
    return dsl.select(selectFields())
        .from(table)
        .join(METADATA)
        .on(versionedMetadataQuery.isVisibleAt(itemType, versionIdField, timestamp))
        .leftJoin(lastEditUser)
        .on(lastEditUser.ID.eq(METADATA.CREATED_BY))
        .leftJoin(nextEditUser)
        .on(nextEditUser.ID.eq(METADATA.DELETED_BY))
        .where(relationField.eq(relationId))
        .and(visibleTo(callerUserId))
        .orderBy(METADATA.SEEN_FROM.asc())
        .fetch(this::mapRecord);
  }

  protected final List<T> findAllByRelation(
      DSLContext dsl, Field<UUID> relationField, UUID relationId, UUID callerUserId) {
    return dsl.select(selectFields())
        .from(table)
        .join(METADATA)
        .on(METADATA.ITEM_TYPE.eq(itemType))
        .and(METADATA.ITEM_ID.eq(versionIdField.cast(METADATA.ITEM_ID.getDataType())))
        .leftJoin(lastEditUser)
        .on(lastEditUser.ID.eq(METADATA.CREATED_BY))
        .leftJoin(nextEditUser)
        .on(nextEditUser.ID.eq(METADATA.DELETED_BY))
        .where(relationField.eq(relationId))
        .and(visibleTo(callerUserId))
        .orderBy(METADATA.SEEN_FROM.asc())
        .fetch(this::mapRecord);
  }

  @Override
  public boolean markNotCurrent(DSLContext dsl, UUID versionId) {
    return dsl.update(table)
            .set(currentIndField, false)
            .where(versionIdField.eq(versionId))
            .and(currentIndField.eq(true))
            .execute()
        == 1;
  }

  @Override
  public Set<UUID> findGrantedSecurityTags(DSLContext dsl, UUID userId) {
    return Set.of();
  }

  protected final Field<UUID> versionIdField() {
    return versionIdField;
  }

  protected final Field<UUID> entityIdField() {
    return entityIdField;
  }

  protected static Field<UUID> uuidField(String tableName, String fieldName) {
    return DSL.field(DSL.name(tableName, fieldName), SQLDataType.UUID);
  }

  protected static Field<UUID> uuidField(String fieldName) {
    return DSL.field(DSL.name(fieldName), SQLDataType.UUID);
  }

  protected static Field<Boolean> booleanField(String tableName, String fieldName) {
    return DSL.field(DSL.name(tableName, fieldName), SQLDataType.BOOLEAN);
  }

  protected static Field<Boolean> booleanField(String fieldName) {
    return DSL.field(DSL.name(fieldName), SQLDataType.BOOLEAN);
  }

  protected VersionedInsertSpec insertSpec(
      DSLContext dsl, UUID versionId, UUID entityId, W request) {
    return insertSpec(versionId, entityId, request);
  }

  protected VersionedInsertSpec insertSpec(UUID versionId, UUID entityId, W request) {
    throw new UnsupportedOperationException("Repository must implement an insert specification");
  }

  protected final Field<?>[] versionedSelectFields(Field<?>... entityFields) {
    Field<?>[] fields = new Field<?>[entityFields.length + 14];
    System.arraycopy(entityFields, 0, fields, 0, entityFields.length);
    fields[entityFields.length] = METADATA.SEEN_FROM;
    fields[entityFields.length + 1] = createdHistoryGroupIdField;
    fields[entityFields.length + 2] = createdRollbackGroupIdField;
    fields[entityFields.length + 3] = createdChangeSetIdField;
    fields[entityFields.length + 4] = METADATA.CREATED_BY;
    fields[entityFields.length + 5] = lastEditUser.USERNAME;
    fields[entityFields.length + 6] = lastEditDisplayName;
    fields[entityFields.length + 7] = METADATA.SEEN_UNTIL;
    fields[entityFields.length + 8] = deletedHistoryGroupIdField;
    fields[entityFields.length + 9] = deletedRollbackGroupIdField;
    fields[entityFields.length + 10] = deletedChangeSetIdField;
    fields[entityFields.length + 11] = METADATA.DELETED_BY;
    fields[entityFields.length + 12] = nextEditUser.USERNAME;
    fields[entityFields.length + 13] = nextEditDisplayName;
    return appendIsFirstField(fields);
  }

  private Field<?>[] appendIsFirstField(Field<?>[] fields) {
    Field<?>[] withIsFirst = new Field<?>[fields.length + 1];
    System.arraycopy(fields, 0, withIsFirst, 0, fields.length);
    withIsFirst[fields.length] = isFirstSelectField();
    return withIsFirst;
  }

  protected final Optional<Edit> nextEdit(Record record) {
    OffsetDateTime editedAt = record.get(METADATA.SEEN_UNTIL);
    UUID userId = record.get(METADATA.DELETED_BY);
    if (editedAt == null || userId == null || versionedMetadataQuery.openEnded().equals(editedAt)) {
      return Optional.empty();
    }

    return Optional.of(
        new Edit(
            editedAt,
            record.get(deletedHistoryGroupIdField),
            record.get(deletedRollbackGroupIdField),
            record.get(deletedChangeSetIdField),
            userId,
            record.get(nextEditUser.USERNAME),
            record.get(nextEditDisplayName)));
  }

  protected final boolean isFirst(Record record) {
    return Boolean.TRUE.equals(record.get(isFirstAlias));
  }

  protected final OffsetDateTime openEnded() {
    return versionedMetadataQuery.openEnded();
  }

  protected final Users lastEditUser() {
    return lastEditUser;
  }

  protected final Users nextEditUser() {
    return nextEditUser;
  }

  protected final Field<UUID> lastEditUserIdField() {
    return DSL.field(DSL.name("last_edit_user", "id"), SQLDataType.UUID);
  }

  protected final Field<UUID> nextEditUserIdField() {
    return DSL.field(DSL.name("next_edit_user", "id"), SQLDataType.UUID);
  }

  private Field<Boolean> isFirstSelectField() {
    return METADATA.SEEN_FROM.eq(firstSeenFromSubquery()).as(isFirstAlias);
  }

  private org.jooq.Select<? extends org.jooq.Record1<OffsetDateTime>> firstSeenFromSubquery() {
    Table<?> previousVersion = table.as("previous_version");
    Table<?> previousMetadata = METADATA.as("previous_metadata");
    Field<UUID> previousVersionIdField = uuidField("previous_version", versionIdField.getName());
    Field<UUID> previousEntityIdField = uuidField("previous_version", entityIdField.getName());
    Field<UUID> previousMetadataItemId =
        DSL.field(DSL.name("previous_metadata", "item_id"), SQLDataType.UUID);
    Field<String> previousMetadataItemType =
        DSL.field(DSL.name("previous_metadata", "item_type"), SQLDataType.VARCHAR);
    Field<OffsetDateTime> previousMetadataSeenFrom =
        DSL.field(DSL.name("previous_metadata", "seen_from"), SQLDataType.TIMESTAMPWITHTIMEZONE);

    return DSL.select(DSL.min(previousMetadataSeenFrom))
        .from(previousVersion)
        .join(previousMetadata)
        .on(previousMetadataItemType.eq(itemType))
        .and(previousMetadataItemId.eq(previousVersionIdField))
        .where(previousEntityIdField.eq(entityIdField));
  }

  private Field<UUID> rollbackGroupIdField(Field<UUID> changeSetIdField) {
    Table<?> changeSet = DSL.table(DSL.name("change_set"));
    Field<UUID> id = DSL.field(DSL.name("change_set", "id"), SQLDataType.UUID);
    Field<UUID> rollbackGroupId =
        DSL.field(DSL.name("change_set", "rollback_group_id"), SQLDataType.UUID);

    return DSL.select(rollbackGroupId).from(changeSet).where(id.eq(changeSetIdField)).asField();
  }

  private Field<UUID> historyGroupIdField(Field<UUID> changeSetIdField) {
    Table<?> changeSet = DSL.table(DSL.name("change_set"));
    Table<?> rollbackGroup = DSL.table(DSL.name("rollback_group"));
    Field<UUID> changeSetId = DSL.field(DSL.name("change_set", "id"), SQLDataType.UUID);
    Field<UUID> rollbackGroupId =
        DSL.field(DSL.name("change_set", "rollback_group_id"), SQLDataType.UUID);
    Field<UUID> rollbackGroupHistoryGroupId =
        DSL.field(DSL.name("rollback_group", "history_group_id"), SQLDataType.UUID);
    Field<UUID> rollbackGroupTableId =
        DSL.field(DSL.name("rollback_group", "id"), SQLDataType.UUID);

    return DSL.select(rollbackGroupHistoryGroupId)
        .from(changeSet)
        .join(rollbackGroup)
        .on(rollbackGroupTableId.eq(rollbackGroupId))
        .where(changeSetId.eq(changeSetIdField))
        .asField();
  }

  protected final Edit lastEdit(Record record) {
    return new Edit(
        record.get(METADATA.SEEN_FROM),
        record.get(createdHistoryGroupIdField),
        record.get(createdRollbackGroupIdField),
        record.get(createdChangeSetIdField),
        record.get(METADATA.CREATED_BY),
        record.get(lastEditUser.USERNAME),
        record.get(lastEditDisplayName));
  }

  protected final Condition visibleTo(UUID callerUserId) {
    if (privacyIndField == null) {
      return DSL.trueCondition();
    }
    return privacyIndField
        .eq(false)
        .or(METADATA.CREATED_BY.eq(callerUserId))
        .or(ownerPermissionCondition(callerUserId));
  }

  private Condition ownerPermissionCondition(UUID callerUserId) {
    if (callerUserId == null) {
      return DSL.falseCondition();
    }

    Table<?> userPermission = DSL.table(DSL.name("user_permission"));
    Table<?> indexUserPermission = DSL.table(DSL.name("index_user_permission"));
    Field<UUID> userPermissionUserId =
        DSL.field(DSL.name("user_permission", "user_id"), SQLDataType.UUID);
    Field<UUID> userPermissionPermissionId =
        DSL.field(DSL.name("user_permission", "index_user_permission_id"), SQLDataType.UUID);
    Field<UUID> indexUserPermissionId =
        DSL.field(DSL.name("index_user_permission", "id"), SQLDataType.UUID);
    Field<String> indexUserPermissionName =
        DSL.field(DSL.name("index_user_permission", "name"), SQLDataType.VARCHAR);

    return DSL.exists(
        DSL.selectOne()
            .from(userPermission)
            .join(indexUserPermission)
            .on(userPermissionPermissionId.eq(indexUserPermissionId))
            .where(userPermissionUserId.eq(callerUserId))
            .and(indexUserPermissionName.eq("Owner")));
  }

  protected abstract Field<?>[] selectFields();

  protected abstract T mapRecord(Record record);
}
