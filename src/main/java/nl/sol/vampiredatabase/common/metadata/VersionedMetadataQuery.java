package nl.sol.vampiredatabase.common.metadata;

import static nl.sol.vampiredatabase.jooq.Tables.METADATA;

import jakarta.enterprise.context.ApplicationScoped;
import java.time.OffsetDateTime;
import org.jooq.Condition;
import org.jooq.Field;

@ApplicationScoped
public class VersionedMetadataQuery {

  private static final OffsetDateTime OPEN_ENDED = OffsetDateTime.parse("9999-12-31T00:00:00Z");

  public Condition isCurrentVersion(String itemType, Field<?> itemIdField) {
    return METADATA
        .ITEM_TYPE
        .eq(itemType)
        .and(METADATA.ITEM_ID.eq(itemIdField.cast(METADATA.ITEM_ID.getDataType())))
        .and(METADATA.SEEN_UNTIL.eq(OPEN_ENDED));
  }

  public Condition isVisibleAt(String itemType, Field<?> itemIdField, OffsetDateTime timestamp) {
    return METADATA
        .ITEM_TYPE
        .eq(itemType)
        .and(METADATA.ITEM_ID.eq(itemIdField.cast(METADATA.ITEM_ID.getDataType())))
        .and(METADATA.SEEN_FROM.le(timestamp))
        .and(METADATA.SEEN_UNTIL.gt(timestamp));
  }

  public Condition overlaps(
      String itemType, Field<?> itemIdField, OffsetDateTime from, OffsetDateTime until) {
    return METADATA
        .ITEM_TYPE
        .eq(itemType)
        .and(METADATA.ITEM_ID.eq(itemIdField.cast(METADATA.ITEM_ID.getDataType())))
        .and(METADATA.SEEN_FROM.lt(until))
        .and(METADATA.SEEN_UNTIL.gt(from));
  }

  public OffsetDateTime openEnded() {
    return OPEN_ENDED;
  }
}
