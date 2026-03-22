package nl.sol.vampiredatabase.common.metadata;

import static org.jooq.impl.SQLDataType.TIMESTAMPWITHTIMEZONE;

import jakarta.enterprise.context.ApplicationScoped;
import java.time.OffsetDateTime;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.Table;
import org.jooq.impl.DSL;

@ApplicationScoped
public class ChangeSetRepository {

  private static final Table<?> HISTORY_GROUP = DSL.table(DSL.name("history_group"));
  private static final Table<?> ROLLBACK_GROUP = DSL.table(DSL.name("rollback_group"));
  private static final Table<?> ROLLBACK_GROUP_TARGET =
      DSL.table(DSL.name("rollback_group_target"));
  private static final Table<?> CHANGE_SET = DSL.table(DSL.name("change_set"));

  private static final Field<UUID> HISTORY_GROUP_ID =
      DSL.field(DSL.name("history_group", "id"), org.jooq.impl.SQLDataType.UUID);
  private static final Field<OffsetDateTime> HISTORY_GROUP_OCCURRED_AT =
      DSL.field(DSL.name("history_group", "occurred_at"), TIMESTAMPWITHTIMEZONE);
  private static final Field<UUID> HISTORY_GROUP_ACTOR_USER_ID =
      DSL.field(DSL.name("history_group", "actor_user_id"), org.jooq.impl.SQLDataType.UUID);

  private static final Field<UUID> ROLLBACK_GROUP_ID =
      DSL.field(DSL.name("rollback_group", "id"), org.jooq.impl.SQLDataType.UUID);
  private static final Field<UUID> ROLLBACK_GROUP_HISTORY_GROUP_ID =
      DSL.field(DSL.name("rollback_group", "history_group_id"), org.jooq.impl.SQLDataType.UUID);
  private static final Field<UUID> ROLLBACK_GROUP_TARGET_ROLLBACK_GROUP_ID =
      DSL.field(DSL.name("rollback_group_target", "rollback_group_id"), org.jooq.impl.SQLDataType.UUID);
  private static final Field<String> ROLLBACK_GROUP_TARGET_TARGET_TYPE =
      DSL.field(DSL.name("rollback_group_target", "target_type"), org.jooq.impl.SQLDataType.VARCHAR);
  private static final Field<UUID> ROLLBACK_GROUP_TARGET_TARGET_ENTITY_ID =
      DSL.field(DSL.name("rollback_group_target", "target_entity_id"), org.jooq.impl.SQLDataType.UUID);

  private static final Field<UUID> CHANGE_SET_ID =
      DSL.field(DSL.name("change_set", "id"), org.jooq.impl.SQLDataType.UUID);
  private static final Field<UUID> CHANGE_SET_ROLLBACK_GROUP_ID =
      DSL.field(DSL.name("change_set", "rollback_group_id"), org.jooq.impl.SQLDataType.UUID);
  private static final Field<String> CHANGE_SET_OWNER_TYPE =
      DSL.field(DSL.name("change_set", "owner_type"), org.jooq.impl.SQLDataType.VARCHAR);
  private static final Field<UUID> CHANGE_SET_OWNER_ENTITY_ID =
      DSL.field(DSL.name("change_set", "owner_entity_id"), org.jooq.impl.SQLDataType.UUID);

  public HistoryGroupContext createHistoryGroup(DSLContext dsl, UUID actorUserId) {
    UUID historyGroupId = UUID.randomUUID();
    OffsetDateTime occurredAt = OffsetDateTime.now();

    dsl.insertInto(HISTORY_GROUP)
        .columns(HISTORY_GROUP_ID, HISTORY_GROUP_OCCURRED_AT, HISTORY_GROUP_ACTOR_USER_ID)
        .values(historyGroupId, occurredAt, actorUserId)
        .execute();

    return new HistoryGroupContext(historyGroupId, occurredAt, actorUserId);
  }

  public VersioningContext create(
      DSLContext dsl, UUID actorUserId, Set<AggregateTarget> rollbackTargets, AggregateTarget owner) {
    return create(dsl, createHistoryGroup(dsl, actorUserId), rollbackTargets, owner);
  }

  public VersioningContext create(
      DSLContext dsl,
      HistoryGroupContext historyGroup,
      Set<AggregateTarget> rollbackTargets,
      AggregateTarget owner) {
    Objects.requireNonNull(owner, "owner");
    Objects.requireNonNull(owner.targetType(), "owner.targetType");
    Objects.requireNonNull(owner.targetEntityId(), "owner.targetEntityId");

    Set<AggregateTarget> normalizedRollbackTargets = new LinkedHashSet<>();
    if (rollbackTargets != null) {
      normalizedRollbackTargets.addAll(
          rollbackTargets.stream()
              .filter(Objects::nonNull)
              .filter(target -> target.targetType() != null && target.targetEntityId() != null)
              .toList());
    }
    normalizedRollbackTargets.add(owner);

    UUID rollbackGroupId = UUID.randomUUID();
    dsl.insertInto(ROLLBACK_GROUP)
        .columns(ROLLBACK_GROUP_ID, ROLLBACK_GROUP_HISTORY_GROUP_ID)
        .values(rollbackGroupId, historyGroup.historyGroupId())
        .execute();

    for (AggregateTarget rollbackTarget : normalizedRollbackTargets) {
      dsl.insertInto(ROLLBACK_GROUP_TARGET)
          .columns(
              ROLLBACK_GROUP_TARGET_ROLLBACK_GROUP_ID,
              ROLLBACK_GROUP_TARGET_TARGET_TYPE,
              ROLLBACK_GROUP_TARGET_TARGET_ENTITY_ID)
          .values(rollbackGroupId, rollbackTarget.targetType(), rollbackTarget.targetEntityId())
          .execute();
    }

    UUID changeSetId = UUID.randomUUID();
    dsl.insertInto(CHANGE_SET)
        .columns(CHANGE_SET_ID, CHANGE_SET_ROLLBACK_GROUP_ID, CHANGE_SET_OWNER_TYPE, CHANGE_SET_OWNER_ENTITY_ID)
        .values(changeSetId, rollbackGroupId, owner.targetType(), owner.targetEntityId())
        .execute();

    return new VersioningContext(
        historyGroup.historyGroupId(),
        rollbackGroupId,
        changeSetId,
        historyGroup.occurredAt(),
        historyGroup.actorUserId(),
        owner.targetType(),
        owner.targetEntityId());
  }
}
