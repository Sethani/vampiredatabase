package nl.sol.vampiredatabase.common.metadata;

import java.time.OffsetDateTime;
import java.util.UUID;

public record HistoryGroupContext(
    UUID historyGroupId, OffsetDateTime occurredAt, UUID actorUserId) {}
