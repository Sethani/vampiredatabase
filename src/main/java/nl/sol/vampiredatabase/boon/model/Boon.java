package nl.sol.vampiredatabase.boon.model;

import java.time.OffsetDateTime;
import java.util.UUID;

public record Boon(
    UUID id,
    UUID debtorId,
    UUID creditorId,
    UUID indexId,
    OffsetDateTime grantedAt,
    OffsetDateTime fulfilledAt,
    UUID createdByUserId,
    UUID indexDataSecurityId,
    boolean privacyInd) {}
