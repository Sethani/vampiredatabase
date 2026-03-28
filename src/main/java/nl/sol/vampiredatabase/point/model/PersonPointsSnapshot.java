package nl.sol.vampiredatabase.point.model;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

public record PersonPointsSnapshot(
    UUID personEntityId,
    OffsetDateTime snapshotTimestamp,
    long tagPoints,
    BigDecimal eventPoints,
    BigDecimal totalPoints) {}
