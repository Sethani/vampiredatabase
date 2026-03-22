package nl.sol.vampiredatabase.common.metadata;

import java.util.UUID;

public record AggregateTarget(String targetType, UUID targetEntityId) {}
