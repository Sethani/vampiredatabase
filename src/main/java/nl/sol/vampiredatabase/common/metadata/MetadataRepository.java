package nl.sol.vampiredatabase.common.metadata;

import static nl.sol.vampiredatabase.jooq.Tables.METADATA;

import jakarta.enterprise.context.ApplicationScoped;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.impl.DSL;
import org.jooq.impl.SQLDataType;

@ApplicationScoped
public class MetadataRepository {

  private static final OffsetDateTime OPEN_ENDED = OffsetDateTime.parse("9999-12-31T00:00:00Z");
  private static final Field<UUID> CREATED_CHANGE_SET_ID =
      DSL.field(DSL.name("metadata", "created_change_set_id"), SQLDataType.UUID);
  private static final Field<UUID> DELETED_CHANGE_SET_ID =
      DSL.field(DSL.name("metadata", "deleted_change_set_id"), SQLDataType.UUID);

  public UUID create(DSLContext dsl, String itemType, UUID itemId, VersioningContext context) {
    UUID metadataId = UUID.randomUUID();

    dsl.insertInto(METADATA)
        .columns(
            METADATA.ID,
            METADATA.ITEM_TYPE,
            METADATA.ITEM_ID,
            METADATA.SEEN_FROM,
            METADATA.SEEN_UNTIL,
            METADATA.CREATED_BY,
            METADATA.DELETED_BY,
            CREATED_CHANGE_SET_ID)
        .values(
            metadataId,
            itemType,
            itemId,
            context.occurredAt(),
            OPEN_ENDED,
            context.actorUserId(),
            null,
            context.changeSetId())
        .execute();

    return metadataId;
  }

  public boolean closeActive(DSLContext dsl, String itemType, UUID itemId, VersioningContext context) {
    return dsl.update(METADATA)
            .set(METADATA.SEEN_UNTIL, context.occurredAt())
            .set(METADATA.DELETED_BY, context.actorUserId())
            .set(DELETED_CHANGE_SET_ID, context.changeSetId())
            .where(METADATA.ITEM_TYPE.eq(itemType))
            .and(METADATA.ITEM_ID.eq(itemId))
            .and(METADATA.SEEN_UNTIL.eq(OPEN_ENDED))
            .execute()
        == 1;
  }

  public OffsetDateTime openEnded() {
    return OPEN_ENDED;
  }
}
