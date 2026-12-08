package nl.sol.vampiredatabase.person.service;

import static nl.sol.vampiredatabase.jooq.Tables.METADATA;

import jakarta.enterprise.context.ApplicationScoped;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import nl.sol.vampiredatabase.common.metadata.MetadataRepository;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.Record2;
import org.jooq.impl.DSL;
import org.jooq.impl.SQLDataType;

@ApplicationScoped
public class PersonRollbackService {

  private static final Field<UUID> CREATED_CHANGE_SET_ID =
      DSL.field(DSL.name("metadata", "created_change_set_id"), SQLDataType.UUID);
  private static final Field<UUID> DELETED_CHANGE_SET_ID =
      DSL.field(DSL.name("metadata", "deleted_change_set_id"), SQLDataType.UUID);
  private static final Field<UUID> CHANGE_SET_ID =
      DSL.field(DSL.name("change_set", "id"), SQLDataType.UUID);
  private static final Field<UUID> CHANGE_SET_ROLLBACK_GROUP_ID =
      DSL.field(DSL.name("change_set", "rollback_group_id"), SQLDataType.UUID);
  private static final Field<UUID> ROLLBACK_GROUP_ID =
      DSL.field(DSL.name("rollback_group", "id"), SQLDataType.UUID);
  private static final Field<UUID> ROLLBACK_GROUP_HISTORY_GROUP_ID =
      DSL.field(DSL.name("rollback_group", "history_group_id"), SQLDataType.UUID);
  private static final Field<UUID> ROLLBACK_GROUP_TARGET_ROLLBACK_GROUP_ID =
      DSL.field(DSL.name("rollback_group_target", "rollback_group_id"), SQLDataType.UUID);
  private static final Field<String> ROLLBACK_GROUP_TARGET_TYPE =
      DSL.field(DSL.name("rollback_group_target", "target_type"), SQLDataType.VARCHAR);
  private static final Field<UUID> ROLLBACK_GROUP_TARGET_ENTITY_ID =
      DSL.field(DSL.name("rollback_group_target", "target_entity_id"), SQLDataType.UUID);
  private static final Field<UUID> HISTORY_GROUP_ID =
      DSL.field(DSL.name("history_group", "id"), SQLDataType.UUID);
  private static final Field<OffsetDateTime> HISTORY_GROUP_OCCURRED_AT =
      DSL.field(DSL.name("history_group", "occurred_at"), SQLDataType.TIMESTAMPWITHTIMEZONE);

  private final DSLContext dsl;
  private final MetadataRepository metadataRepository;

  public PersonRollbackService(DSLContext dsl, MetadataRepository metadataRepository) {
    this.dsl = dsl;
    this.metadataRepository = metadataRepository;
  }

  public void rollbackTo(UUID personEntityId, OffsetDateTime timestamp) {
    dsl.transaction(
        configuration -> {
          DSLContext tx = configuration.dsl();
          List<UUID> rollbackGroupIds = findRollbackGroupIds(tx, personEntityId, timestamp);
          if (rollbackGroupIds.isEmpty()) {
            return;
          }

          List<UUID> changeSetIds = findChangeSetIds(tx, rollbackGroupIds);
          if (changeSetIds.isEmpty()) {
            deleteRollbackStructure(tx, rollbackGroupIds);
            return;
          }

          Map<String, Set<UUID>> deletedVersionIdsByType = findCreatedVersionIds(tx, changeSetIds);
          Map<String, Set<UUID>> reopenedVersionIdsByType =
              findReopenedVersionIds(tx, changeSetIds);

          deleteCreatedVersions(tx, deletedVersionIdsByType);
          reopenRolledBackVersions(tx, reopenedVersionIdsByType);
          refreshCurrentFlags(tx, unionByType(deletedVersionIdsByType, reopenedVersionIdsByType));
          deleteChangeSets(tx, changeSetIds);
          deleteRollbackStructure(tx, rollbackGroupIds);
        });
  }

  private List<UUID> findRollbackGroupIds(
      DSLContext tx, UUID personEntityId, OffsetDateTime timestamp) {
    return tx.select(ROLLBACK_GROUP_ID)
        .from(DSL.table(DSL.name("rollback_group")))
        .join(DSL.table(DSL.name("rollback_group_target")))
        .on(ROLLBACK_GROUP_TARGET_ROLLBACK_GROUP_ID.eq(ROLLBACK_GROUP_ID))
        .join(DSL.table(DSL.name("history_group")))
        .on(ROLLBACK_GROUP_HISTORY_GROUP_ID.eq(HISTORY_GROUP_ID))
        .where(ROLLBACK_GROUP_TARGET_TYPE.eq("person"))
        .and(ROLLBACK_GROUP_TARGET_ENTITY_ID.eq(personEntityId))
        .and(HISTORY_GROUP_OCCURRED_AT.gt(timestamp))
        .orderBy(HISTORY_GROUP_OCCURRED_AT.desc(), ROLLBACK_GROUP_ID.desc())
        .fetch(ROLLBACK_GROUP_ID);
  }

  private List<UUID> findChangeSetIds(DSLContext tx, List<UUID> rollbackGroupIds) {
    return tx.select(CHANGE_SET_ID)
        .from(DSL.table(DSL.name("change_set")))
        .where(CHANGE_SET_ROLLBACK_GROUP_ID.in(rollbackGroupIds))
        .fetch(CHANGE_SET_ID);
  }

  private Map<String, Set<UUID>> findCreatedVersionIds(DSLContext tx, List<UUID> changeSetIds) {
    return groupVersionIdsByType(
        tx.select(METADATA.ITEM_TYPE, METADATA.ITEM_ID)
            .from(METADATA)
            .where(CREATED_CHANGE_SET_ID.in(changeSetIds))
            .fetch());
  }

  private Map<String, Set<UUID>> findReopenedVersionIds(DSLContext tx, List<UUID> changeSetIds) {
    return groupVersionIdsByType(
        tx.select(METADATA.ITEM_TYPE, METADATA.ITEM_ID)
            .from(METADATA)
            .where(DELETED_CHANGE_SET_ID.in(changeSetIds))
            .and(CREATED_CHANGE_SET_ID.notIn(changeSetIds).or(CREATED_CHANGE_SET_ID.isNull()))
            .fetch());
  }

  private Map<String, Set<UUID>> groupVersionIdsByType(List<Record2<String, UUID>> records) {
    Map<String, Set<UUID>> versionIdsByType = new LinkedHashMap<>();
    for (Record2<String, UUID> record : records) {
      versionIdsByType
          .computeIfAbsent(record.value1(), ignored -> new LinkedHashSet<>())
          .add(record.value2());
    }
    return versionIdsByType;
  }

  private void deleteCreatedVersions(DSLContext tx, Map<String, Set<UUID>> versionIdsByType) {
    for (Map.Entry<String, Set<UUID>> entry : versionIdsByType.entrySet()) {
      if (entry.getValue().isEmpty()) {
        continue;
      }

      tx.deleteFrom(METADATA)
          .where(METADATA.ITEM_TYPE.eq(entry.getKey()))
          .and(METADATA.ITEM_ID.in(entry.getValue()))
          .execute();

      tx.deleteFrom(DSL.table(DSL.name(tableName(entry.getKey()))))
          .where(versionIdField(entry.getKey()).in(entry.getValue()))
          .execute();
    }
  }

  private void reopenRolledBackVersions(DSLContext tx, Map<String, Set<UUID>> versionIdsByType) {
    for (Map.Entry<String, Set<UUID>> entry : versionIdsByType.entrySet()) {
      if (entry.getValue().isEmpty()) {
        continue;
      }

      tx.update(METADATA)
          .set(METADATA.SEEN_UNTIL, metadataRepository.openEnded())
          .set(METADATA.DELETED_BY, (UUID) null)
          .set(DELETED_CHANGE_SET_ID, (UUID) null)
          .where(METADATA.ITEM_TYPE.eq(entry.getKey()))
          .and(METADATA.ITEM_ID.in(entry.getValue()))
          .execute();
    }
  }

  private void refreshCurrentFlags(DSLContext tx, Map<String, Set<UUID>> versionIdsByType) {
    for (Map.Entry<String, Set<UUID>> entry : versionIdsByType.entrySet()) {
      if (entry.getValue().isEmpty()) {
        continue;
      }

      String tableName = tableName(entry.getKey());
      Field<UUID> versionIdField = versionIdField(entry.getKey());
      Field<UUID> entityIdField = entityIdField(entry.getKey());
      Field<Boolean> currentIndField = currentIndField(entry.getKey());

      List<UUID> affectedEntityIds =
          tx.selectDistinct(entityIdField)
              .from(DSL.table(DSL.name(tableName)))
              .where(versionIdField.in(entry.getValue()))
              .fetch(entityIdField);

      if (affectedEntityIds.isEmpty()) {
        continue;
      }

      tx.update(DSL.table(DSL.name(tableName)))
          .set(currentIndField, false)
          .where(entityIdField.in(affectedEntityIds))
          .execute();

      List<UUID> currentVersionIds =
          tx.select(versionIdField)
              .from(DSL.table(DSL.name(tableName)))
              .join(METADATA)
              .on(METADATA.ITEM_TYPE.eq(entry.getKey()))
              .and(METADATA.ITEM_ID.eq(versionIdField))
              .where(entityIdField.in(affectedEntityIds))
              .and(METADATA.SEEN_UNTIL.eq(metadataRepository.openEnded()))
              .fetch(versionIdField);

      if (!currentVersionIds.isEmpty()) {
        tx.update(DSL.table(DSL.name(tableName)))
            .set(currentIndField, true)
            .where(versionIdField.in(currentVersionIds))
            .execute();
      }
    }
  }

  private Map<String, Set<UUID>> unionByType(
      Map<String, Set<UUID>> first, Map<String, Set<UUID>> second) {
    Map<String, Set<UUID>> union = new LinkedHashMap<>();
    for (Map.Entry<String, Set<UUID>> entry : first.entrySet()) {
      union.put(entry.getKey(), new LinkedHashSet<>(entry.getValue()));
    }
    for (Map.Entry<String, Set<UUID>> entry : second.entrySet()) {
      union
          .computeIfAbsent(entry.getKey(), ignored -> new LinkedHashSet<>())
          .addAll(entry.getValue());
    }
    return union;
  }

  private void deleteChangeSets(DSLContext tx, List<UUID> changeSetIds) {
    tx.deleteFrom(DSL.table(DSL.name("change_set")))
        .where(CHANGE_SET_ID.in(changeSetIds))
        .execute();
  }

  private void deleteRollbackStructure(DSLContext tx, List<UUID> rollbackGroupIds) {
    if (rollbackGroupIds.isEmpty()) {
      return;
    }

    List<UUID> historyGroupIds =
        tx.selectDistinct(ROLLBACK_GROUP_HISTORY_GROUP_ID)
            .from(DSL.table(DSL.name("rollback_group")))
            .where(ROLLBACK_GROUP_ID.in(rollbackGroupIds))
            .fetch(ROLLBACK_GROUP_HISTORY_GROUP_ID);

    tx.deleteFrom(DSL.table(DSL.name("rollback_group")))
        .where(ROLLBACK_GROUP_ID.in(rollbackGroupIds))
        .execute();

    if (!historyGroupIds.isEmpty()) {
      tx.deleteFrom(DSL.table(DSL.name("history_group")))
          .where(HISTORY_GROUP_ID.in(historyGroupIds))
          .and(
              DSL.notExists(
                  DSL.selectOne()
                      .from(DSL.table(DSL.name("rollback_group")))
                      .where(ROLLBACK_GROUP_HISTORY_GROUP_ID.eq(HISTORY_GROUP_ID))))
          .execute();
    }
  }

  private String tableName(String itemType) {
    return switch (itemType) {
      case "person" -> "person";
      case "info" -> "info";
      case "tag" -> "tag";
      case "boon" -> "boon";
      case "event" -> "event";
      case "event_participant" -> "event_participant";
      case "note" -> "note";
      default -> throw new IllegalArgumentException("Unsupported rollback item type: " + itemType);
    };
  }

  private Field<UUID> versionIdField(String itemType) {
    return DSL.field(DSL.name(tableName(itemType), "id"), SQLDataType.UUID);
  }

  private Field<UUID> entityIdField(String itemType) {
    return DSL.field(DSL.name(tableName(itemType), "entity_id"), SQLDataType.UUID);
  }

  private Field<Boolean> currentIndField(String itemType) {
    return DSL.field(DSL.name(tableName(itemType), "current_ind"), SQLDataType.BOOLEAN);
  }
}
