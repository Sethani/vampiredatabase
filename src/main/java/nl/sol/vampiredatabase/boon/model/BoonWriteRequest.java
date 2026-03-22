package nl.sol.vampiredatabase.boon.model;

import jakarta.validation.constraints.NotNull;
import java.time.OffsetDateTime;
import java.util.UUID;

public record BoonWriteRequest(
    @NotNull UUID debtorId,
    @NotNull UUID creditorId,
    @NotNull UUID indexId,
    @NotNull OffsetDateTime grantedAt,
    OffsetDateTime fulfilledAt,
    UUID indexDataSecurityId,
    boolean privacyInd) {}
