package nl.sol.vampiredatabase.common.metadata;

import io.smallrye.common.constraint.NotNull;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;

public record Edit(
    OffsetDateTime editedAt,
    UUID historyGroupId,
    UUID rollbackGroupId,
    UUID changeSetId,
    UUID userId,
    String username,
    String displayName)
    implements Comparable<Edit> {

  public Edit {
    Objects.requireNonNull(editedAt, "editedAt");
  }

  @Override
  public int compareTo(@NotNull Edit o) {
    int byTimestamp = editedAt.compareTo(o.editedAt());
    if (byTimestamp != 0) {
      return byTimestamp;
    }
    int byHistoryGroup = compareNullable(historyGroupId, o.historyGroupId());
    if (byHistoryGroup != 0) {
      return byHistoryGroup;
    }
    int byRollbackGroup = compareNullable(rollbackGroupId, o.rollbackGroupId());
    if (byRollbackGroup != 0) {
      return byRollbackGroup;
    }
    return compareNullable(changeSetId, o.changeSetId());
  }

  public Edit earlierOf(@NotNull Edit o) {
    return compareTo(o) <= 0 ? this : o;
  }

  public Edit laterOf(@NotNull Edit o) {
    return compareTo(o) >= 0 ? this : o;
  }

  public boolean sameRevisionAs(@NotNull Edit o) {
    if (historyGroupId != null && o.historyGroupId() != null) {
      return historyGroupId.equals(o.historyGroupId());
    }
    if (changeSetId != null && o.changeSetId() != null) {
      return changeSetId.equals(o.changeSetId());
    }
    return Objects.equals(editedAt, o.editedAt()) && Objects.equals(userId, o.userId());
  }

  private static int compareNullable(UUID left, UUID right) {
    if (left == null && right == null) {
      return 0;
    }
    if (left == null) {
      return -1;
    }
    if (right == null) {
      return 1;
    }
    return left.compareTo(right);
  }
}
