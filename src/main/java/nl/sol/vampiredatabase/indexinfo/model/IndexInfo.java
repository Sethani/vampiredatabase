package nl.sol.vampiredatabase.indexinfo.model;

import java.util.UUID;

public record IndexInfo(
    UUID id, String name, UUID indexDataSecurityId, Integer viewOrder, boolean baseInfo) {}
