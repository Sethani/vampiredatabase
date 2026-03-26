package nl.sol.vampiredatabase.indexcategory.model;

import java.util.UUID;

public record IndexCategory(
    UUID id, String name, UUID indexDataSecurityId, boolean menu, Integer viewOrder) {}
