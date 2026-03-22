package nl.sol.vampiredatabase.indexevent.model;

import java.util.UUID;

public record IndexEventWriteRequest(
    String name, String defaultAddress, UUID defaultDomainId, UUID defaultHostTitleId, short xp) {}
