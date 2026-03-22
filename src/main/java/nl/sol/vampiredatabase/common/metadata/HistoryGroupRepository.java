package nl.sol.vampiredatabase.common.metadata;

import static org.jooq.impl.SQLDataType.TIMESTAMPWITHTIMEZONE;

import jakarta.enterprise.context.ApplicationScoped;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import nl.sol.vampiredatabase.jooq.tables.Users;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.Record;
import org.jooq.Table;
import org.jooq.impl.DSL;
import org.jooq.impl.SQLDataType;

@ApplicationScoped
public class HistoryGroupRepository {

  private static final Table<?> HISTORY_GROUP = DSL.table(DSL.name("history_group"));
  private static final Table<?> ROLLBACK_GROUP = DSL.table(DSL.name("rollback_group"));
  private static final Table<?> ROLLBACK_GROUP_TARGET =
      DSL.table(DSL.name("rollback_group_target"));
  private static final Field<UUID> HISTORY_GROUP_ID =
      DSL.field(DSL.name("history_group", "id"), SQLDataType.UUID);
  private static final Field<OffsetDateTime> OCCURRED_AT =
      DSL.field(DSL.name("history_group", "occurred_at"), TIMESTAMPWITHTIMEZONE);
  private static final Field<UUID> ACTOR_USER_ID =
      DSL.field(DSL.name("history_group", "actor_user_id"), SQLDataType.UUID);
  private static final Field<UUID> ROLLBACK_GROUP_HISTORY_GROUP_ID =
      DSL.field(DSL.name("rollback_group", "history_group_id"), SQLDataType.UUID);
  private static final Field<UUID> ROLLBACK_GROUP_TARGET_ROLLBACK_GROUP_ID =
      DSL.field(DSL.name("rollback_group_target", "rollback_group_id"), SQLDataType.UUID);
  private static final Field<String> ROLLBACK_GROUP_TARGET_TYPE =
      DSL.field(DSL.name("rollback_group_target", "target_type"), SQLDataType.VARCHAR);
  private static final Field<UUID> ROLLBACK_GROUP_TARGET_ENTITY_ID =
      DSL.field(DSL.name("rollback_group_target", "target_entity_id"), SQLDataType.UUID);

  private final Users actorUser = nl.sol.vampiredatabase.jooq.Tables.USERS.as("history_group_user");
  private final Field<String> actorDisplayName =
      DSL.coalesce(actorUser.DISPLAY_NAME, actorUser.USERNAME).as("history_group_display_name");

  public Optional<Edit> findLatestForPersonAtOrBefore(
      DSLContext dsl, UUID personEntityId, OffsetDateTime timestamp) {
    return findLatestForTargetAtOrBefore(dsl, "person", personEntityId, timestamp);
  }

  public Optional<Edit> findLatestForTargetAtOrBefore(
      DSLContext dsl, String targetType, UUID targetEntityId, OffsetDateTime timestamp) {
    return fetchSingle(
        dsl,
        targetType,
        targetEntityId,
        OCCURRED_AT.le(timestamp),
        OCCURRED_AT.desc(),
        HISTORY_GROUP_ID.desc());
  }

  public Optional<Edit> findNextForPersonAfter(
      DSLContext dsl, UUID personEntityId, OffsetDateTime timestamp) {
    return findNextForTargetAfter(dsl, "person", personEntityId, timestamp);
  }

  public Optional<Edit> findNextForTargetAfter(
      DSLContext dsl, String targetType, UUID targetEntityId, OffsetDateTime timestamp) {
    return fetchSingle(
        dsl,
        targetType,
        targetEntityId,
        OCCURRED_AT.gt(timestamp),
        OCCURRED_AT.asc(),
        HISTORY_GROUP_ID.asc());
  }

  public Optional<Edit> findEarliestForPerson(DSLContext dsl, UUID personEntityId) {
    return findEarliestForTarget(dsl, "person", personEntityId);
  }

  public Optional<Edit> findEarliestForTarget(
      DSLContext dsl, String targetType, UUID targetEntityId) {
    return fetchSingle(
        dsl, targetType, targetEntityId, DSL.trueCondition(), OCCURRED_AT.asc(), HISTORY_GROUP_ID.asc());
  }

  public List<Edit> findBetween(
      DSLContext dsl, UUID personEntityId, OffsetDateTime from, OffsetDateTime until) {
    return findBetween(dsl, "person", personEntityId, from, until);
  }

  public List<Edit> findBetween(
      DSLContext dsl,
      String targetType,
      UUID targetEntityId,
      OffsetDateTime from,
      OffsetDateTime until) {
    return baseSelect(dsl)
        .and(affectsTarget(targetType, targetEntityId))
        .and(OCCURRED_AT.ge(from))
        .and(OCCURRED_AT.le(until))
        .orderBy(OCCURRED_AT.asc(), HISTORY_GROUP_ID.asc())
        .fetch(this::mapRecord);
  }

  private Optional<Edit> fetchSingle(
      DSLContext dsl,
      String targetType,
      UUID targetEntityId,
      Condition timestampCondition,
      org.jooq.SortField<?> firstOrder,
      org.jooq.SortField<?> secondOrder) {
    return Optional.ofNullable(
        baseSelect(dsl)
            .and(affectsTarget(targetType, targetEntityId))
            .and(timestampCondition)
            .orderBy(firstOrder, secondOrder)
            .limit(1)
            .fetchOne(this::mapRecord));
  }

  private org.jooq.SelectConditionStep<? extends Record> baseSelect(DSLContext dsl) {
    return dsl.select(
            OCCURRED_AT,
            HISTORY_GROUP_ID,
            ACTOR_USER_ID,
            actorUser.USERNAME,
            actorDisplayName)
        .from(HISTORY_GROUP)
        .leftJoin(actorUser)
        .on(actorUser.ID.eq(ACTOR_USER_ID))
        .where(DSL.trueCondition());
  }

  private Condition affectsTarget(String targetType, UUID targetEntityId) {
    return DSL.exists(
        DSL.selectOne()
            .from(ROLLBACK_GROUP)
            .join(ROLLBACK_GROUP_TARGET)
            .on(ROLLBACK_GROUP_TARGET_ROLLBACK_GROUP_ID.eq(
                DSL.field(DSL.name("rollback_group", "id"), SQLDataType.UUID)))
            .where(ROLLBACK_GROUP_HISTORY_GROUP_ID.eq(HISTORY_GROUP_ID))
            .and(ROLLBACK_GROUP_TARGET_TYPE.eq(targetType))
            .and(ROLLBACK_GROUP_TARGET_ENTITY_ID.eq(targetEntityId)));
  }

  private Edit mapRecord(Record record) {
    return new Edit(
        record.get(OCCURRED_AT),
        record.get(HISTORY_GROUP_ID),
        null,
        null,
        record.get(ACTOR_USER_ID),
        record.get(actorUser.USERNAME),
        record.get(actorDisplayName));
  }
}
